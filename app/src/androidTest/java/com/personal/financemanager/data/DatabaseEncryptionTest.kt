package com.personal.financemanager.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {
    private lateinit var context: Context
    private val key = ByteArray(32) { it.toByte() }

    @Before
    fun setUp() {
        System.loadLibrary("sqlcipher")
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun nativeFailurePreservesAnEncryptedRoomDatabaseAndItsWal() = runBlocking {
        fun openEncrypted() = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII)))
            .build()
        val database = openEncrypted()
        try {
            database.budgetDao().upsert(BudgetEntity("خوراک", 8_000_000, true, 1L, 1L, null))
            val file = context.getDatabasePath(TEST_DB)
            val wal = java.io.File(file.path + "-wal")
            assertTrue("test must exercise a committed WAL", wal.exists() && wal.length() > 0)
            val before = (listOf(file) + listOf("-wal", "-shm", "-journal").map {
                java.io.File(file.path + it)
            }).filter { it.exists() }.associateWith { it.readBytes() }
            val error = assertThrows(DatabaseAccessException::class.java) {
                prepareDatabaseKey(file, { throw UnsatisfiedLinkError("simulated loader failure") },
                    { key }, { error("must not replace key") }, { _, _ -> error("must not migrate") })
            }
            assertEquals(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error.reason)
            before.forEach { (saved, bytes) -> assertArrayEquals(saved.path, bytes, saved.readBytes()) }
            assertArrayEquals(key, prepareDatabaseKey(file, {}, { key },
                { error("must not replace key") }, { _, _ -> error("must not migrate") }))
        } finally {
            database.close()
        }
        val reopened = openEncrypted()
        try {
            assertEquals(8_000_000L, reopened.budgetDao().getAll().single().monthlyLimitToman)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun plaintextRoomDatabaseIsEncryptedWithoutLosingRows() = runBlocking {
        val plain = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .build()
        plain.budgetDao().upsert(BudgetEntity("خوراک", 8_000_000, true, 1L, 1L, null))
        plain.close()
        val file = context.getDatabasePath(TEST_DB)
        assertEquals(DatabaseFileState.PLAINTEXT, DatabaseEncryption.fileState(file))

        assertTrue(DatabaseEncryption.encryptInPlace(file, DatabaseEncryption.keySpec(key)))
        assertEquals(DatabaseFileState.ENCRYPTED, DatabaseEncryption.fileState(file))

        val plainOpen = runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
        }
        assertTrue("framework SQLite must not read the encrypted file", plainOpen.isFailure)

        val encrypted = Room.databaseBuilder(context, FinanceDatabase::class.java, TEST_DB)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII)))
            .build()
        assertEquals(8_000_000L, encrypted.budgetDao().getAll().single().monthlyLimitToman)
        encrypted.close()
    }

    private companion object {
        const val TEST_DB = "encryption-test.db"
    }
}
