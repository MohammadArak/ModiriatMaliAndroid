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

/** Actual local rule writes, revision and intent rollback; synthetic fixtures only. */
@RunWith(AndroidJUnit4::class)
class LearningCounterBoundsDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private val repo get() = LearningRuleRepository(db) { fail("Learning does not schedule before its owner commits") }
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
        .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 31).toByte() }).toByteArray(Charsets.US_ASCII))).build()
    private fun reopen() { db.close(); db = open() }
    private fun transaction(merchant: String = "synthetic") = TransactionEntity(
        "target-" + merchant, "key-" + merchant, "EXPENSE", 100_000, "TOMAN", null, null, "ملت", "1234", "BANK", "",
        1_790_000_000_000, 0, "sample", null, "note", "CONFIRMED", "SMS", 1.0,
        "PENDING", merchant, null, "PURCHASE", null, null, null, null, null, null, 1, 1, null)
    private fun rule(confirmations: Int = 5, corrections: Int = 2) = LearningRuleEntity(
        "rule", "MERCHANT", "synthetic", "synthetic", "sample", "prior reason",
        confirmations, corrections, .9, 1, 1, null)
    private suspend fun pending() = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).pendingGeneration() }
    private suspend fun learn(category: String = "sample", differed: Boolean = false) =
        requireNotNull(repo.learnFrom(transaction(), category, "next reason", differed))
    private suspend fun failed(block: suspend () -> Unit) {
        var threw = false; try { block() } catch (_: Exception) { threw = true }; assertTrue("Expected rejection", threw)
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); db = open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    @Test(timeout = 10000) fun newRuleCountersKeepTheirExistingInitialValues() = runBlocking {
        val first = requireNotNull(repo.learnFrom(transaction("a"), "sample", null, false))
        val corrected = requireNotNull(repo.learnFrom(transaction("b"), "sample", null, true))
        assertEquals(1, first.confirmations); assertEquals(0, first.corrections)
        assertEquals(1, corrected.confirmations); assertEquals(1, corrected.corrections); assertNotNull(pending())
    }
    @Test(timeout = 10000) fun maximumConfirmationsNeverWrapAndKeepConfidenceAcrossReopen() = runBlocking {
        val before = rule(Int.MAX_VALUE); db.learningRuleDao().upsert(before); val after = learn()
        assertEquals(Int.MAX_VALUE, after.confirmations); assertEquals(before.corrections, after.corrections)
        assertEquals(.98, after.confidence, 1e-12); assertTrue(after.updatedAt > before.updatedAt)
        val generation = requireNotNull(pending()); reopen()
        assertEquals(after, db.learningRuleDao().findById(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun maximumCorrectionsNeverWrapWhenSuggestionDiffers() = runBlocking {
        val before = rule(corrections = Int.MAX_VALUE); db.learningRuleDao().upsert(before); val after = learn(differed = true)
        assertEquals(before.confirmations + 1, after.confirmations); assertEquals(Int.MAX_VALUE, after.corrections)
        assertNotNull(pending())
    }
    @Test(timeout = 10000) fun changedCategoryResetsConfirmationsAndSaturatesCorrections() = runBlocking {
        val before = rule(Int.MAX_VALUE, Int.MAX_VALUE); db.learningRuleDao().upsert(before); val after = learn("different")
        assertEquals(1, after.confirmations); assertEquals(Int.MAX_VALUE, after.corrections)
        assertEquals("different", after.category); assertEquals(before.id, after.id); assertEquals(before.createdAt, after.createdAt)
    }
    @Test(timeout = 10000) fun learnedTombstoneResetsConfirmationsAndSaturatesCorrections() = runBlocking {
        val before = rule(Int.MAX_VALUE, Int.MAX_VALUE).copy(deletedAt = 1); db.learningRuleDao().upsert(before)
        val after = learn(differed = true)
        assertEquals(1, after.confirmations); assertEquals(Int.MAX_VALUE, after.corrections); assertNull(after.deletedAt)
        assertEquals(before.id, after.id); assertEquals(before.createdAt, after.createdAt); assertNotNull(pending())
    }
    @Test(timeout = 10000) fun negativeLegacyCountersNormalizeOnlyDuringNewLearning() = runBlocking {
        val before = rule(Int.MIN_VALUE, -2); db.learningRuleDao().upsert(before)
        assertEquals(before, db.learningRuleDao().findById(before.id)); assertNull(pending())
        val after = learn()
        assertEquals(1, after.confirmations); assertEquals(0, after.corrections)
        db.learningRuleDao().upsert(before); val corrected = learn(differed = true)
        assertEquals(1, corrected.confirmations); assertEquals(1, corrected.corrections)
    }
    @Test(timeout = 10000) fun countersReachMaximumThenRemainSaturatedWhileRevisionAndIntentAdvance() = runBlocking {
        val before = rule(Int.MAX_VALUE - 1, Int.MAX_VALUE - 1)
            .copy(updatedAt = System.currentTimeMillis() + 100_000)
        db.learningRuleDao().upsert(before); val first = learn(differed = true); val generation = pending()
        val second = learn(differed = true)
        assertEquals(Int.MAX_VALUE, first.confirmations); assertEquals(Int.MAX_VALUE, first.corrections)
        assertEquals(first.confirmations, second.confirmations); assertEquals(first.corrections, second.corrections)
        assertEquals(first.updatedAt + 1, second.updatedAt); assertNotEquals(generation, pending())
    }
    @Test(timeout = 10000) fun failedIntentWriteRollsBackCounterRepairAndAllFields() = runBlocking {
        val before = rule(Int.MIN_VALUE, Int.MAX_VALUE); db.learningRuleDao().upsert(before)
        val generation = db.withTransaction { SyncDispatchJournal(db.openHelper.writableDatabase).mark() }
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_counter_intent BEFORE INSERT ON sync_dispatch_intent BEGIN SELECT RAISE(ABORT,'synthetic'); END")
        failed { learn(differed = true) }; reopen()
        assertEquals(before, db.learningRuleDao().findById(before.id)); assertEquals(generation, pending())
    }
    @Test(timeout = 10000) fun outerRollbackAndCancellationDiscardCounterChangesAndIntent() = runBlocking {
        val before = rule(Int.MAX_VALUE, -2); db.learningRuleDao().upsert(before)
        failed { db.withTransaction { learn(differed = true); error("synthetic rollback") } }
        assertEquals(before, db.learningRuleDao().findById(before.id)); assertNull(pending())
        try { db.withTransaction { learn(differed = true); throw CancellationException("synthetic cancellation") } }
        catch (_: CancellationException) { }
        assertEquals(before, db.learningRuleDao().findById(before.id)); assertNull(pending())
    }
    @Test(timeout = 10000) fun exhaustedRevisionStillRejectsLearningWithoutCounterRepair() = runBlocking {
        val before = rule(Int.MIN_VALUE, Int.MAX_VALUE).copy(updatedAt = Long.MAX_VALUE); db.learningRuleDao().upsert(before)
        failed { learn(differed = true) }; assertEquals(before, db.learningRuleDao().findById(before.id)); assertNull(pending())
    }
    companion object { private const val NAME = "learning-counter-native-test.db" }
}
