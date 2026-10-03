package com.personal.financemanager.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceDatabaseMigrationTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrateFromVersion1To10PreservesTransactionAndBuildsCurrentSchema() = runBlocking {
        createVersion1Database()

        val room = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .build()

        val legacy = room.transactionDao().findById("legacy-1")
        requireNotNull(legacy)
        assertEquals("legacy-1", legacy.id)
        assertEquals("بانک نمونه", legacy.bankName)
        assertEquals(125_000L, legacy.amount)
        assertNull(legacy.deletedAt)
        assertNull(legacy.merchantName)
        assertNull(legacy.tags)
        assertNull(legacy.splits)

        val sqlite = room.openHelper.writableDatabase
        assertEquals(10, sqlite.version)
        val expectedTables = setOf(
            "transactions", "sms_patterns", "sms_contexts", "learning_rules",
            "budgets", "wealth_items", "financial_goals", "goal_movements", "unknown_sms_reviews", "duplicate_delete_undo"
        )
        val actualTables = mutableSetOf<String>()
        sqlite.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
            while (cursor.moveToNext()) actualTables += cursor.getString(0)
        }
        assertTrue(actualTables.containsAll(expectedTables))

        val transactionColumns = mutableSetOf<String>()
        sqlite.query("PRAGMA table_info(transactions)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) transactionColumns += cursor.getString(nameIndex)
        }
        assertTrue(transactionColumns.containsAll(setOf("merchantName", "suggestionConfidence", "deletedAt")))

        val foreignKeys = mutableListOf<String>()
        sqlite.query("PRAGMA foreign_key_list(goal_movements)").use { cursor ->
            val tableIndex = cursor.getColumnIndexOrThrow("table")
            while (cursor.moveToNext()) foreignKeys += cursor.getString(tableIndex)
        }
        assertTrue(foreignKeys.contains("financial_goals"))
        room.close()
    }

    @Test fun migrationFromVersion9PreservesExistingReviewDataAndAddsEmptyLocalQueues() = runBlocking {
        createVersion1Database()
        val room = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS).build()
        val retained = requireNotNull(room.transactionDao().findById("legacy-1"))
            .copy(note = "یادداشت محفوظ", tags = "خرید", splits = "خانه|1000", status = "CONFIRMED")
        room.transactionDao().update(retained)
        val sqlite = room.openHelper.writableDatabase
        // Version 9 has identical financial columns; remove only the two new tables.
        sqlite.execSQL("DROP TABLE unknown_sms_reviews")
        sqlite.execSQL("DROP TABLE duplicate_delete_undo")
        sqlite.execSQL("DROP TABLE room_master_table")
        sqlite.version = 9
        room.close()
        val reopened = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS).build()
        assertEquals(10, reopened.openHelper.writableDatabase.version)
        assertEquals(listOf(retained), reopened.transactionDao().getAllForSync())
        assertNull(reopened.localReviewDao().lastUndo())
        assertEquals(0, reopened.localReviewDao().observeUnknownCount().first())
        reopened.close()
    }

    private fun createVersion1Database() {
        val path = context.getDatabasePath(TEST_DB)
        path.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(path, null)
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS transactions (
                id TEXT NOT NULL PRIMARY KEY,
                dedupeKey TEXT NOT NULL,
                type TEXT NOT NULL,
                amount INTEGER NOT NULL,
                amountUnit TEXT NOT NULL,
                balanceAfter INTEGER,
                balanceUnit TEXT,
                bankName TEXT,
                accountHint TEXT,
                sender TEXT NOT NULL,
                rawSms TEXT NOT NULL,
                transactionAt INTEGER NOT NULL,
                receivedAt INTEGER NOT NULL,
                category TEXT,
                subcategory TEXT,
                note TEXT,
                status TEXT NOT NULL,
                source TEXT NOT NULL,
                confidence REAL NOT NULL,
                syncStatus TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_transactions_dedupeKey ON transactions(dedupeKey)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_status ON transactions(status)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transactionAt ON transactions(transactionAt)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_syncStatus ON transactions(syncStatus)")

        val now = 1_700_000_000_000L
        val values = ContentValues().apply {
            put("id", "legacy-1")
            put("dedupeKey", "legacy-dedupe-1")
            put("type", "EXPENSE")
            put("amount", 125_000L)
            put("amountUnit", "TOMAN")
            putNull("balanceAfter")
            putNull("balanceUnit")
            put("bankName", "بانک نمونه")
            put("accountHint", "1234")
            put("sender", "BANK")
            put("rawSms", "legacy raw sms")
            put("transactionAt", now)
            put("receivedAt", now)
            putNull("category")
            putNull("subcategory")
            putNull("note")
            put("status", "PENDING")
            put("source", "SMS")
            put("confidence", 0.9)
            put("syncStatus", "PENDING")
            put("createdAt", now)
            put("updatedAt", now)
        }
        check(db.insertOrThrow("transactions", null, values) != -1L)
        db.version = 1
        db.close()
    }

    private companion object {
        const val TEST_DB = "migration-v1-to-v9.db"
    }
}
