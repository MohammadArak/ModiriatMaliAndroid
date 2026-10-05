package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.personal.financemanager.sync.SyncStateStore
import com.personal.financemanager.sync.SyncV2Coordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Scheduler failure must not discard already persisted installment identities. */
@RunWith(AndroidJUnit4::class)
class LearningSchedulingDatabaseTest {
    private fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
    id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
    at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
    null, null, null, null, null, null, null, null, null, at, at, null
)
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private lateinit var repo: LearningRuleRepository
    private var requests = 0
    private var failing = true
    private fun open() {
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 89).toByte() }).toByteArray(Charsets.US_ASCII))).build()
        repo = LearningRuleRepository(db) { requests++; if (failing) throw IllegalStateException("synthetic scheduling failure") }
    }
    @Before fun setup() { System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME); open() }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }
    private suspend fun payments() {
        db.transactionDao().insert(financialRow("loan-a").copy(merchantName = "اقساط مصنوعی"))
        db.transactionDao().insert(financialRow("loan-b", at = 1_790_000_000_000L + 30L * 86_400_000L).copy(merchantName = "اقساط مصنوعی"))
    }
    @Test fun schedulingFailureReturnsCommittedSeriesAndDoesNotReconcileTwice() = runBlocking {
        payments(); val first = repo.reconcileInstallments().single()
        val rules = db.learningRuleDao().getAll(); assertEquals(2, InstallmentPlanRule.bindings(rules).size)
        assertTrue(repo.syncSchedulingRetryNeeded.value); assertEquals(1, requests)
        assertEquals(first.id, repo.reconcileInstallments().single().id)
        assertEquals(rules, db.learningRuleDao().getAll()); assertEquals(1, requests)
    }
    @Test fun retrySchedulesOnlyAndNeverChangesBindingsOrFinancialRows() = runBlocking {
        payments(); repo.reconcileInstallments()
        val rules = db.learningRuleDao().getAll(); val rows = db.transactionDao().getAllForSync()
        failing = false; assertTrue(repo.retrySyncScheduling()); assertFalse(repo.syncSchedulingRetryNeeded.value)
        assertEquals(2, requests); assertEquals(rules, db.learningRuleDao().getAll()); assertEquals(rows, db.transactionDao().getAllForSync())
    }
    @Test fun failedRetryRetainsWarningAndSuccessfulRetryClearsItWithoutRelearning() = runBlocking {
        payments(); repo.reconcileInstallments(); val rules = db.learningRuleDao().getAll()
        assertFalse(repo.retrySyncScheduling()); assertTrue(repo.syncSchedulingRetryNeeded.value)
        failing = false; assertTrue(repo.retrySyncScheduling()); assertFalse(repo.syncSchedulingRetryNeeded.value)
        assertEquals(3, requests); assertEquals(rules, db.learningRuleDao().getAll())
    }
    @Test(timeout = 5000) fun callbackRunsAfterRoomCommitAndStableProfileLockRelease() = runBlocking {
        payments()
        repo = LearningRuleRepository(db) {
            assertFalse(db.inTransaction())
            runBlocking { withTimeout(1000) { SyncV2Coordinator.withStableProfile {
                assertEquals(2, InstallmentPlanRule.bindings(db.learningRuleDao().getAll()).size)
            } } }
            requests++
        }
        assertEquals(1, repo.reconcileInstallments().size); assertEquals(1, requests)
    }
    @Test fun cancellationPropagatesButCommittedBindingsSurviveReopen() = runBlocking {
        payments(); repo = LearningRuleRepository(db) { throw CancellationException("synthetic cancellation") }
        try { repo.reconcileInstallments(); fail("Expected cancellation") } catch (_: CancellationException) { }
        val rules = db.learningRuleDao().getAll(); assertEquals(2, InstallmentPlanRule.bindings(rules).size)
        db.close(); open(); assertEquals(rules, db.learningRuleDao().getAll())
        assertEquals(1, repo.reconcileInstallments().size); assertEquals(0, requests)
    }
    @Test fun incompleteProfileDoesNotInventBindingsOrRequestScheduling() = runBlocking {
        payments()
        db.withTransaction {
            val store = SyncStateStore(db.openHelper.writableDatabase, "synthetic")
            store.initialize("synthetic"); store.setMeta("profile_pull_complete", "false")
        }
        assertEquals(1, repo.reconcileInstallments().size)
        assertTrue(db.learningRuleDao().getAll().isEmpty()); assertEquals(0, requests); assertFalse(repo.syncSchedulingRetryNeeded.value)
    }
    @Test fun bindingWriteFailureRollsBackAndNeverRequestsScheduling() = runBlocking {
        payments(); val rows = db.transactionDao().getAllForSync()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER abort_learning_insert BEFORE INSERT ON learning_rules BEGIN SELECT RAISE(ABORT, 'synthetic learning failure'); END")
        try { repo.reconcileInstallments(); fail("Expected binding failure") } catch (error: RuntimeException) {
            assertTrue(error.message.orEmpty().contains("synthetic learning failure"))
        }
        assertTrue(db.learningRuleDao().getAll().isEmpty()); assertEquals(rows, db.transactionDao().getAllForSync())
        assertEquals(0, requests); assertFalse(repo.syncSchedulingRetryNeeded.value)
    }
    companion object { private const val NAME = "learning-scheduling-encrypted.db" }
}
