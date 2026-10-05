package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Executes real Room transactions on host SQLite; SQLCipher/device coverage is separate. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TransactionDeletionRepositoryTest {
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var context: Context
    private var scheduled = 0
    private val original = financialRow("ordinary", at = 1_791_000_000_000).copy(category = "خوراک", tags = "نمونه", splits = "")
    private fun open() {
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, "ordinary-delete-test.db").build()
        repo = TransactionRepository(db) { scheduled++ }
    }
    @Before fun setup() {
        context = RuntimeEnvironment.getApplication(); context.deleteDatabase("ordinary-delete-test.db"); open()
    }
    @After fun cleanup() { db.close(); context.deleteDatabase("ordinary-delete-test.db") }
    private suspend fun delete(row: TransactionEntity = original): DuplicateDeleteReceipt {
        val result = repo.deleteTransaction(row)
        assertTrue(result is TransactionDeleteResult.Deleted)
        return (result as TransactionDeleteResult.Deleted).receipt
    }
    @Test fun staleFinancialOrPrivacyRevisionCannotDeleteOrReplaceUndo() = runBlocking {
        db.transactionDao().insert(original)
        val changed = original.copy(amount = original.amount + 1, rawSms = "", updatedAt = original.updatedAt + 1)
        db.transactionDao().update(changed)
        assertEquals(TransactionDeleteResult.Changed, repo.deleteTransaction(original))
        assertEquals(changed, db.transactionDao().findById(original.id)); assertNull(db.localReviewDao().lastUndo()); assertEquals(0, scheduled)
    }
    @Test fun missingAndAlreadyDeletedRecordsDoNotDeleteAgain() = runBlocking {
        assertEquals(TransactionDeleteResult.Changed, repo.deleteTransaction(original))
        db.transactionDao().insert(original); val receipt = delete()
        val journal = db.localReviewDao().lastUndo()
        assertEquals(TransactionDeleteResult.Changed, repo.deleteTransaction(original))
        assertEquals(TransactionDeleteResult.Changed, repo.deleteTransaction(receipt.removedAfter))
        assertEquals(journal, db.localReviewDao().lastUndo()); assertEquals(1, scheduled)
    }
    @Test fun acknowledgementDoesNotInvalidateConfirmationButOtherStatusChangesDo() = runBlocking {
        db.transactionDao().insert(original.copy(syncStatus = "LOCAL_ONLY"))
        assertEquals(TransactionDeleteResult.Changed, repo.deleteTransaction(original))
        db.transactionDao().update(original.copy(syncStatus = "SYNCED")); val receipt = delete()
        assertEquals("PENDING", receipt.removedAfter.syncStatus)
        assertTrue(receipt.removedAfter.updatedAt > original.updatedAt)
    }
    @Test fun concurrentDeletionOfSameConfirmedRevisionCommitsExactlyOnce() = runBlocking {
        db.transactionDao().insert(original)
        val results = coroutineScope { (0 until 12).map { async(Dispatchers.IO) { repo.deleteTransaction(original) } }.awaitAll() }
        assertEquals(1, results.count { it is TransactionDeleteResult.Deleted })
        assertEquals(11, results.count { it == TransactionDeleteResult.Changed }); assertEquals(1, scheduled)
        assertNotNull(repo.observeLastDeletion().first())
    }
    @Test fun journalSurvivesReopenAndAckAndUndoDoesNotOverwriteFields() = runBlocking {
        db.transactionDao().insert(original); val receipt = delete()
        db.close(); open()
        assertEquals(receipt, repo.observeLastDeletion().first())
        db.transactionDao().markSyncedIfUnchanged(original.id, receipt.removedAfter.updatedAt)
        assertTrue(repo.undoDuplicateDeletion(receipt))
        val restored = requireNotNull(db.transactionDao().findById(original.id))
        assertEquals(original.copy(updatedAt = restored.updatedAt), restored)
        assertNull(db.localReviewDao().lastUndo()); assertFalse(repo.undoDuplicateDeletion(receipt))
    }
    @Test fun laterEditOrPrivacyPurgeBlocksUndoWithoutResurrectingSnapshot() = runBlocking {
        db.transactionDao().insert(original); val receipt = delete()
        val changed = receipt.removedAfter.copy(note = "تغییر تازه", rawSms = "متن تازه")
        db.transactionDao().update(changed)
        assertNull(repo.observeLastDeletion().first()); assertFalse(repo.undoDuplicateDeletion(receipt))
        assertEquals(changed, db.transactionDao().findById(original.id)); assertNull(db.localReviewDao().lastUndo())
    }
    @Test fun obsoleteReceiptCannotConsumeNewOrdinaryOrDuplicateUndo() = runBlocking {
        db.transactionDao().insert(original); val old = delete()
        val first = financialRow("pair-a", at = original.transactionAt + 1000).copy(category = "خوراک")
        val second = first.copy(id = "pair-b", dedupeKey = "key-pair-b", transactionAt = first.transactionAt + 1)
        db.transactionDao().insert(first); db.transactionDao().insert(second)
        val candidate = DuplicateCandidate(first, second, requireNotNull(DuplicateTransactions.evidence(first, second)))
        val result = repo.deleteReviewedDuplicate(candidate, second.id) as DuplicateDeleteResult.Deleted
        assertFalse(repo.undoDuplicateDeletion(old))
        assertEquals(result.receipt, repo.observeLastDeletion().first())
        assertTrue(repo.undoDuplicateDeletion(result.receipt))
        assertNotNull(db.transactionDao().findById(original.id)?.deletedAt)
    }
    @Test fun localOnlyDeletionAndUndoRemainLocalAndPreserveContext() = runBlocking {
        val local = original.copy(syncStatus = "LOCAL_ONLY", source = "DEBUG_MANUAL", contextKind = "PURCHASE", feeAmount = 15)
        db.transactionDao().insert(local); val receipt = delete(local)
        assertEquals("LOCAL_ONLY", receipt.removedAfter.syncStatus); assertTrue(repo.undoDuplicateDeletion(receipt))
        val restored = requireNotNull(db.transactionDao().findById(local.id))
        assertEquals(local.copy(updatedAt = restored.updatedAt), restored); assertEquals(0, scheduled)
    }
}
