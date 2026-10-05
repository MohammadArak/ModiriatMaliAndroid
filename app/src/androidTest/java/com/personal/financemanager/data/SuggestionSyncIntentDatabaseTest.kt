package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.financemanager.sync.SyncDispatchRecovery
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Actual file-backed Room transactions; synthetic records, never the private SMS corpus. */
@RunWith(AndroidJUnit4::class)
class SuggestionSyncIntentDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private var requests = 0
    private var rejectScheduling = false
    private lateinit var repo: TransactionRepository
    private fun repository() = TransactionRepository(db) {
        assertFalse(db.inTransaction()); requests++
        if (rejectScheduling) throw IllegalStateException("synthetic enqueue failure")
    }
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
        .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 30).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun clear() = db.withTransaction { val j = SyncDispatchJournal(db.openHelper.writableDatabase); j.complete(j.pendingGeneration()) }
    private fun reopen() { db.close(); db = open(); repo = repository() }
    private suspend fun rows() = db.transactionDao().getAllForSync()
    private fun row(id: String, sync: String = "SYNCED", merchant: String? = "فروشگاه مصنوعی",
        account: String = "1234567890") = TransactionEntity(
        id, "key-" + id, "EXPENSE", 85_000, "TOMAN", null, null, "ملت", account, "BANK", "",
        System.currentTimeMillis() - 1_000, 0, null, null, "یادداشت دستی", "PENDING", "SMS", 1.0,
        sync, merchant, null, merchant?.let { "PURCHASE" }, null, null, null, null, null, null, 1, 1, null)
    private suspend fun history(merchant: String? = "فروشگاه مصنوعی") {
        val old = row("history", "SYNCED", merchant).copy(status = "CONFIRMED", category = "خوراک",
            note = "  خرید خانه\nخط دوم  ", transactionAt = System.currentTimeMillis() - 86_400_000)
        db.transactionDao().insert(old)
    }
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false
        try { block() } catch (_: Exception) { threw = true }
        assertTrue("Expected rejection", threw)
    }
    private suspend fun rejectMarker() = db.withTransaction {
        val j = SyncDispatchJournal(db.openHelper.writableDatabase)
        if (j.pendingGeneration() == null) j.complete(j.mark())
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_suggestion_intent BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic intent failure'); END")
    }
    private suspend fun recover() = db.withTransaction { db.recoverPendingTransactionSyncIntent() }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open(); repo = repository() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun refreshAndIntentSurviveReopenAndPreserveManualDescription() = runBlocking {
        history(); val old = row("target"); db.transactionDao().insert(old); repo.refreshPendingSuggestions()
        val after = requireNotNull(db.transactionDao().findById(old.id)); val generation = requireNotNull(pending())
        assertEquals("خوراک", after.suggestedCategory); assertEquals("  خرید خانه\nخط دوم  ", after.suggestedReason)
        assertEquals(old.note, after.note); assertEquals("PENDING", after.syncStatus); assertTrue(after.updatedAt > old.updatedAt)
        assertEquals(old.copy(suggestedCategory = after.suggestedCategory, suggestedReason = after.suggestedReason,
            suggestionConfidence = after.suggestionConfidence, syncStatus = "PENDING", updatedAt = after.updatedAt), after)
        assertEquals(1, requests); reopen(); assertEquals(after, db.transactionDao().findById(old.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun unchangedRefreshDoesNotBumpRevisionIntentOrScheduling() = runBlocking {
        history(); db.transactionDao().insert(row("target")); repo.refreshPendingSuggestions()
        val before = rows(); val generation = pending(); repo.refreshPendingSuggestions()
        assertEquals(before, rows()); assertEquals(generation, pending()); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun localOnlyAndDebugSuggestionsStayLocalWithoutNewMarker() = runBlocking {
        history(); db.transactionDao().insert(row("local", "LOCAL_ONLY"))
        db.transactionDao().insert(row("debug", "SYNCED").copy(source = "DEBUG_SAMPLE")); repo.refreshPendingSuggestions()
        for (id in listOf("local", "debug")) {
            val after = requireNotNull(db.transactionDao().findById(id))
            assertEquals("خوراک", after.suggestedCategory); assertEquals("LOCAL_ONLY", after.syncStatus); assertTrue(after.updatedAt > 1)
        }
        assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun futureRevisionIsAdvancedAndExhaustedRevisionIsUntouched() = runBlocking {
        history(); val future = row("future").copy(updatedAt = System.currentTimeMillis() + 100_000)
        val max = row("max").copy(updatedAt = Long.MAX_VALUE)
        db.transactionDao().insert(future); db.transactionDao().insert(max); repo.refreshPendingSuggestions()
        assertEquals(future.updatedAt + 1, db.transactionDao().findById(future.id)?.updatedAt)
        assertEquals(max, db.transactionDao().findById(max.id)); assertEquals(1, requests)
    }
    @Test(timeout = 10000) fun deletedReviewedOldAndUnrelatedTargetsRemainUntouched() = runBlocking {
        history()
        val untouched = listOf(row("deleted").copy(deletedAt = 2), row("reviewed").copy(status = "CONFIRMED"),
            row("old").copy(transactionAt = System.currentTimeMillis() - 121L * 86_400_000),
            row("unrelated", merchant = "بی‌ارتباط"))
        untouched.forEach { db.transactionDao().insert(it) }; repo.refreshPendingSuggestions()
        untouched.forEach { assertEquals(it, db.transactionDao().findById(it.id)) }
        assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun oldAcknowledgementCannotClearNewSuggestion() = runBlocking {
        history(); val old = row("target", "PENDING"); db.transactionDao().insert(old); repo.refreshPendingSuggestions()
        assertEquals(0, db.transactionDao().markSyncedIfUnchanged(old.id, old.updatedAt))
        assertEquals("PENDING", db.transactionDao().findById(old.id)?.syncStatus); assertNotNull(pending())
    }
    @Test(timeout = 10000) fun staleDeletedAndReviewedDaoUpdatesHaveNoEffects() = runBlocking {
        val base = row("target"); db.transactionDao().insert(base)
        assertEquals(0, db.transactionDao().updateSuggestion(base.id, "x", "x", 1.0, "PENDING", 9, 0))
        assertEquals(base, db.transactionDao().findById(base.id))
        for (next in listOf(base.copy(deletedAt = 2), base.copy(status = "CONFIRMED"))) {
            db.transactionDao().update(next)
            assertEquals(0, db.transactionDao().updateSuggestion(base.id, "x", "x", 1.0, "PENDING", 9, 1))
            assertEquals(next, db.transactionDao().findById(next.id))
        }
        assertNull(pending())
    }
    @Test(timeout = 10000) fun failedIntentWriteRollsBackSuggestionRevisionAndStatus() = runBlocking {
        history(); val old = row("target"); db.transactionDao().insert(old); rejectMarker()
        failed { repo.refreshPendingSuggestions() }; reopen()
        assertEquals(old, db.transactionDao().findById(old.id)); assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun laterBatchWriteFailureRollsBackEarlierSuggestionsAndMarker() = runBlocking {
        history(); db.transactionDao().insert(row("a")); db.transactionDao().insert(row("b")); val before = rows()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_second_suggestion BEFORE UPDATE ON transactions WHEN NEW.id='b' BEGIN SELECT RAISE(ABORT,'synthetic second update'); END")
        failed { repo.refreshPendingSuggestions() }; reopen()
        assertEquals(before, rows()); assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun ownedOuterRollbackAndCancellationDiscardAllUpdatesAndRequests() = runBlocking {
        history(); db.transactionDao().insert(row("target")); val before = rows()
        failed { db.withFinancialTransaction { repo.refreshPendingSuggestions(); error("synthetic rollback") } }
        assertEquals(before, rows()); assertNull(pending()); assertEquals(0, requests)
        try { db.withFinancialTransaction { repo.refreshPendingSuggestions(); throw CancellationException("synthetic cancellation") } }
        catch (_: CancellationException) { }
        assertEquals(before, rows()); assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun caughtNestedFailureStillPreventsOuterCommit() = runBlocking {
        history(); db.transactionDao().insert(row("target")); val before = rows(); rejectMarker()
        failed { db.withFinancialTransaction {
            try { repo.refreshPendingSuggestions() } catch (_: Exception) { }
        } }
        assertEquals(before, rows()); assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun rawOuterTransactionIsRejectedBeforeSuggestionWrites() = runBlocking {
        history(); db.transactionDao().insert(row("target")); val before = rows()
        failed { db.withTransaction { repo.refreshPendingSuggestions() } }
        failed { db.withTransaction { withContext(Dispatchers.Default) { repo.refreshPendingSuggestions() } } }
        assertEquals(before, rows()); assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun schedulingFailureDoesNotRepeatCommittedSuggestionsOnRetry() = runBlocking {
        history(); db.transactionDao().insert(row("target")); rejectScheduling = true; repo.refreshPendingSuggestions()
        val before = rows(); val generation = pending(); assertTrue(repo.syncSchedulingRetryNeeded.value)
        rejectScheduling = false; assertTrue(repo.retrySyncScheduling())
        assertEquals(before, rows()); assertEquals(generation, pending()); assertEquals(2, requests)
    }
    @Test(timeout = 10000) fun concurrentRefreshesScheduleOnlyOneChangedBatch() = runBlocking {
        history(); db.transactionDao().insert(row("target"))
        coroutineScope { List(8) { async(Dispatchers.IO) { repo.refreshPendingSuggestions() } }.awaitAll() }
        assertEquals(1, requests); assertEquals("خوراک", db.transactionDao().findById("target")?.suggestedCategory)
    }
    @Test(timeout = 10000) fun oneBatchSchedulesOnceAndDoesNotChangeFinancialRowsCount() = runBlocking {
        history(); for (id in listOf("a", "b", "c")) db.transactionDao().insert(row(id))
        val ids = rows().map { it.id }; repo.refreshPendingSuggestions()
        assertEquals(ids, rows().map { it.id }); assertEquals(1, requests); assertNotNull(pending())
        for (id in listOf("a", "b", "c")) assertEquals("PENDING", db.transactionDao().findById(id)?.syncStatus)
    }
    @Test(timeout = 10000) fun unpairedIngestionRetainsSuggestionIntentEvenWithSchedulingDeferred() = runBlocking {
        history(merchant = null)
        val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"
        val parsed = requireNotNull(com.personal.financemanager.parser.GenericBankSmsParser.parse("Bank Mellat", body))
        val old = requireNotNull(db.transactionDao().findById("history"))
        db.transactionDao().update(old.copy(bankName = parsed.bankName, accountHint = parsed.accountHint,
            amount = parsed.amount, amountUnit = parsed.amountUnit))
        val result = repo.ingestSmsDetailed("Bank Mellat",
            body,
            System.currentTimeMillis(), scheduleSync = false)
        assertTrue(result is SmsIngestResult.Inserted)
        val inserted = rows().single { it.status == "PENDING" }
        assertEquals("خوراک", inserted.suggestedCategory); assertEquals("  خرید خانه\nخط دوم  ", inserted.suggestedReason)
        assertNotNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun legacyPendingAndTombstoneRecoveryChangesOnlyMarkerAcrossReopen() = runBlocking {
        db.transactionDao().insert(row("old", "PENDING").copy(transactionAt = 0))
        db.transactionDao().insert(row("deleted", "PENDING").copy(deletedAt = 4))
        val before = rows(); assertTrue(recover()); val generation = requireNotNull(pending()); reopen()
        assertEquals(before, rows()); assertEquals(generation, pending()); assertTrue(recover()); assertEquals(generation, pending())
        assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun healthySyncedAndLocalOnlyRecoveryDoesNotCreateOperationalTable() = runBlocking {
        db.transactionDao().insert(row("synced", "SYNCED")); db.transactionDao().insert(row("local", "LOCAL_ONLY"))
        assertFalse(recover()); assertNull(pending())
        val count = db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM sqlite_master WHERE name='sync_dispatch_intent'").use { it.moveToFirst(); it.getInt(0) }
        assertEquals(0, count); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun legacyDebugPendingNeverTriggersRecovery() = runBlocking {
        val old = row("debug", "PENDING").copy(source = "DEBUG_IMPORT"); db.transactionDao().insert(old)
        assertFalse(recover()); assertNull(pending()); assertEquals(listOf(old), rows())
    }
    @Test(timeout = 10000) fun existingIntentIsPreservedEvenWithoutPendingTransactions() = runBlocking {
        val generation = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).mark() }
        assertTrue(recover()); assertEquals(generation, pending()); assertTrue(rows().isEmpty())
    }
    @Test(timeout = 10000) fun failedLegacyMarkerWriteKeepsFinancialRowsAndCanRetryAfterReopen() = runBlocking {
        val old = row("legacy", "PENDING"); db.transactionDao().insert(old); rejectMarker()
        failed { recover() }; assertEquals(listOf(old), rows()); assertNull(pending())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_suggestion_intent"); reopen()
        assertTrue(recover()); assertNotNull(pending()); assertEquals(listOf(old), rows())
    }
    @Test(timeout = 10000) fun legacyRecoveryRequiresTransactionAndOuterRollbackDiscardsMarker() = runBlocking {
        db.transactionDao().insert(row("legacy", "PENDING"))
        failed { db.recoverPendingTransactionSyncIntent() }
        failed { db.withTransaction { assertTrue(db.recoverPendingTransactionSyncIntent()); error("synthetic rollback") } }
        assertNull(pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun staleWorkerGenerationCannotClearRecoveredThenNewerIntent() = runBlocking {
        history(); db.transactionDao().insert(row("legacy", "PENDING")); assertTrue(recover())
        val old = requireNotNull(pending()); repo.refreshPendingSuggestions(); val next = requireNotNull(pending())
        assertNotEquals(old, next)
        assertFalse(db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).complete(old) })
        assertEquals(next, pending())
    }
    @Test(timeout = 10000) fun recoveryActorSchedulesAfterCommitWithoutReplayingFinancialRows() = runBlocking {
        db.transactionDao().insert(row("legacy", "PENDING")); val before = rows()
        val actor = SyncDispatchRecovery({ recover() }, { assertFalse(db.inTransaction()); requests++ }, { fail("Unexpected warning") })
        assertEquals(SyncDispatchRecovery.Result.REQUESTED, actor.recover())
        assertEquals(SyncDispatchRecovery.Result.ALREADY_CHECKED, actor.recover())
        assertEquals(before, rows()); assertNotNull(pending()); assertEquals(1, requests)
    }
    companion object { private const val NAME = "suggestion-intent-native-test.db" }
}
