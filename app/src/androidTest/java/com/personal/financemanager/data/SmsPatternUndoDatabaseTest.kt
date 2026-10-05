package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.core.app.ApplicationProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@RunWith(AndroidJUnit4::class)
class SmsPatternUndoDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = SmsPatternRepository(db)
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
        .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 43).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private fun draft() = SmsPatternDraft(name = "synthetic", bankName = "bank", action = "IGNORE",
        senderContains = "BANK", requiredTerms = "sample")
    private suspend fun created() = requireNotNull(repo.saveWithUndo(null, draft()))
    private suspend fun seed() = requireNotNull(created().after)
    private suspend fun row(id: String) = db.smsPatternDao().findById(id)
    private suspend fun token(id: String) = db.withTransaction { SmsPatternChangeJournal(db.openHelper.writableDatabase).generation(id) }
    private suspend fun edit(old: SmsPatternEntity) = requireNotNull(repo.saveWithUndo(old, old.toDraft().copy(name = "changed")))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue("Expected rejection", threw)
    }
    private fun rejectToken() { db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER reject_pattern_generation BEFORE INSERT ON local_sms_pattern_changes BEGIN SELECT RAISE(ABORT,'synthetic failure'); END") }
    private fun allowToken() { db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_pattern_generation") }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun creationUndoDeletesOnlyCreatedPattern() = runBlocking {
        val receipt = created(); val other = seed()
        assertTrue(repo.undo(receipt)); assertNull(row(requireNotNull(receipt.after).id)); assertEquals(other, row(other.id))
    }
    @Test(timeout = 10000) fun editUndoRestoresSettingsWithNewerRevision() = runBlocking {
        val old = seed(); val receipt = edit(old); assertTrue(repo.undo(receipt))
        val restored = requireNotNull(row(old.id)); assertEquals(old, restored.copy(updatedAt = old.updatedAt))
        assertTrue(restored.updatedAt > requireNotNull(receipt.after).updatedAt)
    }
    @Test(timeout = 10000) fun toggleUndoRetainsIdentityAndAllOtherSettings() = runBlocking {
        val old = seed(); val receipt = requireNotNull(repo.setEnabledWithUndo(old, false))
        assertFalse(requireNotNull(row(old.id)).enabled); assertTrue(repo.undo(receipt))
        assertEquals(old, requireNotNull(row(old.id)).copy(updatedAt = old.updatedAt))
    }
    @Test(timeout = 10000) fun deletionUndoRestoresSameIdentityAndNewerRevision() = runBlocking {
        val old = seed(); val receipt = requireNotNull(repo.deleteWithUndo(old)); assertNull(row(old.id))
        assertTrue(repo.undo(receipt)); val restored = requireNotNull(row(old.id))
        assertEquals(old, restored.copy(updatedAt = old.updatedAt)); assertTrue(restored.updatedAt > receipt.revision)
    }
    @Test(timeout = 10000) fun receiptCanBeConsumedOnlyOnceEvenAfterFlagReset() = runBlocking {
        val receipt = created(); assertTrue(repo.undo(receipt)); assertFalse(repo.undo(receipt))
        receipt.consumed = false; assertFalse(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun concurrentUndoHasOnlyOneWinner() = runBlocking {
        val receipt = created()
        val results = listOf(async(Dispatchers.Default) { repo.undo(receipt) }, async(Dispatchers.Default) { repo.undo(receipt) }).awaitAll()
        assertEquals(1, results.count { it })
    }
    @Test(timeout = 10000) fun invalidCreationDoesNotInstallJournalOrCreateSetting() = runBlocking {
        assertNull(repo.saveWithUndo(null, draft().copy(name = " ")))
        assertNull(repo.saveWithUndo(null, draft().copy(id = "arbitrary")))
        assertNull(repo.saveWithUndo(null, draft().copy(createdAt = 1)))
        assertNull(token("arbitrary")); assertTrue(db.smsPatternDao().observeAll().first().isEmpty())
        db.openHelper.writableDatabase.query("SELECT 1 FROM sqlite_master WHERE name='local_sms_pattern_changes'").use { assertFalse(it.moveToFirst()) }
    }
    @Test(timeout = 10000) fun staleEditToggleAndDeleteCannotOverwriteLatest() = runBlocking {
        val old = seed(); val latest = requireNotNull(edit(old).after); val generation = token(old.id)
        assertNull(repo.saveWithUndo(old, old.toDraft())); assertNull(repo.setEnabledWithUndo(old, false))
        assertNull(repo.deleteWithUndo(old)); assertEquals(latest, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun missingExpectedPatternCannotBeResurrectedBySave() = runBlocking {
        val old = seed(); repo.deleteWithUndo(old)
        assertNull(repo.saveWithUndo(old, old.toDraft())); assertNull(repo.setEnabledWithUndo(old, false))
        assertNull(repo.deleteWithUndo(old)); assertNull(row(old.id))
    }
    @Test(timeout = 10000) fun mismatchedDraftIdentityAndCreationTimeAreRejected() = runBlocking {
        val old = seed(); val generation = token(old.id)
        assertNull(repo.saveWithUndo(old, old.toDraft().copy(id = "different")))
        assertNull(repo.saveWithUndo(old, old.toDraft().copy(createdAt = old.createdAt + 1)))
        assertEquals(old, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun unchangedToggleDoesNotIssueReceiptOrAdvanceGeneration() = runBlocking {
        val old = seed(); val generation = token(old.id)
        assertNull(repo.setEnabledWithUndo(old, old.enabled)); assertEquals(old, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun futureRevisionAlwaysAdvancesMonotonically() = runBlocking {
        val old = seed().copy(updatedAt = System.currentTimeMillis() + 100_000)
        db.smsPatternDao().upsert(old); val receipt = edit(old)
        assertEquals(old.updatedAt + 1, requireNotNull(receipt.after).updatedAt)
        assertTrue(repo.undo(receipt)); assertEquals(old.updatedAt + 2, requireNotNull(row(old.id)).updatedAt)
    }
    @Test(timeout = 10000) fun exhaustedRevisionRejectsSaveToggleAndDelete() = runBlocking {
        val old = seed().copy(updatedAt = Long.MAX_VALUE); db.smsPatternDao().upsert(old); val generation = token(old.id)
        assertNull(repo.saveWithUndo(old, old.toDraft())); assertNull(repo.setEnabledWithUndo(old, false))
        assertNull(repo.deleteWithUndo(old)); assertEquals(old, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun laterGuardedEditInvalidatesOlderUndo() = runBlocking {
        val old = seed(); val first = edit(old); val latest = requireNotNull(edit(requireNotNull(first.after)).after)
        assertFalse(repo.undo(first)); assertEquals(latest, row(old.id))
    }
    @Test(timeout = 10000) fun rawExactEchoInvalidatesReceiptEvenWithIdenticalRevision() = runBlocking {
        val receipt = created(); val after = requireNotNull(receipt.after); val generation = token(after.id)
        db.smsPatternDao().upsert(after); assertNotEquals(generation, token(after.id))
        assertFalse(repo.undo(receipt)); assertEquals(after, row(after.id))
    }
    @Test(timeout = 10000) fun rawFieldChangeWithoutRevisionCannotBeOverwritten() = runBlocking {
        val old = seed(); val receipt = edit(old); val latest = requireNotNull(receipt.after).copy(priority = 999)
        db.smsPatternDao().upsert(latest); assertFalse(repo.undo(receipt)); assertEquals(latest, row(old.id))
    }
    @Test(timeout = 10000) fun rawDeleteRecreateDeleteCycleInvalidatesOldDeletionUndo() = runBlocking {
        val old = seed(); val receipt = requireNotNull(repo.deleteWithUndo(old))
        db.smsPatternDao().upsert(old); db.smsPatternDao().delete(old)
        assertFalse(repo.undo(receipt)); assertNull(row(old.id))
    }
    @Test(timeout = 10000) fun guardedDeleteRecreateDeleteCycleInvalidatesOldDeletionUndo() = runBlocking {
        val old = seed(); val first = requireNotNull(repo.deleteWithUndo(old)); assertTrue(repo.undo(first))
        val second = requireNotNull(repo.deleteWithUndo(requireNotNull(row(old.id))))
        first.consumed = false; assertFalse(repo.undo(first)); assertTrue(repo.undo(second))
    }
    @Test(timeout = 10000) fun failedSaveRollsBackSettingAndTokenWithoutReceipt() = runBlocking {
        val old = seed(); val generation = token(old.id); rejectToken(); var issued: SmsPatternUndoReceipt? = null
        failed { issued = repo.saveWithUndo(old, old.toDraft().copy(name = "new")) }
        assertNull(issued); assertEquals(old, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun failedToggleAndDeleteRetainSettingAndToken() = runBlocking {
        val old = seed(); val generation = token(old.id); rejectToken()
        failed { repo.setEnabledWithUndo(old, false) }; failed { repo.deleteWithUndo(old) }
        assertEquals(old, row(old.id)); assertEquals(generation, token(old.id))
    }
    @Test(timeout = 10000) fun failedUndoIsUnconsumedAndCanRetryAfterStorageRepair() = runBlocking {
        val old = seed(); val receipt = edit(old); val after = row(old.id); val generation = token(old.id); rejectToken()
        failed { repo.undo(receipt) }; assertFalse(receipt.consumed); assertEquals(after, row(old.id)); assertEquals(generation, token(old.id))
        allowToken(); assertTrue(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun rollbackOfRawMutationPreservesReceiptValidity() = runBlocking {
        val receipt = created(); val after = requireNotNull(receipt.after); val generation = token(after.id)
        failed { db.withTransaction { db.smsPatternDao().delete(after); error("rollback") } }
        assertEquals(after, row(after.id)); assertEquals(generation, token(after.id)); assertTrue(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun rawOuterTransactionRejectsEveryReceiptOperation() = runBlocking {
        val receipt = created(); val old = requireNotNull(receipt.after); val generation = token(old.id)
        db.withTransaction {
            failed { repo.saveWithUndo(old, old.toDraft()) }; failed { repo.setEnabledWithUndo(old, false) }
            failed { repo.deleteWithUndo(old) }; failed { repo.undo(receipt) }
        }
        assertEquals(old, row(old.id)); assertEquals(generation, token(old.id)); assertFalse(receipt.consumed)
    }
    @Test(timeout = 10000) fun ownedOuterTransactionRejectsEveryReceiptOperation() = runBlocking {
        val receipt = created(); val old = requireNotNull(receipt.after)
        db.withFinancialTransaction {
            failed { repo.saveWithUndo(old, old.toDraft()) }; failed { repo.setEnabledWithUndo(old, false) }
            failed { repo.deleteWithUndo(old) }; failed { repo.undo(receipt) }
        }
        assertEquals(old, row(old.id)); assertFalse(receipt.consumed)
    }
    @Test(timeout = 10000) fun changedDispatcherOuterTransactionCannotIssueReceipt() = runBlocking {
        val old = seed()
        db.withTransaction { withContext(Dispatchers.Default) { failed { repo.deleteWithUndo(old) } } }
        assertEquals(old, row(old.id))
    }
    @Test(timeout = 10000) fun databaseReopenRetainsTokensButInvalidatesRamReceipt() = runBlocking {
        val receipt = created(); val after = requireNotNull(receipt.after); val generation = token(after.id)
        db.close(); db = open()
        assertEquals(after, row(after.id)); assertEquals(generation, token(after.id)); assertFalse(repo.undo(receipt))
        db.smsPatternDao().upsert(after); assertNotEquals(generation, token(after.id))
    }
    @Test(timeout = 10000) fun unrelatedPatternChangesDoNotInvalidateUndo() = runBlocking {
        val old = seed(); val receipt = edit(old); val other = seed()
        repo.setEnabledWithUndo(other, false); assertTrue(repo.undo(receipt))
        assertFalse(requireNotNull(row(other.id)).enabled)
    }
    @Test(timeout = 10000) fun patternActionsDoNotScheduleFinancialSync() = runBlocking {
        val old = seed(); val receipt = edit(old); assertTrue(repo.undo(receipt)); repo.deleteWithUndo(requireNotNull(row(old.id)))
        db.withTransaction { assertNull(SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration()) }
        assertTrue(db.transactionDao().getAllForSync().isEmpty())
    }
    companion object { private const val NAME = "sms-pattern-undo-native.db" }
}

