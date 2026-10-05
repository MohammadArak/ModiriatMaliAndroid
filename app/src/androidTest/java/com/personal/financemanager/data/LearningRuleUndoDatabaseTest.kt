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
class LearningRuleUndoDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = LearningRuleRepository(db) {}
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 28).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun rows() = db.learningRuleDao().getAll().sortedBy { it.id }
    private suspend fun row(id: String) = requireNotNull(db.learningRuleDao().findById(id))
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun seed(text: String = "synthetic") = requireNotNull(repo.saveUserRule(text, null, null, "sample", text))
    private suspend fun save(expected: LearningRuleEntity? = null, text: String = "synthetic") =
        requireNotNull(repo.saveUserRuleWithUndo(expected, text, 10, 100, "changed", "changed"))
    private suspend fun deleted(expected: LearningRuleEntity) = requireNotNull(repo.deleteWithUndo(expected))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue(threw)
    }
    private suspend fun rejectMarker() = db.withTransaction {
        val j = SyncDispatchJournal(db.openHelper.writableDatabase); if (j.pendingGeneration() == null) j.complete(j.mark())
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_rule_undo BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic failure'); END")
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun creationUndoTombstonesExactRuleAndPublishesIntent() = runBlocking {
        val receipt = save(); val saved = receipt.after.single(); val generation = pending()
        assertTrue(repo.undo(receipt)); val undone = row(saved.id)
        assertNotNull(undone.deletedAt); assertEquals(saved.id, undone.id); assertEquals(saved.createdAt, undone.createdAt)
        assertTrue(undone.updatedAt > saved.updatedAt); assertNotEquals(generation, pending())
    }
    @Test(timeout = 10000) fun sameConditionEditUndoRestoresAllOwnedFieldsAndIdentity() = runBlocking {
        val before = requireNotNull(repo.saveUserRule("synthetic", 10, 100, "old", "old"))
        val receipt = save(before); assertTrue(repo.undo(receipt)); val undone = row(before.id)
        assertEquals(before.copy(updatedAt = undone.updatedAt), undone); assertTrue(undone.updatedAt > receipt.after.single().updatedAt)
    }
    @Test(timeout = 10000) fun conditionReplacementUndoRestoresOldAndTombstonesNew() = runBlocking {
        val before = seed(); val receipt = save(before, "new"); assertEquals(2, receipt.after.size)
        assertTrue(repo.undo(receipt)); val old = row(before.id); val added = rows().single { it.id != before.id }
        assertEquals(before.copy(updatedAt = old.updatedAt), old); assertNotNull(added.deletedAt)
        assertEquals(listOf(before.id), repo.userRules().map { it.id })
    }
    @Test(timeout = 10000) fun replacementCollisionUndoRestoresBothExistingRules() = runBlocking {
        val old = seed("old"); val target = requireNotNull(repo.saveUserRule("target", 10, 100, "target", "target"))
        val receipt = save(old, "target"); assertEquals(target.id, receipt.after.single { it.deletedAt == null }.id)
        assertTrue(repo.undo(receipt)); val a = row(old.id); val b = row(target.id)
        assertEquals(old.copy(updatedAt = a.updatedAt), a); assertEquals(target.copy(updatedAt = b.updatedAt), b)
    }
    @Test(timeout = 10000) fun creationOverExistingConditionUndoRestoresActualCurrentRule() = runBlocking {
        val old = requireNotNull(repo.saveUserRule("synthetic", 10, 100, "old", "old"))
        val receipt = save(); assertEquals(listOf(old), receipt.before); assertTrue(repo.undo(receipt))
        val undone = row(old.id); assertEquals(old.copy(updatedAt = undone.updatedAt), undone)
    }
    @Test(timeout = 10000) fun replacementOverDeletedTargetUndoKeepsPriorTargetDeleted() = runBlocking {
        val old = seed("old"); val target = requireNotNull(repo.saveUserRule("target", 10, 100, "target", "target"))
        repo.delete(target.id); val tombstone = row(target.id); val receipt = save(old, "target")
        assertTrue(repo.undo(receipt)); val restoredTarget = row(target.id)
        assertEquals(tombstone.copy(updatedAt = restoredTarget.updatedAt), restoredTarget); assertNull(row(old.id).deletedAt)
    }
    @Test(timeout = 10000) fun deletionUndoRestoresLearnedCountersAndReasonWithoutChangingIdentity() = runBlocking {
        val rule = LearningRuleEntity("learned", "MERCHANT", "synthetic", "synthetic", "sample", "reason", 5, 3, .9, 10, 20, null)
        db.learningRuleDao().upsert(rule); val receipt = deleted(rule); assertTrue(repo.undo(receipt)); val undone = row(rule.id)
        assertEquals(rule.copy(updatedAt = undone.updatedAt), undone)
    }
    @Test(timeout = 10000) fun receiptCanBeConsumedOnlyOnceEvenWithConcurrentCallers() = runBlocking {
        val receipt = save(); val results = coroutineScope { (0 until 8).map { async(Dispatchers.IO) { repo.undo(receipt) } }.awaitAll() }
        assertEquals(1, results.count { it }); assertTrue(receipt.consumed)
    }
    @Test(timeout = 10000) fun resettingConsumedFlagCannotReplayChangedRevision() = runBlocking {
        val receipt = save(); assertTrue(repo.undo(receipt)); val before = rows(); val generation = pending()
        receipt.consumed = false; assertFalse(repo.undo(receipt)); assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun newerLocalRuleEditRejectsStaleUndoWithoutEffects() = runBlocking {
        val receipt = save(); val after = receipt.after.single(); repo.saveUserRule("synthetic", 10, 100, "later", "later")
        val before = rows(); val generation = pending(); assertFalse(repo.undo(receipt))
        assertEquals(before, rows()); assertEquals(generation, pending()); assertFalse(receipt.consumed); assertEquals("later", row(after.id).category)
    }
    @Test(timeout = 10000) fun newLearningAfterDeletionCannotBeOverwrittenByUndo() = runBlocking {
        val rule = LearningRuleEntity("learned", "MERCHANT", "synthetic", "synthetic", "old", null, 2, 0, .9, 1, 2, null)
        db.learningRuleDao().upsert(rule); val receipt = deleted(rule)
        val current = receipt.after.single().copy(deletedAt = null, category = "new", confirmations = 1, updatedAt = 99)
        db.learningRuleDao().upsert(current); val generation = pending(); assertFalse(repo.undo(receipt))
        assertEquals(current, row(rule.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun equalRevisionServerFieldChangeRejectsUndo() = runBlocking {
        val receipt = save(); val remote = receipt.after.single().copy(displayValue = "server")
        repo.upsertFromServer(remote); val generation = pending(); assertFalse(repo.undo(receipt))
        assertEquals(remote, row(remote.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun changedOldReplacementRowRejectsAllUndoWrites() = runBlocking {
        val old = seed(); val receipt = save(old, "new"); val remote = row(old.id).copy(confidence = .4)
        repo.upsertFromServer(remote); val before = rows(); val generation = pending(); assertFalse(repo.undo(receipt))
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun changedTargetReplacementRowRejectsAllUndoWrites() = runBlocking {
        val receipt = save(seed(), "new"); val target = receipt.after.single { it.deletedAt == null }
        repo.upsertFromServer(target.copy(reason = "server")); val before = rows(); val generation = pending()
        assertFalse(repo.undo(receipt)); assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exactServerEchoStillAllowsGuardedUndo() = runBlocking {
        val receipt = save(seed(), "new"); receipt.after.forEach { repo.upsertFromServer(it) }
        assertTrue(repo.undo(receipt)); assertEquals(1, repo.userRules().size)
    }
    @Test(timeout = 10000) fun hardMissingRuleCannotBeResurrected() = runBlocking {
        val receipt = save(); val saved = receipt.after.single()
        db.learningRuleDao().deleteForSyncMerge(saved.id); val generation = pending()
        assertFalse(repo.undo(receipt)); assertTrue(rows().isEmpty()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun serverIdMergeAtSameNaturalKeyRejectsUndo() = runBlocking {
        val receipt = save(); val after = receipt.after.single(); val remote = after.copy(id = "server-merged")
        db.learningRuleDao().upsert(remote); val generation = pending(); assertFalse(repo.undo(receipt))
        assertEquals(listOf(remote), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun unrelatedRuleChangesDoNotBlockOwnedUndo() = runBlocking {
        val receipt = save(); val other = seed("unrelated"); assertTrue(repo.undo(receipt)); assertEquals(other, row(other.id))
    }
    @Test(timeout = 10000) fun staleEditorAndDeleteInputsAreRejectedBeforeWriting() = runBlocking {
        val old = seed(); val newer = requireNotNull(repo.saveUserRule("synthetic", null, null, "newer", "newer"))
        val generation = pending(); assertNull(repo.saveUserRuleWithUndo(old, "new", null, null, "x", "x"))
        assertNull(repo.deleteWithUndo(old)); assertEquals(listOf(newer), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun missingDeletedAndNonUserEditorInputsCannotCreateReplacement() = runBlocking {
        val old = seed(); repo.delete(old.id); val tombstone = row(old.id); val generation = pending()
        assertNull(repo.saveUserRuleWithUndo(tombstone, "new", null, null, "x", "x"))
        assertNull(repo.saveUserRuleWithUndo(old.copy(id = "missing"), "new", null, null, "x", "x"))
        assertNull(repo.saveUserRuleWithUndo(old.copy(matchType = "MERCHANT"), "new", null, null, "x", "x"))
        assertEquals(listOf(tombstone), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun missingRepeatedAndInstallmentDeletionCannotIssueReceipt() = runBlocking {
        val old = seed(); repo.delete(old.id); val tombstone = row(old.id); val generation = pending()
        assertNull(repo.deleteWithUndo(tombstone)); assertNull(repo.deleteWithUndo(old.copy(id = "missing")))
        assertNull(repo.deleteWithUndo(old.copy(matchType = InstallmentPlanRule.MATCH_TYPE)))
        assertEquals(listOf(tombstone), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exhaustedExpectedAndTargetRevisionsRejectBeforeAnyMutation() = runBlocking {
        val old = seed(); val max = old.copy(updatedAt = Long.MAX_VALUE); db.learningRuleDao().upsert(max); val generation = pending()
        assertNull(repo.deleteWithUndo(max)); assertNull(repo.saveUserRuleWithUndo(max, "new", null, null, "x", "x"))
        assertNull(repo.saveUserRuleWithUndo(null, "synthetic", null, null, "x", "x"))
        assertEquals(listOf(max), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exhaustedUndoRevisionRejectsWithoutConsumingReceipt() = runBlocking {
        val receipt = save(); val max = receipt.after.single().copy(updatedAt = Long.MAX_VALUE)
        db.learningRuleDao().upsert(max); val generation = pending()
        val maxReceipt = LearningRuleUndoReceipt(db, receipt.before, listOf(max))
        assertFalse(repo.undo(maxReceipt)); assertFalse(maxReceipt.consumed); assertEquals(listOf(max), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun futureRevisionAndClockRollbackRemainMonotonicThroughUndo() = runBlocking {
        val old = seed(); val future = old.copy(updatedAt = System.currentTimeMillis() + 100_000)
        db.learningRuleDao().upsert(future); val receipt = save(future, "new"); assertTrue(repo.undo(receipt))
        assertTrue(row(old.id).updatedAt > future.updatedAt); assertTrue(rows().all { r -> r.updatedAt > receipt.after.single { it.id == r.id }.updatedAt })
    }
    @Test(timeout = 10000) fun failedUndoMarkerRollsBackBothRowsAndRemainsRetryable() = runBlocking {
        val receipt = save(seed(), "new"); val before = rows(); val generation = pending(); rejectMarker()
        failed { repo.undo(receipt) }; assertFalse(receipt.consumed); assertEquals(before, rows()); assertEquals(generation, pending())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_rule_undo"); assertTrue(repo.undo(receipt))
    }
    @Test(timeout = 10000) fun failedSaveMarkerIssuesNoReceiptOrReplacement() = runBlocking {
        val old = seed(); val generation = pending(); rejectMarker(); var issued: LearningRuleUndoReceipt? = null
        failed { issued = repo.saveUserRuleWithUndo(old, "new", null, null, "x", "x") }
        assertNull(issued); assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedDeleteMarkerIssuesNoReceiptAndKeepsRuleActive() = runBlocking {
        val old = seed(); val generation = pending(); rejectMarker(); var issued: LearningRuleUndoReceipt? = null
        failed { issued = repo.deleteWithUndo(old) }; assertNull(issued); assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun rawCallerTransactionRejectsAllReceiptOperationsBeforeEffects() = runBlocking {
        val old = seed(); val receipt = save(); val before = rows(); val generation = pending()
        db.withTransaction {
            failed { repo.saveUserRuleWithUndo(old, "new", null, null, "x", "x") }
            failed { repo.deleteWithUndo(old) }; failed { repo.undo(receipt) }
        }
        assertEquals(before, rows()); assertEquals(generation, pending()); assertFalse(receipt.consumed)
    }
    @Test(timeout = 10000) fun ownedCallerTransactionRejectsAllReceiptOperationsBeforeEffects() = runBlocking {
        val old = seed(); val receipt = save(); val before = rows(); val generation = pending()
        db.withFinancialTransaction {
            failed { repo.saveUserRuleWithUndo(old, "new", null, null, "x", "x") }
            failed { repo.deleteWithUndo(old) }; failed { repo.undo(receipt) }
        }
        assertEquals(before, rows()); assertEquals(generation, pending()); assertFalse(receipt.consumed)
    }
    @Test(timeout = 10000) fun changedDispatcherCallerTransactionCannotIssueReceipt() = runBlocking {
        val old = seed(); val generation = pending()
        db.withTransaction { withContext(Dispatchers.Default) { failed { repo.deleteWithUndo(old) } } }
        assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun databaseReopenInvalidatesReceiptButRetainsCommittedRulesAndIntent() = runBlocking {
        val receipt = save(); val before = rows(); val generation = pending(); db.close(); db = open()
        assertFalse(repo.undo(receipt)); assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun invalidDraftAndReceiptListsHaveNoEffectsAndListsAreImmutable() = runBlocking {
        assertNull(repo.saveUserRuleWithUndo(null, " ", null, null, "x", "x"))
        assertNull(repo.saveUserRuleWithUndo(null, "synthetic", 100, 10, "x", "x"))
        assertNull(repo.saveUserRuleWithUndo(null, "synthetic", -1, null, "x", "x"))
        assertTrue(rows().isEmpty()); assertNull(pending())
        val receipt = save(); val input = receipt.after.toMutableList(); val copy = LearningRuleUndoReceipt(db, receipt.before, input); input.clear()
        assertEquals(receipt.after, copy.after)
        try { (copy.after as MutableList<*>).clear(); fail("Mutable receipt") } catch (_: UnsupportedOperationException) { }
        val invalid = LearningRuleUndoReceipt(db, listOf(receipt.after.single().copy(id = "other")), receipt.after)
        val before = rows(); val generation = pending(); assertFalse(repo.undo(invalid)); assertEquals(before, rows()); assertEquals(generation, pending())
    }
    companion object { private const val NAME = "learning-rule-undo-native.db" }
}

