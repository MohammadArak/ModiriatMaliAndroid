package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Required native encrypted Room equivalents; synthetic fixtures, never production databases. */
@RunWith(AndroidJUnit4::class)
class FinancialTransactionBoundaryDatabaseTest {
    private fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
    id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
    at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
    null, null, null, null, null, null, null, null, null, at, at, null
)

    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private var requests = 0
    private var failing = false
    private val at = 1_790_000_000_000L
    private val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"
    private val row get() = financialRow("outer").copy(category = "خوراک", status = "PENDING", suggestedCategory = "خوراک")
    @Before fun setup() {
        System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME)
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 21).toByte() }).toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) {
            assertFalse("Callback before outer commit", db.inTransaction())
            requests++
            if (failing) throw IllegalStateException("synthetic scheduling failure")
        }
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }
    private suspend fun ingest(time: Long = at, schedule: Boolean = true) =
        repo.ingestSmsDetailed("Bank Mellat", body, time, scheduleSync = schedule)
    private suspend fun edit() = repo.updateTransaction(row, "EXPENSE", "خرید", "مصنوعی") as TransactionEditResult.Saved
    private suspend fun rejected(block: suspend () -> Unit) {
        try { block(); fail("Expected transaction ownership rejection") } catch (_: IllegalStateException) { }
    }
    @Test(timeout = 10000) fun managedOuterCommitDispatchesAfterAllRowsAreVisible() = runBlocking {
        repo = TransactionRepository(db) {
            assertFalse(db.inTransaction()); requests++
            runBlocking { assertEquals(2, db.transactionDao().getAllForSync().size) }
        }
        db.withFinancialTransaction {
            assertTrue(ingest() is SmsIngestResult.Inserted)
            assertTrue(ingest(at + 1000) is SmsIngestResult.Inserted)
            assertEquals(0, requests)
        }
        assertEquals(2, requests) // Independent producers are never collapsed into a batch.
    }
    @Test(timeout = 10000) fun outerExceptionRollsBackIdentityAndDiscardsRequests() = runBlocking {
        try { db.withFinancialTransaction { ingest(); throw IllegalArgumentException("synthetic rollback") } }
        catch (_: IllegalArgumentException) { }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
        assertFalse(repo.syncSchedulingRetryNeeded.value)
        assertTrue(ingest() is SmsIngestResult.Inserted); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun outerCancellationRollsBackWithoutScheduling() = runBlocking {
        try { db.withFinancialTransaction { ingest(); throw CancellationException("synthetic cancel") } }
        catch (_: CancellationException) { }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun outerFatalErrorRollsBackAndPropagates() = runBlocking {
        // A unique field prevents coroutine stack recovery from copying this fatal error.
        val error = object : Error("synthetic fatal") { val marker = Any() }
        try { db.withFinancialTransaction { ingest(); throw error } } catch (actual: Error) { assertSame(error, actual) }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun nestedOwnersDispatchOnlyAfterOutermostCommit() = runBlocking {
        db.withFinancialTransaction {
            db.withFinancialTransaction { ingest(); assertEquals(0, requests) }
            assertEquals(0, requests)
        }
        assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun caughtNestedFailureStillPreventsOuterCommitAndDispatch() = runBlocking {
        rejected {
            db.withFinancialTransaction {
                ingest()
                try { db.withFinancialTransaction { ingest(at + 1000); error("synthetic nested failure") } }
                catch (_: IllegalStateException) { }
            }
        }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun unmanagedRoomOuterIsRejectedBeforeInsertion() = runBlocking {
        db.withTransaction { rejected { ingest() }; assertTrue(db.transactionDao().getAllForSync().isEmpty()) }
        assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun unmanagedOuterWithDispatcherSwitchIsRejectedBeforeWrite() = runBlocking {
        db.withTransaction { withContext(Dispatchers.IO) { rejected { ingest() } } }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun managedDispatcherSwitchKeepsTheSameCommitOwner() = runBlocking {
        db.withFinancialTransaction {
            withContext(Dispatchers.IO) { ingest() }; assertEquals(0, requests)
        }
        assertEquals(1, requests); assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    @Test(timeout = 10000) fun suppressedAndDuplicateImportsDoNotAddDeferredRequests() = runBlocking {
        db.withFinancialTransaction { ingest(schedule = false); ingest(); assertEquals(0, requests) }
        assertEquals(0, requests); assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    @Test(timeout = 10000) fun postCommitSchedulerFailurePreservesRowsAndLaterProducers() = runBlocking {
        failing = true
        db.withFinancialTransaction { ingest(); ingest(at + 1000) }
        assertEquals(2, requests); assertEquals(2, db.transactionDao().getAllForSync().size)
        assertTrue(repo.syncSchedulingRetryNeeded.value)
        val before = db.transactionDao().getAllForSync()
        failing = false; assertTrue(repo.retrySyncScheduling()); assertEquals(before, db.transactionDao().getAllForSync())
    }
    @Test(timeout = 10000) fun editRollbackRestoresConfirmedRevisionAndSchedulesNothing() = runBlocking {
        db.transactionDao().insert(row)
        try { db.withFinancialTransaction { edit(); assertEquals(0, requests); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        assertEquals(row, db.transactionDao().findById(row.id)); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun deleteRollbackRestoresRecordAndUndoJournal() = runBlocking {
        db.transactionDao().insert(row)
        try { db.withFinancialTransaction { repo.deleteTransaction(row); assertNotNull(db.localReviewDao().lastUndo()); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        assertEquals(row, db.transactionDao().findById(row.id)); assertNull(db.localReviewDao().lastUndo()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun durableDeletionUndoRollbackRetainsTombstoneAndJournal() = runBlocking {
        db.transactionDao().insert(row)
        val receipt = (repo.deleteTransaction(row) as TransactionDeleteResult.Deleted).receipt
        requests = 0
        try { db.withFinancialTransaction { assertTrue(repo.undoDuplicateDeletion(receipt)); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        assertEquals(receipt.removedAfter, db.transactionDao().findById(row.id)); assertNotNull(db.localReviewDao().lastUndo()); assertEquals(0, requests)
        db.withFinancialTransaction { assertTrue(repo.undoDuplicateDeletion(receipt)); assertEquals(0, requests) }
        assertEquals(1, requests); assertNull(db.localReviewDao().lastUndo())
    }
    @Test(timeout = 10000) fun receiptConsumptionAndConfirmationAreRejectedBeforeMutation() = runBlocking {
        db.transactionDao().insert(row); val receipt = edit().receipt; requests = 0
        db.withFinancialTransaction {
            rejected { repo.undoTransactionEdit(receipt) }
            rejected { repo.learnFromConfirmedEdit(receipt) }
            rejected { repo.confirmSuggestion(row.id) }
        }
        assertFalse(receipt.consumed); assertEquals(receipt.after, db.transactionDao().findById(row.id))
        assertTrue(db.learningRuleDao().getAll().isEmpty()); assertEquals(0, requests)
        assertTrue(repo.undoTransactionEdit(receipt))
    }
    @Test(timeout = 10000) fun installmentReconciliationRejectsCallerTransactionBeforeProfileLock() = runBlocking {
        val learning = LearningRuleRepository(db) { requests++ }
        db.withFinancialTransaction { rejected { learning.reconcileInstallments() } }
        assertEquals(0, requests); assertTrue(db.learningRuleDao().getAll().isEmpty())
    }
    @Test(timeout = 10000) fun closedOwnerCannotBeReused() = runBlocking {
        val owner = FinancialTransactionBoundary(db)
        owner.close(false)
        withContext(owner) { rejected { ingest() } }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun anotherDatabaseIsRejectedBeforeAnyWrite() = runBlocking {
        val other = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 22).toByte() }).toByteArray(Charsets.US_ASCII))).build()
        try {
            val anotherRepo = TransactionRepository(other) { requests++ }
            db.withFinancialTransaction { rejected { anotherRepo.ingestSmsDetailed("Bank Mellat", body, at) } }
            assertTrue(other.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
        } finally { other.close() }
    }
    @Test(timeout = 10000) fun contextAttachmentRollbackRestoresBothSidesWithoutDispatch() = runBlocking {
        val inserted = ingest(schedule = false) as SmsIngestResult.Inserted
        val before = requireNotNull(db.transactionDao().findById(inserted.transaction.id))
        val purchase = "خرید از فروشگاه مصنوعی مبلغ 850,000 رمز پویا"
        try {
            db.withFinancialTransaction {
                assertTrue(repo.ingestSmsDetailed("Bank Mellat", purchase, at) is SmsIngestResult.ContextHandled)
                assertEquals(0, requests); error("synthetic rollback")
            }
        } catch (_: IllegalStateException) { }
        assertEquals(before, db.transactionDao().findById(before.id))
        assertEquals(0, db.smsContextDao().linkedCount(before.id)); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun unknownRetryRollbackKeepsEncryptedReviewBodyAndNoIdentity() = runBlocking {
        val key = com.personal.financemanager.sms.SmsIdentity.transactionKeys("Bank Mellat", body, at, null).first()
        val unknown = UnknownSmsReviewEntity(key, null, System.currentTimeMillis(), at, "Bank Mellat", body,
            "SYNTHETIC", "OPEN", System.currentTimeMillis())
        db.localReviewDao().insertUnknown(unknown)
        try {
            db.withFinancialTransaction {
                assertTrue(repo.retryUnknownSms(key) is SmsIngestResult.Inserted); assertEquals(0, requests)
                error("synthetic rollback")
            }
        } catch (_: IllegalStateException) { }
        assertEquals(unknown, db.localReviewDao().findUnknown(key)); assertTrue(db.transactionDao().getAllForSync().isEmpty())
        assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun independentRepositoryInstancesShareOwnerWithoutMergingRequests() = runBlocking {
        var secondRequests = 0
        val second = TransactionRepository(db) { assertFalse(db.inTransaction()); secondRequests++ }
        db.withFinancialTransaction {
            ingest(); second.ingestSmsDetailed("Bank Mellat", body, at + 1000)
            assertEquals(0, requests); assertEquals(0, secondRequests)
        }
        assertEquals(1, requests); assertEquals(1, secondRequests)
    }
    @Test(timeout = 10000) fun postCommitCancellationPropagatesWithoutUndoingCommittedRows() = runBlocking {
        val error = CancellationException("synthetic enqueue cancellation")
        repo = TransactionRepository(db) { requests++; throw error }
        try { db.withFinancialTransaction { ingest() } } catch (actual: CancellationException) { assertSame(error, actual) }
        assertEquals(1, requests); assertEquals(1, db.transactionDao().getAllForSync().size)
        assertFalse(repo.syncSchedulingRetryNeeded.value)
    }
    companion object { private const val NAME = "financial-owner-encrypted-test.db" }
}
