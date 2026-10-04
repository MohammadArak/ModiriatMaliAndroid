package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.financemanager.sync.SyncDispatchRecovery
import com.personal.financemanager.sync.SyncStateStore
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.runner.RunWith

/** Required native encrypted SQLite persistence; synthetic fixtures only. */
@RunWith(AndroidJUnit4::class)
class SyncDispatchJournalDatabaseTest {
    private fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
        id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
        at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
        null, null, null, null, null, null, null, null, null, at, at, null
    )

    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private var requests = 0
    private val at = 1_790_000_000_000L
    private val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"
    private val row get() = financialRow("intent").copy(category = "خوراک", status = "PENDING", suggestedCategory = "خوراک")
    private fun open(): FinanceDatabase = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 22).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private fun journal() = SyncDispatchJournal(db.openHelper.writableDatabase)
    private suspend fun pending() = db.withTransaction { journal().pendingGeneration() }
    private suspend fun ingest(repo: TransactionRepository = TransactionRepository(db) { requests++ }, schedule: Boolean = true, time: Long = at) =
        repo.ingestSmsDetailed("Bank Mellat", body, time, scheduleSync = schedule)
    private suspend fun edit(repo: TransactionRepository) = repo.updateTransaction(row, "EXPENSE", "خرید", "مصنوعی") as TransactionEditResult.Saved
    private fun reopen() { db.close(); db = open() }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun healthyReadDoesNotCreateAnOperationalTable() = runBlocking {
        assertNull(pending())
        db.withTransaction {
            db.openHelper.writableDatabase.query("SELECT name FROM sqlite_master WHERE name='sync_dispatch_intent'").use { assertFalse(it.moveToFirst()) }
        }
    }
    @Test(timeout = 10000) fun operationsRejectMissingTransactionBeforeWriting() = runBlocking {
        withContext(Dispatchers.IO) {
            val journal = journal()
            for (operation in listOf<() -> Unit>({ journal.mark() }, { journal.pendingGeneration() }, { journal.complete(null) })) {
                try { operation(); fail("Expected transaction guard") } catch (_: IllegalStateException) { }
            }
        }
        assertNull(pending())
    }
    @Test(timeout = 10000) fun committedImportAndIntentBothSurviveReopening() = runBlocking {
        assertTrue(ingest() is SmsIngestResult.Inserted); val generation = requireNotNull(pending())
        val rows = db.transactionDao().getAllForSync(); reopen()
        assertEquals(generation, pending()); assertEquals(rows, db.transactionDao().getAllForSync()); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun outerRollbackDiscardsFinancialRowAndNewIntent() = runBlocking {
        try { db.withFinancialTransaction { ingest(); assertNotNull(journal().pendingGeneration()); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        reopen(); assertNull(pending()); assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun rollbackRetainsAnOlderCommittedGeneration() = runBlocking {
        ingest(); val before = pending()
        try { db.withFinancialTransaction { ingest(time = at + 1000); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        reopen(); assertEquals(before, pending()); assertEquals(1, db.transactionDao().getAllForSync().size); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun olderWorkerCannotClearANewerFinancialMutation() = runBlocking {
        ingest(); val old = requireNotNull(pending()); ingest(time = at + 1000); val latest = requireNotNull(pending())
        assertNotEquals(old, latest); assertFalse(db.withTransaction { journal().complete(old) })
        reopen(); assertEquals(latest, pending()); assertEquals(2, db.transactionDao().getAllForSync().size)
    }
    @Test(timeout = 10000) fun matchingCompletionClearsOnlyIntentAndNeverFinancialRows() = runBlocking {
        ingest(); val before = db.transactionDao().getAllForSync(); val generation = pending()
        assertTrue(db.withTransaction { journal().complete(generation) }); reopen()
        assertNull(pending()); assertEquals(before, db.transactionDao().getAllForSync())
    }
    @Test(timeout = 10000) fun rolledBackCompletionKeepsCommittedIntent() = runBlocking {
        ingest(); val generation = pending()
        try { db.withTransaction { assertTrue(journal().complete(generation)); error("synthetic rollback") } }
        catch (_: IllegalStateException) { }
        reopen(); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun independentProducersKeepIndependentPostCommitRequests() = runBlocking {
        db.withFinancialTransaction {
            ingest(); val first = journal().pendingGeneration(); ingest(time = at + 1000)
            assertNotEquals(first, journal().pendingGeneration()); assertEquals(0, requests)
        }
        assertEquals(2, requests); assertNotNull(pending()); assertEquals(2, db.transactionDao().getAllForSync().size)
    }
    @Test(timeout = 10000) fun suppressedThenDuplicateImportCreatesNoIntent() = runBlocking {
        assertTrue(ingest(schedule = false) is SmsIngestResult.Inserted)
        ingest(); assertNull(pending()); assertEquals(0, requests); assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    @Test(timeout = 10000) fun cancelledDispatchAfterCommitIsRecoveredWithoutFinancialReplay() = runBlocking {
        val repo = TransactionRepository(db) { throw CancellationException("synthetic process boundary") }
        try { ingest(repo); fail("Expected cancellation") } catch (_: CancellationException) { }
        val generation = pending(); val before = db.transactionDao().getAllForSync(); reopen()
        var retries = 0
        val recovery = SyncDispatchRecovery({ pending() != null }, { assertFalse(db.inTransaction()); retries++ }, { fail("Unexpected recovery failure") })
        assertEquals(SyncDispatchRecovery.Result.REQUESTED, recovery.recover())
        assertEquals(SyncDispatchRecovery.Result.ALREADY_CHECKED, recovery.recover())
        assertEquals(1, retries); assertEquals(generation, pending()); assertEquals(before, db.transactionDao().getAllForSync())
    }
    @Test(timeout = 10000) fun ordinarySchedulingFailureRetainsCommittedIntentAndRetryDoesNotRewriteIt() = runBlocking {
        val repo = TransactionRepository(db) { throw IllegalStateException("synthetic scheduling") }
        assertTrue(ingest(repo) is SmsIngestResult.Inserted); val generation = pending(); val before = db.transactionDao().getAllForSync()
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertFalse(repo.retrySyncScheduling()); reopen()
        assertEquals(generation, pending()); assertEquals(before, db.transactionDao().getAllForSync())
    }
    @Test(timeout = 10000) fun failedIntentWriteRollsBackFinancialIdentityAndDeferredRequests() = runBlocking {
        db.withTransaction {
            val j = journal(); j.complete(j.mark())
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_intent BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic intent write'); END")
        }
        var failed = false
        try { ingest() } catch (_: Exception) { failed = true }
        assertTrue(failed); assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertNull(pending()); assertEquals(0, requests)
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_intent") }
        assertTrue(ingest() is SmsIngestResult.Inserted); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun editedRecordAndSchedulingIntentCommitTogether() = runBlocking {
        db.transactionDao().insert(row); val repo = TransactionRepository(db) { assertFalse(db.inTransaction()); requests++ }
        val receipt = edit(repo).receipt; val generation = requireNotNull(pending()); reopen()
        assertEquals(receipt.after, db.transactionDao().findById(row.id)); assertEquals(generation, pending()); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun deletionAndDurableUndoEachPublishTheirOwnGeneration() = runBlocking {
        db.transactionDao().insert(row); var repo = TransactionRepository(db) { requests++ }
        val receipt = (repo.deleteTransaction(row) as TransactionDeleteResult.Deleted).receipt
        val deletedGeneration = requireNotNull(pending()); reopen(); repo = TransactionRepository(db) { requests++ }
        assertTrue(repo.undoDuplicateDeletion(receipt)); val undoGeneration = requireNotNull(pending())
        assertNotEquals(deletedGeneration, undoGeneration); assertFalse(db.withTransaction { journal().complete(deletedGeneration) })
        assertNull(db.localReviewDao().lastUndo()); assertNull(db.transactionDao().findById(row.id)?.deletedAt); assertEquals(2, requests)
    }
    @Test(timeout = 10000) fun localOnlyEditAndDeletionCreateNoSchedulingIntent() = runBlocking {
        val local = row.copy(syncStatus = "LOCAL_ONLY", source = "DEBUG_SYNTHETIC")
        db.transactionDao().insert(local); val repo = TransactionRepository(db) { requests++ }
        val edited = repo.updateTransaction(local, "EXPENSE", "خرید", "مصنوعی") as TransactionEditResult.Saved
        assertTrue(repo.deleteTransaction(edited.receipt.after) is TransactionDeleteResult.Deleted)
        assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun editUndoConsumesReceiptAfterCommitAndRetainsNewIntent() = runBlocking {
        db.transactionDao().insert(row); val repo = TransactionRepository(db) { requests++ }; val receipt = edit(repo).receipt
        val before = pending(); assertTrue(repo.undoTransactionEdit(receipt)); val after = requireNotNull(pending())
        assertTrue(receipt.consumed); assertNotEquals(before, after); assertFalse(repo.undoTransactionEdit(receipt)); reopen()
        assertEquals(after, pending()); assertEquals(row.category, db.transactionDao().findById(row.id)?.category); assertEquals(2, requests)
    }
    @Test(timeout = 10000) fun acceptedLearningPublishesIntentAndCannotConsumeReceiptTwice() = runBlocking {
        val learningRow = row.copy(merchantName = "فروشگاه مصنوعی")
        db.transactionDao().insert(learningRow); val repo = TransactionRepository(db) { requests++ }
        val receipt = (repo.updateTransaction(learningRow, "EXPENSE", "خرید", "مصنوعی") as TransactionEditResult.Saved).receipt
        val before = pending(); assertTrue(repo.learnFromConfirmedEdit(receipt)); val after = requireNotNull(pending())
        assertTrue(receipt.consumed); assertNotEquals(before, after); assertFalse(repo.learnFromConfirmedEdit(receipt)); val rules = db.learningRuleDao().getAll()
        assertEquals("MERCHANT", rules.single().matchType); assertEquals(1, rules.single().confirmations)
        reopen(); assertEquals(after, pending()); assertEquals(rules, db.learningRuleDao().getAll()); assertEquals(2, requests)
    }
    @Test(timeout = 10000) fun incompleteProfileCannotPublishInstallmentIntent() = runBlocking {
        db.transactionDao().insert(financialRow("payment"))
        db.withTransaction {
            val state = SyncStateStore(db.openHelper.writableDatabase, "synthetic-session")
            state.initialize("synthetic-dataset"); state.setMeta("profile_pull_complete", "false")
        }
        val repo = LearningRuleRepository(db) { assertFalse(db.inTransaction()); requests++ }
        repo.reconcileInstallments(); assertNull(pending()); assertEquals(0, requests)
        db.withTransaction { SyncStateStore(db.openHelper.writableDatabase, "synthetic-session").setMeta("profile_pull_complete", "true") }
        repo.reconcileInstallments(); val generation = requireNotNull(pending()); assertEquals(1, requests)
        repo.reconcileInstallments(); assertEquals(generation, pending()); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun nullAndDuplicateCompletionCannotConsumeANewGeneration() = runBlocking {
        ingest(); val old = pending()
        assertFalse(db.withTransaction { journal().complete(null) }); assertTrue(db.withTransaction { journal().complete(old) })
        assertFalse(db.withTransaction { journal().complete(old) }); ingest(time = at + 1000); val next = pending()
        assertFalse(db.withTransaction { journal().complete(old) }); assertEquals(next, pending())
        db.withTransaction {
            db.openHelper.writableDatabase.query("PRAGMA table_info(sync_dispatch_intent)").use {
                val names = mutableListOf<String>(); while (it.moveToNext()) names.add(it.getString(1)); assertEquals(listOf("slot", "generation"), names)
            }
        }
    }
    companion object { private const val NAME = "dispatch-intent-native.db" }
}
