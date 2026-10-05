package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.financemanager.sync.SyncDispatchRecovery
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.runner.RunWith

/** Required native encrypted Room producer-intent equivalents; synthetic fixtures only. */
@RunWith(AndroidJUnit4::class)
class FinancialProducerIntentDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val budgets get() = BudgetRepository(db)
    private val wealth get() = WealthRepository(db)
    private val goals get() = FinancialGoalRepository(db)
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 23).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private fun journal() = SyncDispatchJournal(db.openHelper.writableDatabase)
    private suspend fun pending() = db.withTransaction { journal().pendingGeneration() }
    private suspend fun clear() = db.withTransaction { val j = journal(); j.complete(j.pendingGeneration()) }
    private fun reopen() { db.close(); db = open() }
    private suspend fun asset(id: String? = null) = requireNotNull(wealth.save(id, "ASSET", "نمونه", "سایر", 200_000, null))
    private suspend fun goal() = requireNotNull(goals.saveGoal(null, "هدف نمونه", "سایر", 100_000, null, "MEDIUM"))
    private suspend fun rejectIntentWrites() = db.withTransaction {
        val j = journal(); if (j.pendingGeneration() == null) j.complete(j.mark())
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_producer_intent BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic intent failure'); END")
    }
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue("Expected write failure", threw)
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun budgetCreationAndIntentSurviveReopenWithoutUiScheduling() = runBlocking {
        val saved = requireNotNull(budgets.set("خوراک", 500_000)); val generation = requireNotNull(pending()); reopen()
        assertEquals(saved, budgets.getAll().single()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun budgetToggleDeleteAndRestoreEachAdvanceTheIntent() = runBlocking {
        val saved = requireNotNull(budgets.set("خوراک", 500_000)); val first = pending()
        val disabled = requireNotNull(budgets.setEnabled(saved.category, false)); val second = pending(); assertNotEquals(first, second)
        val receipt = requireNotNull(budgets.deleteWithUndo(disabled)); assertEquals(disabled, receipt.before); val third = pending(); assertNotEquals(second, third)
        val restored = requireNotNull(budgets.undo(receipt)); val fourth = pending(); assertNotEquals(third, fourth); reopen()
        assertEquals(restored, budgets.getAll().single()); assertFalse(restored.enabled); assertEquals(fourth, pending())
    }
    @Test(timeout = 10000) fun invalidOrMissingBudgetOperationsCreateNoIntent() = runBlocking {
        assertNull(budgets.set(" ", 1)); assertNull(budgets.set("خوراک", 0)); assertNull(budgets.setEnabled("missing", false)); assertNull(budgets.delete("missing"))
        assertNull(pending()); assertTrue(budgets.getAll().isEmpty())
    }
    @Test(timeout = 10000) fun budgetOuterRollbackDiscardsBothRecordAndIntent() = runBlocking {
        failed { db.withTransaction { budgets.set("خوراک", 500_000); error("synthetic rollback") } }
        reopen(); assertTrue(budgets.getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun failedBudgetIntentWriteCannotCommitTheBudget() = runBlocking {
        rejectIntentWrites(); failed { budgets.set("خوراک", 500_000) }; reopen()
        assertTrue(budgets.getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun serverBudgetMergeDoesNotPublishOrReplaceALocalIntent() = runBlocking {
        val remote = BudgetEntity("server", 100_000, true, 10, 20, null)
        budgets.upsertFromServer(remote); assertNull(pending())
        budgets.set("local", 200_000); val before = pending()
        budgets.upsertFromServer(remote.copy(updatedAt = 30)); budgets.upsertFromServer(remote.copy(updatedAt = 1, monthlyLimitToman = 1))
        assertEquals(before, pending()); assertEquals(100_000L, budgets.getAll().single { it.category == "server" }.monthlyLimitToman)
    }
    @Test(timeout = 10000) fun wealthEditPreservesIdentityAndNewIntentAcrossReopen() = runBlocking {
        val before = asset(); val first = pending()
        val after = requireNotNull(wealth.save(before.id, "LIABILITY", "بدهی نمونه", "سایر", 300_000, "مصنوعی", false))
        val second = pending(); assertNotEquals(first, second); reopen()
        assertEquals(after, wealth.getAll().single()); assertEquals(before.id, after.id); assertEquals(before.createdAt, after.createdAt); assertEquals(second, pending())
    }
    @Test(timeout = 10000) fun wealthDeletionAndRestoreEachRetainTheirSchedulingIntent() = runBlocking {
        val saved = asset(); val first = pending(); val receipt = requireNotNull(wealth.deleteWithUndo(saved)); val second = pending(); assertNotEquals(first, second)
        assertNotNull(wealth.getAll().single().deletedAt); val restored = requireNotNull(wealth.undo(receipt)); val third = pending(); assertNotEquals(second, third); reopen()
        assertEquals(restored, wealth.getAll().single()); assertEquals(third, pending())
    }
    @Test(timeout = 10000) fun invalidWealthAndMissingDeletionCreateNoIntent() = runBlocking {
        assertNull(wealth.save(null, "OTHER", "نمونه", "سایر", 1, null)); assertNull(wealth.save(null, "ASSET", " ", "سایر", 1, null))
        assertNull(wealth.save(null, "ASSET", "نمونه", "سایر", 0, null)); wealth.delete("missing")
        assertNull(pending()); assertTrue(wealth.getAll().isEmpty())
    }
    @Test(timeout = 10000) fun failedWealthIntentWriteRetainsOldRecordAndGeneration() = runBlocking {
        val before = asset(); val generation = pending(); rejectIntentWrites()
        failed { wealth.save(before.id, "LIABILITY", "تغییر نمونه", "سایر", 1, null) }; reopen()
        assertEquals(before, wealth.getAll().single()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun wealthDeleteRollbackRetainsRecordAndPriorIntent() = runBlocking {
        val before = asset(); val generation = pending()
        failed { db.withTransaction { wealth.delete(before.id); error("synthetic rollback") } }; reopen()
        assertEquals(before, wealth.getAll().single()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun goalStatusAndSnapshotRestorePublishNewIntent() = runBlocking {
        val saved = goal(); val first = pending(); val receipt = requireNotNull(goals.setStatusWithUndo(saved, "PAUSED")); assertEquals("PAUSED", receipt.after.status)
        val second = pending(); assertNotEquals(first, second); val restored = requireNotNull(goals.undo(receipt))
        val third = pending(); assertNotEquals(second, third); reopen()
        assertEquals(restored, db.financialGoalDao().findById(saved.id)); assertEquals(third, pending())
    }
    @Test(timeout = 10000) fun movementAndDerivedGoalStatusCommitWithTheSameIntent() = runBlocking {
        val saved = goal(); val first = pending(); val movement = requireNotNull(goals.addMovement(saved.id, 100_000, "مصنوعی"))
        val second = pending(); assertNotEquals(first, second); reopen()
        assertEquals(movement, db.goalMovementDao().getAll().single()); assertEquals("COMPLETED", db.financialGoalDao().findById(saved.id)?.status)
        assertEquals(100_000L, db.goalMovementDao().activeBalance(saved.id)); assertEquals(second, pending())
    }
    @Test(timeout = 10000) fun goalDeletionAndRestorePreserveChildrenAndIntent() = runBlocking {
        val saved = goal(); val movement = requireNotNull(goals.addMovement(saved.id, 40_000, null)); val before = pending()
        val receipt = requireNotNull(goals.deleteGoalWithUndo(requireNotNull(db.financialGoalDao().findById(saved.id)))); val deleted = pending(); assertNotEquals(before, deleted)
        assertNotNull(db.financialGoalDao().findById(saved.id)?.deletedAt); assertNotNull(db.goalMovementDao().findById(movement.id)?.deletedAt)
        val restored = requireNotNull(goals.undo(receipt)); val next = pending(); assertNotEquals(deleted, next); reopen()
        assertEquals(restored, db.financialGoalDao().findById(saved.id)); assertNull(db.goalMovementDao().findById(movement.id)?.deletedAt)
        assertEquals(40_000L, db.goalMovementDao().activeBalance(saved.id)); assertEquals(next, pending())
    }
    @Test(timeout = 10000) fun movementDeleteAndRestoreRecalculateGoalWithNewIntent() = runBlocking {
        val saved = goal(); val movement = requireNotNull(goals.addMovement(saved.id, 100_000, null)); val first = pending()
        val receipt = requireNotNull(goals.deleteMovementWithUndo(movement)); assertEquals(movement, receipt.beforeMovements.single()); val second = pending(); assertNotEquals(first, second)
        assertEquals("ACTIVE", db.financialGoalDao().findById(saved.id)?.status); assertNotNull(goals.undo(receipt)); val restored = requireNotNull(db.goalMovementDao().findById(movement.id))
        val third = pending(); assertNotEquals(second, third); reopen(); assertEquals(restored, db.goalMovementDao().findById(movement.id))
        assertEquals("COMPLETED", db.financialGoalDao().findById(saved.id)?.status); assertEquals(third, pending())
    }
    @Test(timeout = 10000) fun rejectedGoalAndMovementOperationsKeepTheExistingIntent() = runBlocking {
        goals.deleteGoal("missing"); assertNull(pending()); assertNull(goals.saveGoal(null, " ", "سایر", 1, null, "MEDIUM"))
        val saved = goal(); val before = pending()
        assertNull(goals.setStatus(saved.id, "OTHER")); assertNull(goals.setStatus("missing", "ACTIVE"))
        assertNull(goals.addMovement(saved.id, 0, null)); assertNull(goals.addMovement(saved.id, -1, null)); assertNull(goals.addMovement("missing", 1, null)); assertNull(goals.deleteMovement("missing"))
        assertEquals(before, pending()); assertTrue(db.goalMovementDao().getAll().isEmpty())
    }
    @Test(timeout = 10000) fun deletedGoalCannotAcceptStatusOrMovementAndPublishIntent() = runBlocking {
        val saved = goal(); val movement = requireNotNull(goals.addMovement(saved.id, 10_000, null)); goals.deleteGoal(saved.id); clear()
        assertNull(goals.setStatus(saved.id, "ACTIVE")); assertNull(goals.saveGoalWithUndo(saved, "x", "sample", 1, null, "LOW")); assertNull(goals.addMovement(saved.id, 1, null)); assertNull(goals.deleteMovementWithUndo(movement))
        assertNull(pending()); assertNotNull(db.goalMovementDao().findById(movement.id)?.deletedAt)
    }
    @Test(timeout = 10000) fun failedMovementIntentRollsBackMovementAndCompletedGoalStatus() = runBlocking {
        val saved = goal(); val before = pending(); rejectIntentWrites(); failed { goals.addMovement(saved.id, 100_000, null) }; reopen()
        assertEquals(saved, db.financialGoalDao().findById(saved.id)); assertTrue(db.goalMovementDao().getAll().isEmpty()); assertEquals(before, pending())
    }
    @Test(timeout = 10000) fun failedGoalDeleteIntentRollsBackParentAndChildrenTombstones() = runBlocking {
        val saved = goal(); val movement = requireNotNull(goals.addMovement(saved.id, 40_000, null)); val parentBefore = db.financialGoalDao().findById(saved.id); val before = pending(); rejectIntentWrites()
        failed { goals.deleteGoal(saved.id) }; reopen(); assertEquals(parentBefore, db.financialGoalDao().findById(saved.id))
        assertEquals(movement, db.goalMovementDao().findById(movement.id)); assertEquals(before, pending())
    }
    @Test(timeout = 10000) fun failedGoalRestoreIntentKeepsDeletedParentAndChildren() = runBlocking {
        val saved = goal(); val movement = requireNotNull(goals.addMovement(saved.id, 40_000, null)); val receipt = requireNotNull(goals.deleteGoalWithUndo(requireNotNull(db.financialGoalDao().findById(saved.id))))
        val parentBefore = db.financialGoalDao().findById(saved.id); val childBefore = db.goalMovementDao().findById(movement.id); val before = pending(); rejectIntentWrites()
        failed { goals.undo(receipt) }; reopen()
        assertEquals(parentBefore, db.financialGoalDao().findById(saved.id)); assertEquals(childBefore, db.goalMovementDao().findById(movement.id)); assertEquals(before, pending())
    }
    @Test(timeout = 10000) fun compositeOuterRollbackDiscardsAllThreeProducerKindsAndIntent() = runBlocking {
        failed { db.withTransaction { budgets.set("خوراک", 500_000); asset(); goal(); error("synthetic outer rollback") } }; reopen()
        assertTrue(budgets.getAll().isEmpty()); assertTrue(wealth.getAll().isEmpty()); assertTrue(db.financialGoalDao().getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun restartRecoverySchedulesMixedProducersWithoutReplayingAnyFinancialWrite() = runBlocking {
        budgets.set("خوراک", 500_000); val old = requireNotNull(pending()); asset(); goal(); val latest = requireNotNull(pending())
        val budgetsBefore = budgets.getAll(); val wealthBefore = wealth.getAll(); val goalsBefore = db.financialGoalDao().getAll(); reopen()
        var requests = 0; val recovery = SyncDispatchRecovery({ pending() != null }, { assertFalse(db.inTransaction()); requests++ }, { fail("Unexpected recovery failure") })
        assertEquals(SyncDispatchRecovery.Result.REQUESTED, recovery.recover()); assertEquals(SyncDispatchRecovery.Result.ALREADY_CHECKED, recovery.recover())
        assertFalse(db.withTransaction { journal().complete(old) }); assertEquals(latest, pending()); assertEquals(1, requests)
        assertEquals(budgetsBefore, budgets.getAll()); assertEquals(wealthBefore, wealth.getAll()); assertEquals(goalsBefore, db.financialGoalDao().getAll())
    }
    companion object { private const val NAME = "financial-producer-intent-native.db" }
}
