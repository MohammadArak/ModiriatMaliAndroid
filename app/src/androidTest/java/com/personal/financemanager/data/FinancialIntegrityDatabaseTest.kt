package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Run on a device: real Room/KSP, SQLCipher, repository reconciliation and encrypted reopen. */
@RunWith(AndroidJUnit4::class)
class FinancialIntegrityDatabaseTest {
    private lateinit var context: Context
    private val key = ByteArray(32) { (it + 10).toByte() }
    @Before fun setup() {
        System.loadLibrary("sqlcipher")
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(NAME)
    }
    @After fun cleanup() { context.deleteDatabase(NAME) }
    private fun open() = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
        .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
        .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII)))
        .build()
    private fun payment(id: String, amount: Long = 500_000, day: Int = 0) = TransactionEntity(
        id, "key-$id", "EXPENSE", amount, "TOMAN", null, null, "ملت", "1234", "BANK", "",
        1_790_000_000_000L + day * 86_400_000L, 0, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0,
        "PENDING", "اسنپ پی", null, null, null, null, null, null, null, null, 1, 1, null)

    @Test fun planIdentityAndTotalSurviveAmountDriftAndEncryptedReopen() = runBlocking {
        val first = open()
        val id: String
        try {
            val repo = LearningRuleRepository(first) {}
            first.transactionDao().insert(payment("a"))
            first.transactionDao().insert(payment("b", day = 30))
            val before = repo.reconcileInstallments().single()
            id = before.id
            repo.setInstallmentTotal(id, 12, before.title)
            first.transactionDao().insert(payment("c", 510_000, 60))
            val after = repo.reconcileInstallments().single()
            assertEquals(id, after.id)
            assertEquals(12, after.totalCount)
            assertEquals(9, after.remainingCount)
        } finally { first.close() }
        val second = open()
        try {
            val plan = LearningRuleRepository(second) {}.reconcileInstallments().single()
            assertEquals(id, plan.id)
            assertEquals(12, plan.totalCount)
            assertEquals(3, InstallmentPlanRule.bindings(second.learningRuleDao().getAll()).size)
        } finally { second.close() }
    }

    @Test fun userCanSplitAndMovePaymentsBetweenEqualAmountLoans() = runBlocking {
        val db = open()
        try {
            val repo = LearningRuleRepository(db) {}
            listOf(payment("a"), payment("b", day = 1), payment("c", day = 30)).forEach { db.transactionDao().insert(it) }
            val original = repo.reconcileInstallments().single()
            repo.setInstallmentTotal(original.id, 12, original.title)
            assertTrue(repo.moveInstallmentPayments(original.id, setOf("b"), null, 4))
            val split = repo.reconcileInstallments()
            assertEquals(2, split.size)
            val destination = split.single { it.id != original.id }
            assertEquals(4, destination.totalCount)
            assertTrue(repo.moveInstallmentPayments(original.id, setOf("c"), destination.id, null))
            assertEquals(2, repo.reconcileInstallments().single { it.id == destination.id }.paidCount)
            assertFalse(repo.moveInstallmentPayments(original.id, setOf("missing"), destination.id, null))
        } finally { db.close() }
    }

    @Test fun daoRejectsOverwriteAndFailedClaimRollsBack() = runBlocking {
        val db = open()
        try {
            val tx = payment("a").copy(merchantName = null)
            db.transactionDao().insert(tx)
            val context = SmsContextEntity("c", "context-c", "ملت", "PURCHASE", tx.amount, "TOMAN", "اولی", null, "BANK", "", tx.transactionAt, "other", 1)
            db.smsContextDao().insert(context)
            var failed = false
            try {
                db.withTransaction {
                    assertEquals(1, db.transactionDao().attachContext(tx.id, "اولی", null, "PURCHASE", tx.amount,
                        "TOMAN", null, null, null, null, 2, 1))
                    check(db.smsContextDao().markMatched(context.id, tx.id) == 1)
                }
            } catch (_: IllegalStateException) { failed = true }
            assertTrue(failed)
            assertNull(db.transactionDao().findById(tx.id)!!.contextKind)
            db.withTransaction {
                assertEquals(1, db.transactionDao().attachContext(tx.id, "اولی", null, "PURCHASE", tx.amount,
                    "TOMAN", null, null, null, null, 2, 1))
            }
            assertEquals(0, db.transactionDao().attachContext(tx.id, "دومی", null, "PURCHASE", tx.amount,
                "TOMAN", null, null, null, null, 3, 2))
            assertEquals("اولی", db.transactionDao().findById(tx.id)!!.merchantName)
        } finally { db.close() }
    }

    @Test fun interruptedProfilePullDoesNotInventPlanMembership() = runBlocking {
        val db = open()
        try {
            val repo = LearningRuleRepository(db) {}
            db.transactionDao().insert(payment("a"))
            val store = com.personal.financemanager.sync.SyncStateStore(db.openHelper.writableDatabase, "test")
            db.withTransaction {
                store.initialize("dataset")
                store.setMeta("profile_pull_complete", "false")
            }
            val preview = repo.reconcileInstallments().single()
            assertTrue(InstallmentPlanRule.bindings(db.learningRuleDao().getAll()).isEmpty())
            assertFalse(repo.saveInstallmentTotal(preview.id, 12, preview.title))
            db.withTransaction { store.setMeta("profile_pull_complete", "true") }
            assertEquals(preview.id, repo.reconcileInstallments().single().id)
            assertEquals(1, InstallmentPlanRule.bindings(db.learningRuleDao().getAll()).size)
        } finally { db.close() }
    }
    companion object { private const val NAME = "financial-integrity-test.db" }
}
