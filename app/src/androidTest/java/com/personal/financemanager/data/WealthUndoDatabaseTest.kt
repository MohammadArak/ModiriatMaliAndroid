package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WealthUndoDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = WealthRepository(db)
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 25).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun row(id: String) = db.wealthItemDao().findById(id)
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun seed(kind: String = "ASSET") = requireNotNull(repo.save(null, kind, "synthetic", "sample", 100, "before", true))
    private suspend fun edit(expected: WealthItemEntity?) = requireNotNull(repo.saveWithUndo(expected, "LIABILITY", "changed", "other", 200, "after", false))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue(threw)
    }
    private suspend fun rejectMarker() = db.withTransaction {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_wealth_receipt BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic failure'); END")
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun creationUndoKeepsCurrentIdentityAsTombstoneAndPublishesIntent() = runBlocking {
        val receipt = edit(null); val generation = pending(); val restored = requireNotNull(repo.undo(receipt))
        assertNotNull(restored.deletedAt); assertEquals(receipt.after.id, restored.id); assertEquals(receipt.after.createdAt, restored.createdAt)
        assertTrue(restored.updatedAt > receipt.after.updatedAt); assertNotEquals(generation, pending()); assertEquals(restored, row(restored.id))
    }
    @Test(timeout = 10000) fun editUndoRestoresEveryOwnedFieldForAssetLiabilityAndReceivable() = runBlocking {
        for (kind in listOf("ASSET", "LIABILITY", "RECEIVABLE")) {
            val before = seed(kind); val receipt = edit(before); val restored = requireNotNull(repo.undo(receipt))
            assertEquals(before.copy(updatedAt = restored.updatedAt), restored)
            assertEquals(before.id, receipt.after.id); assertEquals(before.createdAt, receipt.after.createdAt)
            assertTrue(restored.updatedAt > receipt.after.updatedAt)
        }
    }
    @Test(timeout = 10000) fun deletionUndoRestoresTheCommittedRecordAndItsNetWorthFlag() = runBlocking {
        val before = seed().copy(includeInNetWorth = false); db.wealthItemDao().upsert(before)
        val receipt = requireNotNull(repo.deleteWithUndo(before)); val restored = requireNotNull(repo.undo(receipt))
        assertNotNull(receipt.after.deletedAt); assertEquals(before.copy(updatedAt = restored.updatedAt), restored)
        assertFalse(restored.includeInNetWorth)
    }
    @Test(timeout = 10000) fun creationUndoCannotDeleteLaterEdit() = runBlocking {
        val receipt = edit(null); val newer = requireNotNull(repo.save(receipt.after.id, "ASSET", "newer", "latest", 300, null))
        val generation = pending(); assertNull(repo.undo(receipt)); assertEquals(newer, row(newer.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun editUndoRejectsLaterLocalDeletion() = runBlocking {
        val receipt = edit(seed()); repo.delete(receipt.after.id); val newer = row(receipt.after.id); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(newer, row(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun deleteUndoCannotOverwriteServerResurrection() = runBlocking {
        val receipt = requireNotNull(repo.deleteWithUndo(seed())); val remote = receipt.after.copy(deletedAt = null, updatedAt = receipt.after.updatedAt + 10, amountToman = 500)
        db.wealthItemDao().upsert(remote); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(remote, row(remote.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun oldDeletionReceiptCannotConsumeNewDeletion() = runBlocking {
        val old = requireNotNull(repo.deleteWithUndo(seed())); val active = requireNotNull(repo.undo(old))
        val newer = requireNotNull(repo.deleteWithUndo(active)); val generation = pending()
        assertNull(repo.undo(old)); assertEquals(newer.after, row(newer.after.id)); assertEquals(generation, pending()); assertNotNull(repo.undo(newer))
    }
    @Test(timeout = 10000) fun serverChangeInvalidatesEditWithoutPublishingLocalIntent() = runBlocking {
        val receipt = edit(seed()); val remote = receipt.after.copy(note = "remote", updatedAt = receipt.after.updatedAt + 10)
        val generation = pending(); db.wealthItemDao().upsert(remote)
        assertEquals(generation, pending()); assertNull(repo.undo(receipt)); assertEquals(remote, row(remote.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun equalRevisionServerChangeStillInvalidatesReceipt() = runBlocking {
        val receipt = edit(seed()); val remote = receipt.after.copy(includeInNetWorth = true)
        db.wealthItemDao().upsert(remote); assertNull(repo.undo(receipt)); assertEquals(remote, row(remote.id))
    }
    @Test(timeout = 10000) fun identicalServerEchoLeavesUndoValid() = runBlocking {
        val receipt = edit(seed()); db.wealthItemDao().upsert(receipt.after); assertNotNull(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun receiptIsConsumedOnceEvenIfRawDaoResetsAfterImage() = runBlocking {
        val receipt = edit(seed()); assertNotNull(repo.undo(receipt)); db.wealthItemDao().upsert(receipt.after)
        val generation = pending(); assertNull(repo.undo(receipt)); assertEquals(receipt.after, row(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun concurrentUndoAcceptsExactlyOneCaller() = runBlocking {
        val receipt = edit(null); val results = List(8) { async(Dispatchers.Default) { repo.undo(receipt) } }.awaitAll()
        assertEquals(1, results.count { it != null }); assertNotNull(row(receipt.after.id)?.deletedAt)
    }
    @Test(timeout = 10000) fun staleEditAndDeleteInputsDoNotWriteOrPublishIntent() = runBlocking {
        val before = seed(); val newer = edit(before).after; val generation = pending()
        assertNull(repo.saveWithUndo(before, "ASSET", "stale", "sample", 500, null)); assertNull(repo.deleteWithUndo(before))
        assertEquals(newer, row(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun invalidCreationInputsProduceNoReceiptOrFinancialRows() = runBlocking {
        assertNull(repo.saveWithUndo(null, "OTHER", "sample", "sample", 100, null))
        assertNull(repo.saveWithUndo(null, "ASSET", " ", "sample", 100, null))
        assertNull(repo.saveWithUndo(null, "ASSET", "sample", "sample", 0, null))
        assertTrue(repo.getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun missingAndDeletedEditorSnapshotsCannotCreateOrResurrectItems() = runBlocking {
        val before = seed(); repo.delete(before.id); val deleted = requireNotNull(row(before.id)); val generation = pending()
        assertNull(repo.saveWithUndo(deleted, "ASSET", "sample", "sample", 200, null))
        assertNull(repo.deleteWithUndo(deleted)); assertEquals(deleted, row(before.id)); assertEquals(generation, pending())
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM wealth_items") }
        assertNull(repo.saveWithUndo(before, "ASSET", "sample", "sample", 200, null)); assertNull(repo.deleteWithUndo(before))
        assertTrue(repo.getAll().isEmpty()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun monotonicRevisionWorksWhenClockIsBehindExistingRecord() = runBlocking {
        val future = seed().copy(updatedAt = System.currentTimeMillis() + 1000000); db.wealthItemDao().upsert(future)
        val receipt = edit(future); assertEquals(future.updatedAt + 1, receipt.after.updatedAt)
        assertEquals(receipt.after.updatedAt + 1, requireNotNull(repo.undo(receipt)).updatedAt)
    }
    @Test(timeout = 10000) fun maxRevisionRejectsEditAndDeletionWithoutOverflow() = runBlocking {
        val max = seed().copy(updatedAt = Long.MAX_VALUE); db.wealthItemDao().upsert(max); val generation = pending()
        assertNull(repo.saveWithUndo(max, "ASSET", "changed", "sample", 200, null)); assertNull(repo.deleteWithUndo(max))
        assertNull(repo.save(max.id, "ASSET", "changed", "sample", 200, null)); assertNull(repo.delete(max.id))
        assertEquals(max, row(max.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedMarkerWriteRollsBackUndoAndReceiptRemainsRetryable() = runBlocking {
        val receipt = requireNotNull(repo.deleteWithUndo(seed())); val generation = pending(); rejectMarker()
        failed { repo.undo(receipt) }; assertEquals(receipt.after, row(receipt.after.id)); assertFalse(receipt.consumed); assertEquals(generation, pending())
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_wealth_receipt") }
        assertNotNull(repo.undo(receipt)); assertTrue(receipt.consumed)
    }
    @Test(timeout = 10000) fun failedMarkerWriteCannotIssueEditOrDeletionReceipt() = runBlocking {
        val before = seed(); val generation = pending(); rejectMarker()
        failed { repo.saveWithUndo(before, "ASSET", "changed", "sample", 200, null) }; failed { repo.deleteWithUndo(before) }
        assertEquals(before, row(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun receiptApisRejectRawAndOwnedCallerTransactions() = runBlocking {
        val receipt = edit(null); val generation = pending()
        failed { db.withTransaction { repo.undo(receipt) } }; failed { db.withFinancialTransaction { repo.undo(receipt) } }
        failed { db.withTransaction { repo.saveWithUndo(null, "ASSET", "sample", "sample", 200, null) } }
        failed { db.withFinancialTransaction { repo.deleteWithUndo(receipt.after) } }
        assertEquals(receipt.after, row(receipt.after.id)); assertFalse(receipt.consumed); assertEquals(generation, pending()); assertNotNull(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun dispatcherChangedCallerCannotConsumeReceiptBeforeOuterCommit() = runBlocking {
        val receipt = edit(null); val generation = pending()
        failed { db.withTransaction { withContext(Dispatchers.Default) { repo.undo(receipt) } } }
        assertEquals(receipt.after, row(receipt.after.id)); assertFalse(receipt.consumed); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun reopenedDatabaseCannotUseOldEphemeralReceipt() = runBlocking {
        val receipt = edit(null); val generation = pending(); db.close(); db = open()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, row(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun hardMissingRecordCannotBeRecreatedByOldReceipt() = runBlocking {
        val receipt = edit(null); db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM wealth_items") }
        val generation = pending(); assertNull(repo.undo(receipt)); assertNull(row(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun plainProducerOuterRollbackDiscardsBothFinancialWriteAndMarker() = runBlocking {
        val before = seed(); val generation = pending()
        failed { db.withTransaction { repo.save(before.id, "LIABILITY", "changed", "other", 200, null, false); error("synthetic rollback") } }
        assertEquals(before, row(before.id)); assertEquals(generation, pending())
    }
    companion object { private const val NAME = "wealth-undo-native.db" }
}
