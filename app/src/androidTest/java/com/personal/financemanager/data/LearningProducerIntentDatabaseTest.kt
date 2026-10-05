package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.financemanager.sync.SyncStateStore
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Real file-backed Room rollback, reopen and concurrency; every financial fixture is synthetic. */
@RunWith(AndroidJUnit4::class)
class LearningProducerIntentDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private var requests = 0
    private val repo get() = LearningRuleRepository(db) { requests++ }
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 27).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private suspend fun rows() = db.learningRuleDao().getAll().sortedBy { it.id }
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun clear() = db.withTransaction { val j = SyncDispatchJournal(db.openHelper.writableDatabase); j.complete(j.pendingGeneration()) }
    private fun reopen() { db.close(); db = open() }
    private suspend fun user(text: String = "synthetic", replacing: String? = null) =
        requireNotNull(repo.saveUserRule(text, null, null, "sample", text, replacing))
    private fun payment(id: String, day: Int = 0) = TransactionEntity(
        id, "key-" + id, "EXPENSE", 500_000, "TOMAN", null, null, "ملت", "1234", "BANK", "",
        1_790_000_000_000L + day * 86_400_000L, 0, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0,
        "PENDING", "اقساط مصنوعی", null, null, null, null, null, null, null, null, 1, 1, null)
    private suspend fun payments() {
        listOf(payment("a"), payment("b", 1), payment("c", 30)).forEach { db.transactionDao().insert(it) }
    }
    private suspend fun plan() = repo.reconcileInstallments().single()
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue("Expected failure", threw)
    }
    private suspend fun rejectMarker() = db.withTransaction {
        val j = SyncDispatchJournal(db.openHelper.writableDatabase)
        if (j.pendingGeneration() == null) j.complete(j.mark())
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_learning_intent BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic intent failure'); END")
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun userRuleAndIntentSurviveReopenWithoutUiScheduling() = runBlocking {
        val saved = user(); val generation = requireNotNull(pending()); reopen()
        assertEquals(listOf(saved), rows()); assertEquals(generation, pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun sameKeyEditPreservesIdentityAndAdvancesFutureRevision() = runBlocking {
        val old = user(); val future = old.copy(updatedAt = System.currentTimeMillis() + 100_000)
        db.learningRuleDao().upsert(future); val before = pending()
        val next = requireNotNull(repo.saveUserRule("synthetic", null, null, "changed", "new"))
        assertEquals(old.id, next.id); assertEquals(old.createdAt, next.createdAt)
        assertEquals(future.updatedAt + 1, next.updatedAt); assertNotEquals(before, pending())
    }
    @Test(timeout = 10000) fun replacementAndOldTombstoneCommitTogetherAcrossReopen() = runBlocking {
        val old = user(); val before = pending(); val next = user("replacement", old.id); reopen()
        val retired = requireNotNull(db.learningRuleDao().findById(old.id))
        assertNotNull(retired.deletedAt); assertTrue(retired.updatedAt > old.updatedAt)
        assertEquals(next, db.learningRuleDao().findById(next.id)); assertNotEquals(before, pending())
        assertEquals(listOf(next.id), repo.userRules().map { it.id })
    }
    @Test(timeout = 10000) fun replacementMatchingExistingConditionReusesItsIdentity() = runBlocking {
        val old = user("old"); val target = user("target"); val next = user("target", old.id)
        assertEquals(target.id, next.id); assertEquals(target.createdAt, next.createdAt)
        assertNotNull(db.learningRuleDao().findById(old.id)?.deletedAt); assertEquals(2, rows().size)
    }
    @Test(timeout = 10000) fun replacementWithSameIdentityNeverTombstonesSavedRule() = runBlocking {
        val old = user(); val next = user(replacing = old.id)
        assertEquals(old.id, next.id); assertNull(next.deletedAt); assertEquals(listOf(next), rows())
    }
    @Test(timeout = 10000) fun invalidEmptyMissingDeletedAndNonUserReplacementHaveNoEffects() = runBlocking {
        val old = user(); repo.delete(old.id)
        repo.setInstallmentTotal("legacy", 10, "sample"); val nonUser = rows().single { it.matchType == InstallmentPlanRule.MATCH_TYPE }
        val before = rows(); val generation = pending()
        assertNull(repo.saveUserRule(" ", null, null, "x", "x"))
        for (id in listOf("missing", old.id, nonUser.id)) assertNull(repo.saveUserRule("new", null, null, "x", "x", id))
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exhaustedReplacementRevisionRejectsBothWrites() = runBlocking {
        val old = user(); val max = old.copy(updatedAt = Long.MAX_VALUE); db.learningRuleDao().upsert(max); val generation = pending()
        failed { user("replacement", old.id) }; assertEquals(listOf(max), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exhaustedTargetRevisionRejectsBothWrites() = runBlocking {
        val old = user("old"); val target = user("target"); db.learningRuleDao().upsert(target.copy(updatedAt = Long.MAX_VALUE))
        val before = rows(); val generation = pending(); failed { user("target", old.id) }
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedNewRuleIntentWriteRollsBackRuleAcrossReopen() = runBlocking {
        rejectMarker(); failed { user() }; reopen(); assertTrue(rows().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun failedReplacementRetirementRollsBackNewRuleAndIntent() = runBlocking {
        val old = user(); val generation = pending()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_retirement BEFORE UPDATE ON learning_rules BEGIN SELECT RAISE(ABORT,'synthetic retirement failure'); END")
        failed { user("replacement", old.id) }; reopen()
        assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedReplacementIntentWriteKeepsOldRuleActive() = runBlocking {
        val old = user(); val generation = pending(); rejectMarker(); failed { user("replacement", old.id) }; reopen()
        assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun ruleDeletionAndRestoreEachAdvanceIntentAcrossReopen() = runBlocking {
        val old = user(); val first = pending(); val receipt = requireNotNull(repo.deleteWithUndo(old)); val second = pending()
        assertNotEquals(first, second); assertNotNull(db.learningRuleDao().findById(old.id)?.deletedAt)
        assertTrue(repo.undo(receipt)); val third = pending(); assertNotEquals(second, third); reopen()
        val restored = rows().single(); assertEquals(old.copy(updatedAt = restored.updatedAt), restored)
        assertTrue(restored.updatedAt > old.updatedAt); assertEquals(third, pending())
    }
    @Test(timeout = 10000) fun missingAndRepeatedRuleDeletionNeverCreateFreshIntent() = runBlocking {
        repo.delete("missing"); assertNull(pending()); val old = user(); repo.delete(old.id)
        val before = rows(); val generation = pending(); repo.delete(old.id); repo.delete("missing")
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedRuleDeleteIntentWriteKeepsActiveRecord() = runBlocking {
        val old = user(); val generation = pending(); rejectMarker(); failed { repo.delete(old.id) }; reopen()
        assertEquals(listOf(old), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedRestoreIntentWriteKeepsTombstone() = runBlocking {
        val old = user(); val receipt = requireNotNull(repo.deleteWithUndo(old)); val before = rows(); val generation = pending()
        rejectMarker(); failed { repo.undo(receipt) }; reopen(); assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun exhaustedRuleRevisionCannotDeleteRestoreOrEdit() = runBlocking {
        val old = user(); val max = old.copy(updatedAt = Long.MAX_VALUE); db.learningRuleDao().upsert(max); val generation = pending()
        failed { repo.delete(old.id) }; assertNull(repo.deleteWithUndo(max)); failed { user() }
        assertEquals(listOf(max), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun learningCountersAndIntentAreAtomicAndSurviveReopen() = runBlocking {
        val tx = payment("learn").copy(merchantName = "synthetic")
        val first = requireNotNull(repo.learnFrom(tx, "sample", "first", false)); val before = pending()
        val next = requireNotNull(repo.learnFrom(tx, "sample", "second", true)); reopen()
        assertEquals(first.id, next.id); assertEquals(first.createdAt, next.createdAt)
        assertEquals(2, next.confirmations); assertEquals(1, next.corrections); assertTrue(next.updatedAt > first.updatedAt)
        assertEquals(listOf(next), rows()); assertNotEquals(before, pending())
    }
    @Test(timeout = 10000) fun concurrentLearningKeepsOneIdentityAndEveryConfirmation() = runBlocking {
        val tx = payment("learn").copy(merchantName = "synthetic")
        coroutineScope { (0 until 8).map { async(Dispatchers.IO) { repo.learnFrom(tx, "sample", null, false) } }.awaitAll() }
        assertEquals(8, rows().single().confirmations); assertNotNull(pending())
    }
    @Test(timeout = 10000) fun failedLearningIntentWriteDoesNotIncrementCounters() = runBlocking {
        val tx = payment("learn"); val before = requireNotNull(repo.learnFrom(tx, "sample", null, false)); val generation = pending()
        rejectMarker(); failed { repo.learnFrom(tx, "changed", null, true) }; reopen()
        assertEquals(listOf(before), rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun missingLearningKeyDoesNotCreateRuleOrIntent() = runBlocking {
        assertNull(repo.learnFrom(payment("learn").copy(merchantName = null, counterpartyHint = null), "sample", null, false))
        assertTrue(rows().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun serverRuleMergeNeverCreatesOrReplacesLocalIntent() = runBlocking {
        val local = user(); clear()
        repo.upsertFromServer(local.copy(updatedAt = local.updatedAt + 10, category = "server")); assertNull(pending())
        user("another"); val generation = pending(); val current = requireNotNull(db.learningRuleDao().findById(local.id))
        repo.upsertFromServer(current.copy(updatedAt = current.updatedAt + 10)); repo.upsertFromServer(local)
        assertEquals(generation, pending()); assertEquals("server", db.learningRuleDao().findById(local.id)?.category)
    }
    @Test(timeout = 10000) fun directInstallmentTotalEditAndRetirementPersistTheirIntents() = runBlocking {
        repo.setInstallmentTotal("PLAN:synthetic", 12, "sample"); val old = rows().single(); val first = pending()
        repo.setInstallmentTotal("PLAN:synthetic", 14, "changed"); val second = pending(); assertNotEquals(first, second)
        assertEquals(old.id, rows().single().id); assertEquals(14, rows().single().confirmations)
        repo.setInstallmentTotal("PLAN:synthetic", null, "sample"); val third = pending(); reopen()
        assertNotEquals(second, third); assertNotNull(rows().single().deletedAt); assertEquals(third, pending())
    }
    @Test(timeout = 10000) fun missingAndAlreadyRetiredInstallmentTotalHaveNoWriteOrIntent() = runBlocking {
        repo.setInstallmentTotal("PLAN:missing", null, "sample"); assertNull(pending())
        repo.setInstallmentTotal("PLAN:synthetic", 12, "sample"); repo.setInstallmentTotal("PLAN:synthetic", 0, "sample")
        val before = rows(); val generation = pending(); repo.setInstallmentTotal("PLAN:synthetic", null, "sample")
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedInstallmentTotalIntentWriteRollsBackTotal() = runBlocking {
        repo.setInstallmentTotal("PLAN:synthetic", 12, "sample"); val before = rows(); val generation = pending()
        rejectMarker(); failed { repo.setInstallmentTotal("PLAN:synthetic", 14, "changed") }; reopen()
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun manualInstallmentTotalAndMembershipPersistAcrossReopen() = runBlocking {
        payments(); val initial = plan(); clear(); assertTrue(repo.saveInstallmentTotal(initial.id, 12, initial.title))
        val generation = requireNotNull(pending()); reopen()
        assertEquals(generation, pending()); assertEquals(12, repo.installmentTotals()[initial.id])
        assertEquals(3, InstallmentPlanRule.bindings(rows()).size)
    }
    @Test(timeout = 10000) fun splitAndMovePaymentsPublishNewIntentWithStableBindings() = runBlocking {
        payments(); val initial = plan(); clear()
        assertTrue(repo.moveInstallmentPayments(initial.id, setOf("b"), null, 4)); val first = requireNotNull(pending())
        val destination = repo.reconcileInstallments().single { it.id != initial.id }; clear()
        assertTrue(repo.moveInstallmentPayments(initial.id, setOf("c"), destination.id, null)); val second = requireNotNull(pending())
        assertNotEquals(first, second); reopen()
        val bindings = InstallmentPlanRule.bindings(rows())
        assertEquals(initial.id, bindings["key-a"]); assertEquals(destination.id, bindings["key-b"]); assertEquals(destination.id, bindings["key-c"])
        assertEquals(second, pending())
    }
    @Test(timeout = 10000) fun failedSplitIntentWriteRetainsEveryOriginalBinding() = runBlocking {
        payments(); val initial = plan(); val before = rows(); val generation = pending()
        rejectMarker(); failed { repo.moveInstallmentPayments(initial.id, setOf("b"), null, 4) }; reopen()
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun legacyAssignmentAndRetirementPublishSameCommittedIntent() = runBlocking {
        payments(); val initial = plan(); repo.setInstallmentTotal("old-ambiguous", 12, "sample"); clear()
        assertTrue(repo.assignLegacyInstallmentTotal(initial.id, "old-ambiguous", 10, initial.title))
        val generation = requireNotNull(pending()); reopen()
        assertEquals(10, repo.installmentTotals()[initial.id])
        assertNotNull(rows().single { it.matchValue == "old-ambiguous" }.deletedAt); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedLegacyAssignmentRetainsBothTotalAndLegacyRow() = runBlocking {
        payments(); val initial = plan(); repo.setInstallmentTotal("old-ambiguous", 12, "sample")
        val before = rows(); val generation = pending(); rejectMarker()
        failed { repo.assignLegacyInstallmentTotal(initial.id, "old-ambiguous", 10, initial.title) }; reopen()
        assertEquals(before, rows()); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun rejectedManualRequestStillJournalsActualReconciliationWrites() = runBlocking {
        payments(); assertFalse(repo.saveInstallmentTotal("PLAN:missing", 12, "sample"))
        val generation = requireNotNull(pending()); reopen()
        assertEquals(3, InstallmentPlanRule.bindings(rows()).size); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun invalidManualRequestAndIncompleteProfileHaveNoWritesOrIntent() = runBlocking {
        payments(); assertFalse(repo.saveInstallmentTotal("PLAN:missing", 361, "sample"))
        assertFalse(repo.assignLegacyInstallmentTotal("bad", "old", 12, "sample"))
        db.withTransaction { val store = SyncStateStore(db.openHelper.writableDatabase, "synthetic")
            store.initialize("synthetic"); store.setMeta("profile_pull_complete", "false") }
        assertFalse(repo.saveInstallmentTotal("PLAN:missing", 12, "sample"))
        assertFalse(repo.moveInstallmentPayments("PLAN:missing", setOf("b"), null, 4))
        assertTrue(rows().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun rawOuterRollbackDiscardsReplacementTotalAndIntent() = runBlocking {
        val old = user(); val generation = pending()
        failed { db.withTransaction { user("replacement", old.id); repo.setInstallmentTotal("PLAN:synthetic", 12, "sample"); error("synthetic rollback") } }
        reopen(); assertEquals(listOf(old), rows()); assertEquals(generation, pending()); assertEquals(0, requests)
    }
    @Test(timeout = 10000) fun ownedOuterRollbackDiscardsLearningAndFinancialRecordsTogether() = runBlocking {
        failed { db.withFinancialTransaction { repo.learnFrom(payment("learn"), "sample", null, false)
            BudgetRepository(db).set("sample", 100); error("synthetic rollback") } }
        reopen(); assertTrue(rows().isEmpty()); assertTrue(db.budgetDao().getAll().isEmpty()); assertNull(pending())
    }
    @Test(timeout = 10000) fun committedOwnedCompositionRetainsOneIntentAcrossReopen() = runBlocking {
        db.withFinancialTransaction { user(); repo.setInstallmentTotal("PLAN:synthetic", 12, "sample")
            BudgetRepository(db).set("sample", 100) }
        val generation = requireNotNull(pending()); reopen()
        assertEquals(2, rows().size); assertEquals(1, db.budgetDao().getAll().size); assertEquals(generation, pending())
    }
    companion object { private const val NAME = "learning-producer-native.db" }
}

