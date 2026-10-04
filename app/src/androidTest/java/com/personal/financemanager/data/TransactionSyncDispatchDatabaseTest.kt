package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Same post-commit scheduling contracts on the encrypted Android database. */
@RunWith(AndroidJUnit4::class)
class TransactionSyncDispatchDatabaseTest {
    private fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
    id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
    at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
    null, null, null, null, null, null, null, null, null, at, at, null
)
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var context: Context
    private var attempts = 0
    private var failing = true
    private val original = financialRow("dispatch").copy(category = "خوراک", status = "PENDING",
        merchantName = "فروشگاه مصنوعی", rawSms = "متن مصنوعی", suggestedCategory = "خوراک")
    private fun open() {
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, "sync-dispatch-encrypted-test.db").openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 63).toByte() }).toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) {
            attempts++
            if (failing) throw IllegalStateException("synthetic scheduling failure")
        }
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase("sync-dispatch-encrypted-test.db"); open() }
    @After fun cleanup() { db.close(); context.deleteDatabase("sync-dispatch-encrypted-test.db") }
    private suspend fun edit(row: TransactionEntity = original): TransactionEditReceipt {
        val result = repo.updateTransaction(row, "EXPENSE", "خرید", "بعد")
        assertTrue(result is TransactionEditResult.Saved)
        return (result as TransactionEditResult.Saved).receipt
    }
    @Test fun failedSchedulingReturnsSavedAndRetryNeverRepeatsFinancialMutation() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        assertEquals(receipt.after, db.transactionDao().findById(original.id))
        assertEquals("PENDING", receipt.after.syncStatus); assertTrue(repo.syncSchedulingRetryNeeded.value)
        assertFalse(repo.retrySyncScheduling()); assertTrue(repo.syncSchedulingRetryNeeded.value)
        failing = false; assertTrue(repo.retrySyncScheduling()); assertFalse(repo.syncSchedulingRetryNeeded.value)
        assertEquals(3, attempts); assertEquals(receipt.after, db.transactionDao().findById(original.id))
        assertTrue(db.learningRuleDao().getAll().isEmpty()); assertTrue(repo.undoTransactionEdit(receipt))
    }
    @Test fun undoRemainsSuccessfulAndConsumedWhenSchedulingFails() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        assertTrue(repo.undoTransactionEdit(receipt)); val restored = requireNotNull(db.transactionDao().findById(original.id))
        assertEquals(original.copy(updatedAt = restored.updatedAt), restored)
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertFalse(repo.undoTransactionEdit(receipt))
        failing = false; assertTrue(repo.retrySyncScheduling())
        assertEquals(restored, db.transactionDao().findById(original.id)); assertFalse(repo.learnFromConfirmedEdit(receipt))
    }
    @Test fun deletionJournalAndPendingTombstoneSurviveReopeningAfterSchedulerFailure() = runBlocking {
        db.transactionDao().insert(original)
        val result = repo.deleteTransaction(original); assertTrue(result is TransactionDeleteResult.Deleted)
        val receipt = (result as TransactionDeleteResult.Deleted).receipt
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertNotNull(db.localReviewDao().lastUndo())
        db.close(); open()
        assertFalse(repo.syncSchedulingRetryNeeded.value) // warning is session-only; pending state is durable
        assertEquals(receipt.removedAfter, db.transactionDao().findById(original.id))
        assertEquals("PENDING", receipt.removedAfter.syncStatus)
        assertTrue(repo.undoDuplicateDeletion(receipt)); assertTrue(repo.syncSchedulingRetryNeeded.value)
        assertNull(db.localReviewDao().lastUndo()); assertNull(db.transactionDao().findById(original.id)?.deletedAt)
        assertFalse(repo.undoDuplicateDeletion(receipt))
    }
    @Test fun reviewedDuplicateDeletionAndUndoReturnCommittedResultsDespiteFailedScheduling() = runBlocking {
        val second = original.copy(id = "second", dedupeKey = "key-second")
        db.transactionDao().insert(original); db.transactionDao().insert(second)
        val candidate = DuplicateTransactions.review(listOf(original, second)).candidates.single()
        val result = repo.deleteReviewedDuplicate(candidate, second.id)
        assertTrue(result is DuplicateDeleteResult.Deleted)
        val receipt = (result as DuplicateDeleteResult.Deleted).receipt
        assertEquals(original, db.transactionDao().findById(original.id))
        assertEquals(receipt.removedAfter, db.transactionDao().findById(second.id))
        assertTrue(repo.undoDuplicateDeletion(receipt)); assertTrue(repo.syncSchedulingRetryNeeded.value)
    }
    @Test fun learningIsConsumedOnceEvenWhenItsPostCommitSchedulingFails() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        assertTrue(repo.learnFromConfirmedEdit(receipt)); val rule = db.learningRuleDao().getAll().single()
        assertEquals(1, rule.confirmations); assertTrue(repo.syncSchedulingRetryNeeded.value)
        assertFalse(repo.learnFromConfirmedEdit(receipt)); assertFalse(repo.undoTransactionEdit(receipt))
        failing = false; assertTrue(repo.retrySyncScheduling())
        assertEquals(rule, db.learningRuleDao().getAll().single()); assertEquals(receipt.after, db.transactionDao().findById(original.id))
    }
    @Test fun notificationConfirmationIsSuccessfulOnlyOnceDespiteSchedulerFailure() = runBlocking {
        db.transactionDao().insert(original)
        assertTrue(repo.confirmSuggestion(original.id)); assertFalse(repo.confirmSuggestion(original.id))
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertEquals(1, db.learningRuleDao().getAll().single().confirmations)
        assertEquals("CONFIRMED", db.transactionDao().findById(original.id)?.status)
        assertEquals("PENDING", db.transactionDao().findById(original.id)?.syncStatus)
    }
    @Test fun learningDatabaseFailureCannotInvalidateAlreadyCommittedNotificationConfirmation() = runBlocking {
        db.transactionDao().insert(original)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_learning BEFORE INSERT ON learning_rules BEGIN SELECT RAISE(ABORT, 'synthetic learning rejection'); END")
        assertTrue(repo.confirmSuggestion(original.id)); assertEquals("CONFIRMED", db.transactionDao().findById(original.id)?.status)
        assertTrue(db.learningRuleDao().getAll().isEmpty()); assertFalse(repo.confirmSuggestion(original.id))
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertEquals(1, attempts)
    }
    @Test fun localOnlyOperationsNeitherRequestSyncNorClearAnUnrelatedRetryWarning() = runBlocking {
        db.transactionDao().insert(original); edit(); assertEquals(1, attempts)
        val local = original.copy(id = "local", dedupeKey = "key-local", source = "DEBUG_MANUAL", syncStatus = "LOCAL_ONLY")
        db.transactionDao().insert(local); val receipt = edit(local)
        assertTrue(repo.undoTransactionEdit(receipt)); assertEquals(1, attempts)
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertEquals("LOCAL_ONLY", db.transactionDao().findById(local.id)?.syncStatus)
    }
    @Test fun staleInvalidAndRolledBackSavesDoNotDispatchOrReportSaved() = runBlocking {
        db.transactionDao().insert(original)
        assertEquals(TransactionEditResult.Invalid, repo.updateTransaction(original, "EXPENSE", " ", null))
        assertEquals(TransactionEditResult.Changed, repo.updateTransaction(original.copy(amount = 1), "EXPENSE", "خرید", null))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_review BEFORE UPDATE ON transactions BEGIN SELECT RAISE(ABORT, 'synthetic review rejection'); END")
        try { edit(); fail("Expected real SQLite abort") } catch (error: Exception) {
            assertTrue(error.message.orEmpty().contains("synthetic review rejection"))
        }
        assertEquals(original, db.transactionDao().findById(original.id)); assertEquals(0, attempts)
        assertFalse(repo.syncSchedulingRetryNeeded.value)
    }
    @Test fun cancellationIsPropagatedAndNeverMisrepresentedAsAnOrdinarySchedulingFailure() = runBlocking {
        db.transactionDao().insert(original)
        val cancelled = TransactionRepository(db) { throw CancellationException("synthetic cancellation") }
        try { cancelled.updateTransaction(original, "EXPENSE", "خرید", null); fail("Expected cancellation") }
        catch (error: CancellationException) { assertEquals("synthetic cancellation", error.message) }
        assertFalse(cancelled.syncSchedulingRetryNeeded.value)
        assertEquals("CONFIRMED", db.transactionDao().findById(original.id)?.status)
        assertEquals("PENDING", db.transactionDao().findById(original.id)?.syncStatus)
    }
}
