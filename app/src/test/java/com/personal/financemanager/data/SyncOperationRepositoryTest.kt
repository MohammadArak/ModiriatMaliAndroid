package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.personal.financemanager.sync.ManualSchedulingFuture
import com.personal.financemanager.sync.directMonitor
import com.personal.financemanager.sync.SyncOperationMonitor
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Deferred scheduling failure cannot modify committed Room/host SQLite records. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SyncOperationRepositoryTest {
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var context: Context
    private lateinit var monitor: SyncOperationMonitor
    private val requests = mutableListOf<ManualSchedulingFuture>()
    private val original = financialRow("operation").copy(category = "خوراک", status = "PENDING",
        merchantName = "فروشگاه مصنوعی", suggestedCategory = "خوراک", rawSms = "متن مصنوعی")
    private fun open() {
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, "sync-operation-test.db").build()
        monitor = directMonitor()
        repo = TransactionRepository(db) { monitor.enqueue { ManualSchedulingFuture().also { requests.add(it) } } }
    }
    @Before fun setup() { context = RuntimeEnvironment.getApplication(); context.deleteDatabase("sync-operation-test.db"); open() }
    @After fun cleanup() { db.close(); context.deleteDatabase("sync-operation-test.db") }
    private suspend fun edit(): TransactionEditReceipt {
        val result = repo.updateTransaction(original, "EXPENSE", "خرید", "بعد")
        assertTrue(result is TransactionEditResult.Saved)
        return (result as TransactionEditResult.Saved).receipt
    }
    @Test fun deferredEditFailureKeepsReceiptPendingDataAndSafeUndo() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        assertTrue(monitor.state.value.requesting); requests.last().fail()
        assertTrue(monitor.state.value.retryNeeded); assertEquals(receipt.after, db.transactionDao().findById(original.id))
        assertEquals("PENDING", receipt.after.syncStatus); assertTrue(repo.undoTransactionEdit(receipt))
        requests.last().succeed(); assertFalse(monitor.state.value.retryNeeded)
    }
    @Test fun deferredUndoFailureRemainsSuccessfulAndCannotConsumeTwice() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit(); requests.last().succeed()
        assertTrue(repo.undoTransactionEdit(receipt)); requests.last().fail()
        val restored = requireNotNull(db.transactionDao().findById(original.id))
        assertEquals(original.copy(updatedAt = restored.updatedAt), restored)
        assertFalse(repo.undoTransactionEdit(receipt)); assertTrue(monitor.state.value.retryNeeded)
    }
    @Test fun deferredDeleteFailureRetainsDurableJournalAndRetryDoesNotRepeatDeletion() = runBlocking {
        db.transactionDao().insert(original)
        val deleted = repo.deleteTransaction(original) as TransactionDeleteResult.Deleted
        requests.last().fail(); assertTrue(monitor.state.value.retryNeeded)
        val journal = db.localReviewDao().lastUndo(); assertNotNull(journal)
        assertTrue(repo.retrySyncScheduling()); assertTrue(monitor.state.value.retryNeeded)
        requests.last().succeed(); assertFalse(monitor.state.value.retryNeeded)
        assertEquals(deleted.receipt.removedAfter, db.transactionDao().findById(original.id))
        assertEquals(journal, db.localReviewDao().lastUndo())
        db.close(); open(); assertEquals(deleted.receipt.removedAfter, db.transactionDao().findById(original.id))
        assertEquals(journal, db.localReviewDao().lastUndo()); assertTrue(repo.undoDuplicateDeletion(deleted.receipt))
    }
    @Test fun notificationConfirmationKeepsExactlyOneLearningWhenSchedulingFailsLater() = runBlocking {
        db.transactionDao().insert(original); assertTrue(repo.confirmSuggestion(original.id))
        requests.last().fail(); assertTrue(monitor.state.value.retryNeeded)
        assertEquals("CONFIRMED", db.transactionDao().findById(original.id)?.status)
        assertEquals(1, db.learningRuleDao().getAll().single().confirmations)
        assertFalse(repo.confirmSuggestion(original.id)); assertTrue(repo.retrySyncScheduling())
        requests.last().succeed(); assertEquals(1, db.learningRuleDao().getAll().single().confirmations)
    }
    @Test fun deferredLearningFailureDoesNotRelearnOrAllowConsumedUndo() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit(); requests.last().succeed()
        assertTrue(repo.learnFromConfirmedEdit(receipt)); requests.last().fail()
        val rule = db.learningRuleDao().getAll().single()
        assertFalse(repo.learnFromConfirmedEdit(receipt)); assertFalse(repo.undoTransactionEdit(receipt))
        assertTrue(repo.retrySyncScheduling()); requests.last().succeed()
        assertEquals(rule, db.learningRuleDao().getAll().single()); assertEquals(receipt.after, db.transactionDao().findById(original.id))
    }
    @Test fun ingestionSchedulingExceptionCannotLoseInsertedIdentityOrCreateReimportDuplicate() = runBlocking {
        val failing = TransactionRepository(db) { throw IllegalStateException("synthetic ingestion scheduling failure") }
        val body = "برداشت مبلغ 400,000 ریال\nمانده: 1,600,000 ریال"
        val result = failing.ingestSmsDetailed("Saman", body, 1_791_000_000_000L, source = "SMS_IMPORT")
        assertTrue(result is SmsIngestResult.Inserted)
        val inserted = (result as SmsIngestResult.Inserted).transaction
        assertEquals(inserted, db.transactionDao().findById(inserted.id)); assertTrue(failing.syncSchedulingRetryNeeded.value)
        assertFalse(failing.ingestSmsDetailed("Saman", body, 1_791_000_000_000L, source = "SMS_IMPORT") is SmsIngestResult.Inserted)
        assertEquals(1, db.transactionDao().getAllForSync().size)
    }
}
