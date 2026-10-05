package com.personal.financemanager.data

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

@RunWith(AndroidJUnit4::class)
class GoalUndoDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = FinancialGoalRepository(db)
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 26).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun goal(id: String) = requireNotNull(db.financialGoalDao().findById(id))
    private suspend fun children(id: String) = db.goalMovementDao().getForGoal(id)
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun seed() = requireNotNull(repo.saveGoal(null, "synthetic", "sample", 100, null, "MEDIUM"))
    private suspend fun edit(expected: FinancialGoalEntity?) = requireNotNull(repo.saveGoalWithUndo(expected, "changed", "other", 200, 123, "HIGH"))
    private suspend fun move(id: String, amount: Long) = requireNotNull(repo.addMovement(id, amount, "synthetic"))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue(threw)
    }
    private suspend fun rejectMarker() = db.withTransaction {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_goal_receipt BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic failure'); END")
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun creationUndoTombstonesParentAndPublishesFreshIntent() = runBlocking {
        val receipt = edit(null); val generation = pending(); val restored = requireNotNull(repo.undo(receipt))
        assertEquals(receipt.after.id, restored.id); assertEquals(receipt.after.createdAt, restored.createdAt)
        assertNotNull(restored.deletedAt); assertTrue(restored.updatedAt > receipt.after.updatedAt)
        assertTrue(children(restored.id).isEmpty()); assertNotEquals(generation, pending())
    }
    @Test(timeout = 10000) fun editUndoRestoresOwnedFieldsWithoutChangingChildrenOrIdentity() = runBlocking {
        val initial = seed(); move(initial.id, 120); val before = goal(initial.id); val rows = children(initial.id)
        val receipt = edit(before); assertEquals("ACTIVE", receipt.after.status)
        val restored = requireNotNull(repo.undo(receipt))
        assertEquals(before.copy(updatedAt = restored.updatedAt), restored); assertEquals(rows, children(initial.id))
        assertEquals("COMPLETED", restored.status); assertEquals(before.createdAt, restored.createdAt)
    }
    @Test(timeout = 10000) fun pauseUndoRestoresDerivedStateAndRejectsUnsupportedStatus() = runBlocking {
        val before = seed(); val receipt = requireNotNull(repo.setStatusWithUndo(before, "PAUSED"))
        assertEquals("PAUSED", receipt.after.status); assertEquals("ACTIVE", repo.undo(receipt)?.status)
        val current = goal(before.id); val generation = pending(); assertNull(repo.setStatusWithUndo(current, "OTHER")); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun deleteUndoRestoresOnlyPreviouslyActiveChildren() = runBlocking {
        val initial = seed(); val a = move(initial.id, 70); val b = move(initial.id, 20)
        assertNotNull(repo.deleteMovement(b.id)); val oldDeleted = requireNotNull(db.goalMovementDao().findById(b.id)); val before = goal(initial.id)
        val receipt = requireNotNull(repo.deleteGoalWithUndo(before)); assertNotNull(receipt.after.deletedAt)
        assertNotNull(db.goalMovementDao().findById(a.id)?.deletedAt); assertEquals(oldDeleted, db.goalMovementDao().findById(b.id))
        val restored = requireNotNull(repo.undo(receipt)); assertEquals("ACTIVE", restored.status)
        assertNull(db.goalMovementDao().findById(a.id)?.deletedAt); assertEquals(oldDeleted, db.goalMovementDao().findById(b.id))
        assertEquals(70L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun depositUndoTombstonesExactNewMovementAndRevertsCompletion() = runBlocking {
        val initial = seed(); val receipt = requireNotNull(repo.addMovementWithUndo(initial, 100, "deposit"))
        val child = children(initial.id).single(); assertEquals("COMPLETED", receipt.after.status)
        assertEquals("ACTIVE", repo.undo(receipt)?.status)
        val deleted = requireNotNull(db.goalMovementDao().findById(child.id)); assertNotNull(deleted.deletedAt)
        assertEquals(child.id, deleted.id); assertEquals(child.createdAt, deleted.createdAt); assertEquals(0L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun withdrawalUndoRestoresBalanceAndCompletion() = runBlocking {
        val initial = seed(); move(initial.id, 100); val before = goal(initial.id)
        val receipt = requireNotNull(repo.addMovementWithUndo(before, -40, "withdraw"))
        assertEquals("ACTIVE", receipt.after.status); assertEquals("COMPLETED", repo.undo(receipt)?.status)
        assertEquals(100L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun deletedDepositUndoRestoresBalanceAndStatus() = runBlocking {
        val initial = seed(); val movement = move(initial.id, 100)
        val receipt = requireNotNull(repo.deleteMovementWithUndo(movement)); assertEquals("ACTIVE", receipt.after.status)
        assertEquals("COMPLETED", repo.undo(receipt)?.status)
        assertNull(db.goalMovementDao().findById(movement.id)?.deletedAt); assertEquals(100L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun deletedWithdrawalUndoRestoresPausedParentAndOriginalBalance() = runBlocking {
        val initial = seed(); move(initial.id, 80); val withdrawal = move(initial.id, -30)
        requireNotNull(repo.setStatus(initial.id, "PAUSED")); val before = goal(initial.id)
        val receipt = requireNotNull(repo.deleteMovementWithUndo(withdrawal)); assertEquals(80L, db.goalMovementDao().activeBalance(initial.id))
        val restored = requireNotNull(repo.undo(receipt)); assertEquals("PAUSED", restored.status); assertEquals(before.createdAt, restored.createdAt)
        assertEquals(50L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun depositDeletionCannotCreateNegativeBalance() = runBlocking {
        val initial = seed(); val deposit = move(initial.id, 100); move(initial.id, -80)
        val before = goal(initial.id); val rows = children(initial.id); val generation = pending()
        assertNull(repo.deleteMovement(deposit.id)); assertNull(repo.deleteMovementWithUndo(deposit))
        assertEquals(before, goal(initial.id)); assertEquals(rows, children(initial.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun concurrentUndoConsumesOneReceipt() = runBlocking {
        val receipt = edit(seed())
        val accepted = coroutineScope { (1..8).map { async(Dispatchers.Default) { repo.undo(receipt) } }.awaitAll().count { it != null } }
        assertEquals(1, accepted)
    }
    @Test(timeout = 10000) fun consumedReceiptCannotBeReusedEvenAfterRawReset() = runBlocking {
        val receipt = edit(seed()); assertNotNull(repo.undo(receipt))
        db.financialGoalDao().upsert(receipt.after); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, goal(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun laterParentEditRejectsUndoWithoutIntentWrite() = runBlocking {
        val receipt = edit(seed()); requireNotNull(repo.saveGoal(receipt.after.id, "later", "sample", 300, null, "LOW"))
        val before = goal(receipt.after.id); val generation = pending(); assertNull(repo.undo(receipt))
        assertEquals(before, goal(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun laterChildAdditionRejectsOldCreationUndo() = runBlocking {
        val receipt = edit(null); move(receipt.after.id, 10)
        val before = goal(receipt.after.id); val rows = children(before.id); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(before, goal(before.id)); assertEquals(rows, children(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun equalRevisionServerChildChangeRejectsWholeAggregateUndo() = runBlocking {
        val initial = seed(); val child = move(initial.id, 50); val receipt = edit(goal(initial.id))
        val remote = child.copy(note = "server"); db.goalMovementDao().upsert(remote); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, goal(initial.id)); assertEquals(remote, db.goalMovementDao().findById(child.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun equalRevisionServerParentChangeRejectsUndo() = runBlocking {
        val receipt = edit(seed()); val remote = receipt.after.copy(title = "server")
        db.financialGoalDao().upsert(remote); val generation = pending(); assertNull(repo.undo(receipt))
        assertEquals(remote, goal(remote.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun hardRemovedChildCannotBeRecreatedByOldReceipt() = runBlocking {
        val initial = seed(); val child = move(initial.id, 30); val receipt = requireNotNull(repo.deleteGoalWithUndo(goal(initial.id)))
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM goal_movements WHERE id = ?", arrayOf(child.id)) }
        val generation = pending(); assertNull(repo.undo(receipt)); assertNull(db.goalMovementDao().findById(child.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun additionalDeletedServerChildInvalidatesMembership() = runBlocking {
        val receipt = edit(seed()); val child = GoalMovementEntity("server", receipt.after.id, 1, null, 1, 1, 1, 1)
        db.goalMovementDao().upsert(child); val generation = pending(); assertNull(repo.undo(receipt))
        assertEquals(listOf(child), children(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun hardMissingParentCannotBeRecreated() = runBlocking {
        val receipt = edit(seed())
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DELETE FROM financial_goals WHERE id = ?", arrayOf(receipt.after.id)) }
        val generation = pending(); assertNull(repo.undo(receipt)); assertNull(db.financialGoalDao().findById(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exactServerEchoStillAllowsUndo() = runBlocking {
        val initial = seed(); move(initial.id, 50); val receipt = edit(goal(initial.id))
        db.financialGoalDao().upsert(receipt.after); receipt.afterMovements.forEach { db.goalMovementDao().upsert(it) }
        assertNotNull(repo.undo(receipt)); assertEquals(50L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun staleEditorStatusDeleteAndMovementInputsAreRejected() = runBlocking {
        val old = seed(); val movement = move(old.id, 40); val newer = goal(old.id)
        val generation = pending(); assertNull(repo.saveGoalWithUndo(old, "x", "x", 100, null, "LOW"))
        assertNull(repo.setStatusWithUndo(old, "PAUSED")); assertNull(repo.deleteGoalWithUndo(old)); assertNull(repo.addMovementWithUndo(old, 1, null))
        db.goalMovementDao().upsert(movement.copy(note = "server")); assertNull(repo.deleteMovementWithUndo(movement))
        assertEquals(newer, goal(old.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun missingAndDeletedExpectedGoalsDoNotResurrectOrCreate() = runBlocking {
        val old = seed(); requireNotNull(repo.deleteGoal(old.id)); val generation = pending()
        assertNull(repo.saveGoalWithUndo(old, "x", "x", 100, null, "LOW")); assertNull(repo.saveGoal(old.id, "x", "x", 100, null, "LOW"))
        assertNull(repo.addMovementWithUndo(old, 1, null)); assertNull(repo.deleteGoalWithUndo(old))
        val missing = old.copy(id = "missing"); assertNull(repo.saveGoalWithUndo(missing, "x", "x", 100, null, "LOW"))
        assertEquals(1, db.financialGoalDao().getAll().size); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun maxParentRevisionRejectsEveryMutationWithoutOverflow() = runBlocking {
        val initial = seed(); val child = move(initial.id, 20); val max = goal(initial.id).copy(updatedAt = Long.MAX_VALUE); db.financialGoalDao().upsert(max)
        val generation = pending(); assertNull(repo.saveGoalWithUndo(max, "x", "x", 100, null, "LOW")); assertNull(repo.setStatusWithUndo(max, "PAUSED"))
        assertNull(repo.deleteGoalWithUndo(max)); assertNull(repo.addMovementWithUndo(max, 1, null)); assertNull(repo.deleteMovementWithUndo(child))
        assertEquals(max, goal(max.id)); assertEquals(listOf(child), children(max.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun maxActiveChildRejectsAggregateDeletionBeforeAnyWrite() = runBlocking {
        val initial = seed(); val a = move(initial.id, 20); val b = move(initial.id, 10)
        db.goalMovementDao().upsert(b.copy(updatedAt = Long.MAX_VALUE)); val before = goal(initial.id); val rows = children(initial.id); val generation = pending()
        assertNull(repo.deleteGoalWithUndo(before)); assertEquals(before, goal(initial.id)); assertEquals(rows, children(initial.id)); assertEquals(generation, pending())
        assertNull(repo.deleteMovementWithUndo(b.copy(updatedAt = Long.MAX_VALUE)))
    }
    @Test(timeout = 10000) fun unchangedMaxDeletedChildIsPreservedDuringUndo() = runBlocking {
        val initial = seed(); val child = GoalMovementEntity("old", initial.id, 1, null, 1, 1, Long.MAX_VALUE, 1)
        db.goalMovementDao().upsert(child); val receipt = edit(initial); assertNotNull(repo.undo(receipt))
        assertEquals(child, db.goalMovementDao().findById(child.id))
    }
    @Test(timeout = 10000) fun futureClockRevisionAdvancesParentAndChangedChild() = runBlocking {
        val initial = seed(); val future = System.currentTimeMillis() + 1000000
        val parent = initial.copy(updatedAt = future); db.financialGoalDao().upsert(parent)
        val receipt = requireNotNull(repo.addMovementWithUndo(parent, 20, null)); assertEquals(future + 1, receipt.after.updatedAt)
        val child = children(initial.id).single(); val undone = requireNotNull(repo.undo(receipt)); assertEquals(future + 2, undone.updatedAt)
        assertEquals(child.updatedAt + 1, db.goalMovementDao().findById(child.id)?.updatedAt)
    }
    @Test(timeout = 10000) fun overflowingDepositAndWithdrawalAreRejected() = runBlocking {
        val initial = seed(); move(initial.id, Long.MAX_VALUE); val before = goal(initial.id); val generation = pending()
        assertNull(repo.addMovementWithUndo(before, 1, null)); assertNull(repo.addMovementWithUndo(before, Long.MIN_VALUE, null))
        assertEquals(before, goal(initial.id)); assertEquals(1, children(initial.id).size); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun signedAggregateAvoidsIntermediateSumOverflow() = runBlocking {
        val initial = seed()
        for ((id, amount) in listOf("a" to Long.MAX_VALUE, "b" to 1L, "c" to -1L)) {
            db.goalMovementDao().upsert(GoalMovementEntity(id, initial.id, amount, null, 1, 1, 1, null))
        }
        assertNotNull(repo.setStatusWithUndo(initial, "PAUSED"))
        assertEquals("COMPLETED", goal(initial.id).status)
    }
    @Test(timeout = 10000) fun invalidRemoteAggregateRejectsMutationWithoutIntent() = runBlocking {
        val initial = seed(); db.goalMovementDao().upsert(GoalMovementEntity("bad", initial.id, -1, null, 1, 1, 1, null)); val generation = pending()
        assertNull(repo.saveGoalWithUndo(initial, "x", "x", 1, null, "LOW")); assertNull(repo.setStatusWithUndo(initial, "PAUSED")); assertNull(repo.addMovementWithUndo(initial, 2, null))
        assertEquals(initial, goal(initial.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedUndoMarkerRollsBackParentAndChildrenAndAllowsRetry() = runBlocking {
        val initial = seed(); move(initial.id, 80); val receipt = requireNotNull(repo.deleteGoalWithUndo(goal(initial.id)))
        val rows = children(initial.id); val generation = pending(); rejectMarker(); failed { repo.undo(receipt) }
        assertEquals(receipt.after, goal(initial.id)); assertEquals(rows, children(initial.id)); assertEquals(generation, pending())
        db.withTransaction { db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_goal_receipt") }
        assertNotNull(repo.undo(receipt)); assertNull(repo.undo(receipt)); assertEquals(80L, db.goalMovementDao().activeBalance(initial.id))
    }
    @Test(timeout = 10000) fun failedMutationMarkerIssuesNoReceiptAndRollsBackChildren() = runBlocking {
        val initial = seed(); val generation = pending(); rejectMarker()
        failed { repo.addMovementWithUndo(initial, 100, null) }; assertEquals(initial, goal(initial.id)); assertTrue(children(initial.id).isEmpty())
        failed { repo.deleteGoalWithUndo(initial) }; assertEquals(initial, goal(initial.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun receiptApisRejectRawAndOwnedOuterTransactions() = runBlocking {
        val initial = seed(); val receipt = edit(initial); val child = move(initial.id, 10); val current = goal(initial.id); val generation = pending()
        suspend fun rejectAll() {
            failed { repo.saveGoalWithUndo(current, "x", "x", 1, null, "LOW") }; failed { repo.setStatusWithUndo(current, "PAUSED") }
            failed { repo.deleteGoalWithUndo(current) }; failed { repo.addMovementWithUndo(current, 1, null) }
            failed { repo.deleteMovementWithUndo(child) }; failed { repo.undo(receipt) }
        }
        db.withTransaction { rejectAll() }; db.withFinancialTransaction { rejectAll() }
        assertEquals(current, goal(initial.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun dispatcherChangedOuterCannotConsumeReceipt() = runBlocking {
        val receipt = edit(seed()); val generation = pending()
        db.withTransaction { withContext(Dispatchers.Default) { failed { repo.undo(receipt) } } }
        assertEquals(receipt.after, goal(receipt.after.id)); assertEquals(generation, pending()); assertNotNull(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun databaseReopenInvalidatesOldRamReceipt() = runBlocking {
        val receipt = edit(seed()); db.close(); db = open(); val generation = pending()
        assertNull(repo.undo(receipt)); assertEquals(receipt.after, goal(receipt.after.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun plainOuterRollbackDiscardsParentChildrenAndIntent() = runBlocking {
        val initial = seed(); val generation = pending()
        failed { db.withTransaction { move(initial.id, 100); repo.deleteGoal(initial.id); error("synthetic rollback") } }
        assertEquals(initial, goal(initial.id)); assertTrue(children(initial.id).isEmpty()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun invalidCreationProducesNoReceiptOrRows() = runBlocking {
        assertNull(repo.saveGoalWithUndo(null, " ", "sample", 1, null, "LOW"))
        assertNull(repo.saveGoalWithUndo(null, "x", "sample", 0, null, "LOW"))
        assertTrue(db.financialGoalDao().getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun receiptCopiesChildListsAndExposesNoMutableCollection() = runBlocking {
        val initial = seed(); val rows = mutableListOf<GoalMovementEntity>(); val receipt = GoalUndoReceipt(db, initial, initial, rows, rows)
        rows.add(GoalMovementEntity("later", initial.id, 1, null, 1, 1, 1, null)); assertTrue(receipt.afterMovements.isEmpty())
        failed { (receipt.afterMovements as MutableList<GoalMovementEntity>).add(rows.single()) }
    }
    companion object { private const val NAME = "synthetic-goal-undo.db" }
}
