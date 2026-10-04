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
class BudgetUndoDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = BudgetRepository(db)
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 24).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun row() = db.budgetDao().find("synthetic")
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun seed() = requireNotNull(repo.set("synthetic", 100))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue(threw)
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun creationUndoKeepsTombstoneAndAdvancesIntent() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100))
        val generation = pending(); val restored = requireNotNull(repo.undo(receipt))
        assertNotNull(restored.deletedAt); assertEquals(receipt.after.createdAt, restored.createdAt)
        assertTrue(restored.updatedAt > receipt.after.updatedAt); assertNotEquals(generation, pending())
        assertEquals(restored, row())
    }
    @Test(timeout = 10000) fun editUndoRestoresCommittedBeforeNotCallerGuess() = runBlocking {
        val before = seed(); val receipt = requireNotNull(repo.setWithUndo("synthetic", 200, before))
        val restored = requireNotNull(repo.undo(receipt))
        assertEquals(100L, restored.monthlyLimitToman); assertEquals(before.createdAt, restored.createdAt)
        assertTrue(restored.updatedAt > receipt.after.updatedAt); assertNull(restored.deletedAt)
    }
    @Test(timeout = 10000) fun toggleUndoRestoresEnabledWithoutChangingLimit() = runBlocking {
        val before = seed(); val receipt = requireNotNull(repo.setEnabledWithUndo(before, false))
        val restored = requireNotNull(repo.undo(receipt)); assertTrue(restored.enabled); assertEquals(100L, restored.monthlyLimitToman)
    }
    @Test(timeout = 10000) fun deletionUndoRestoresExactCommittedBudget() = runBlocking {
        val before = seed(); val receipt = requireNotNull(repo.deleteWithUndo(before))
        assertNotNull(receipt.after.deletedAt); val restored = requireNotNull(repo.undo(receipt))
        assertEquals(before.copy(updatedAt = restored.updatedAt), restored)
    }
    @Test(timeout = 10000) fun creationUndoCannotDeleteLaterEdit() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val newer = requireNotNull(repo.set("synthetic", 300))
        val generation = pending(); assertNull(repo.undo(receipt)); assertEquals(newer, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun editUndoRejectsLaterLocalToggle() = runBlocking {
        seed(); val receipt = requireNotNull(repo.setWithUndo("synthetic", 200))
        val newer = requireNotNull(repo.setEnabled("synthetic", false)); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(newer, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun deleteUndoRejectsRecreationOfSameCategory() = runBlocking {
        val receipt = requireNotNull(repo.deleteWithUndo(seed())); val newer = requireNotNull(repo.set("synthetic", 400))
        assertNull(repo.undo(receipt)); assertEquals(newer, row())
    }
    @Test(timeout = 10000) fun oldDeletionReceiptCannotConsumeNewDeletion() = runBlocking {
        val old = requireNotNull(repo.deleteWithUndo(seed())); val active = requireNotNull(repo.undo(old))
        val newer = requireNotNull(repo.deleteWithUndo(active)); val generation = pending()
        assertNull(repo.undo(old)); assertEquals(newer.after, row()); assertEquals(generation, pending())
        assertNotNull(repo.undo(newer))
    }
    @Test(timeout = 10000) fun changedServerBudgetInvalidatesReceiptWithoutNewIntent() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val remote = receipt.after.copy(monthlyLimitToman = 500, updatedAt = receipt.after.updatedAt + 10)
        val generation = pending(); repo.upsertFromServer(remote)
        assertEquals(generation, pending()); assertNull(repo.undo(receipt)); assertEquals(remote, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun equalRevisionServerChangeStillInvalidatesReceipt() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val remote = receipt.after.copy(enabled = false)
        repo.upsertFromServer(remote); assertNull(repo.undo(receipt)); assertEquals(remote, row())
    }
    @Test(timeout = 10000) fun identicalServerEchoDoesNotInvalidateUndo() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); repo.upsertFromServer(receipt.after)
        assertNotNull(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun receiptIsConsumedOnlyOnceEvenIfDatabaseIsResetToAfter() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); assertNotNull(repo.undo(receipt))
        db.budgetDao().upsert(receipt.after); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun concurrentUndoAcceptsExactlyOneCaller() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100))
        val results = List(8) { async(Dispatchers.Default) { repo.undo(receipt) } }.awaitAll()
        assertEquals(1, results.count { it != null }); assertNotNull(row()?.deletedAt)
    }
    @Test(timeout = 10000) fun staleEditToggleAndDeleteInputsDoNotWriteOrPublishIntent() = runBlocking {
        val before = seed(); val newer = requireNotNull(repo.set("synthetic", 200)); val generation = pending()
        assertNull(repo.setWithUndo("synthetic", 300, before)); assertNull(repo.setEnabledWithUndo(before, false)); assertNull(repo.deleteWithUndo(before))
        assertEquals(newer, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun invalidInputsAndMissingExpectedRecordProduceNoReceipt() = runBlocking {
        assertNull(repo.setWithUndo(" ", 100)); assertNull(repo.setWithUndo("synthetic", 0))
        val missing = BudgetEntity("synthetic", 100, true, 1, 2, null)
        assertNull(repo.setWithUndo("synthetic", 100, missing)); assertNull(repo.setEnabledWithUndo(missing, false)); assertNull(repo.deleteWithUndo(missing))
        assertNull(row()); assertNull(pending())
    }
    @Test(timeout = 10000) fun monotonicRevisionWorksWhenWallClockIsBehindExistingRow() = runBlocking {
        val future = seed().copy(updatedAt = System.currentTimeMillis() + 1000000); db.budgetDao().upsert(future)
        val receipt = requireNotNull(repo.setEnabledWithUndo(future, false))
        assertEquals(future.updatedAt + 1, receipt.after.updatedAt)
        assertEquals(receipt.after.updatedAt + 1, requireNotNull(repo.undo(receipt)).updatedAt)
    }
    @Test(timeout = 10000) fun maxRevisionRejectsAllMutationsWithoutOverflow() = runBlocking {
        val max = seed().copy(updatedAt = Long.MAX_VALUE); db.budgetDao().upsert(max); val generation = pending()
        assertNull(repo.setWithUndo("synthetic", 200, max)); assertNull(repo.setEnabledWithUndo(max, false)); assertNull(repo.deleteWithUndo(max))
        assertEquals(max, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedIntentWriteRollsBackUndoAndLeavesReceiptRetryable() = runBlocking {
        val receipt = requireNotNull(repo.deleteWithUndo(seed())); val generation = pending()
        db.withTransaction { db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_budget_undo BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic failure'); END") }
        failed { repo.undo(receipt) }
        assertEquals(receipt.after, row()); assertFalse(receipt.consumed); assertEquals(generation, pending())
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_budget_undo") }
        assertNotNull(repo.undo(receipt)); assertTrue(receipt.consumed)
    }
    @Test(timeout = 10000) fun failedIntentWriteCannotIssueMutationReceipt() = runBlocking {
        val before = seed(); val generation = pending()
        db.withTransaction { db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_budget_write BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic failure'); END") }
        failed { repo.deleteWithUndo(before) }; assertEquals(before, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun receiptApisRejectRawAndOwnedCallerTransactions() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val generation = pending()
        failed { db.withTransaction { repo.undo(receipt) } }
        failed { db.withFinancialTransaction { repo.undo(receipt) } }
        failed { db.withTransaction { repo.setWithUndo("synthetic", 200) } }
        failed { db.withFinancialTransaction { repo.deleteWithUndo(receipt.after) } }
        assertEquals(receipt.after, row()); assertFalse(receipt.consumed); assertEquals(generation, pending())
        assertNotNull(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun dispatcherChangedCallerCannotConsumeReceiptBeforeOuterCommit() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val generation = pending()
        failed { db.withTransaction { withContext(Dispatchers.Default) { repo.undo(receipt) } } }
        assertEquals(receipt.after, row()); assertFalse(receipt.consumed); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun differentDatabaseInstanceCannotUseEphemeralReceiptAfterReopen() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100)); val generation = pending(); db.close(); db = open()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun hardMissingRowCannotBeRecreatedByOldReceipt() = runBlocking {
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 100))
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM budgets") }
        val generation = pending(); assertNull(repo.undo(receipt)); assertNull(row()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun recreationUndoRestoresOriginalTombstoneInsteadOfActiveSnapshot() = runBlocking {
        repo.delete("synthetic") // Missing: no marker.
        val before = seed(); repo.delete(before.category); val tombstone = requireNotNull(row())
        val receipt = requireNotNull(repo.setWithUndo("synthetic", 200)); assertEquals(tombstone, receipt.before)
        val restored = requireNotNull(repo.undo(receipt))
        assertEquals(tombstone.deletedAt, restored.deletedAt); assertEquals(tombstone.monthlyLimitToman, restored.monthlyLimitToman)
        assertTrue(restored.updatedAt > receipt.after.updatedAt)
    }
    companion object { private const val NAME = "budget-undo-native.db" }
}

