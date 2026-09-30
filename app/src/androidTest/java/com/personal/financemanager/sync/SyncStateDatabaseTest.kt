package com.personal.financemanager.sync

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personal.financemanager.data.*
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncStateDatabaseTest {
    private lateinit var context: Context
    private val key = ByteArray(32) { (it + 1).toByte() }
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

    @Test fun operationalStateSurvivesAnEncryptedRoomReopen() = runBlocking {
        val first = open()
        try {
            first.withTransaction {
                val store = SyncStateStore(first.openHelper.writableDatabase, "session")
                store.initialize("dataset")
                store.save("row", SyncStateStore.Row(42, "ack", "conflict"))
                store.setMeta("cursor", "40")
            }
        } finally { first.close() }
        val second = open()
        try {
            second.withTransaction {
                val store = SyncStateStore(second.openHelper.writableDatabase, "session")
                store.initialize("dataset")
                assertEquals(SyncStateStore.Row(42, "ack", "conflict"), store.row("row"))
                assertEquals("40", store.meta("cursor"))
            }
        } finally { second.close() }
    }

    @Test fun restoreInvalidationRejectsAnInflightResponse() = runBlocking {
        val database = open()
        try {
            val prefs = ServerPreferences(context)
            val store = SyncStateStore(database.openHelper.writableDatabase, prefs.syncSession())
            database.withTransaction { store.initialize("dataset"); store.guard(prefs) }
            database.withTransaction { SyncStateStore.invalidate(database.openHelper.writableDatabase) }
            database.withTransaction {
                var rejected = false
                try { store.guard(prefs) } catch (_: IllegalStateException) { rejected = true }
                assertTrue(rejected)
            }
        } finally { database.close() }
    }

    @Test fun upsertingAGoalDoesNotCascadeDeleteItsMovements() = runBlocking {
        val database = open()
        try {
            val goal = FinancialGoalEntity("g", "هدف", "پس‌انداز", 1000, null, "HIGH", "ACTIVE", 1, 1, null)
            database.financialGoalDao().upsert(goal)
            database.goalMovementDao().upsert(GoalMovementEntity("m", "g", 100, null, 1, 1, 1, null))
            database.financialGoalDao().upsert(goal.copy(title = "هدف ویرایش‌شده", updatedAt = 0))
            assertEquals(100L, database.goalMovementDao().findById("m")!!.amountToman)
        } finally { database.close() }
    }
    companion object { private const val NAME = "sync-state-test.db" }
}
