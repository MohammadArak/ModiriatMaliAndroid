package com.personal.financemanager.data

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DatabaseKeyPreparationTest {
    @get:Rule val folder = TemporaryFolder()
    private val key = ByteArray(32) { it.toByte() }

    private fun fixture(plaintext: Boolean = false): Pair<File, Map<File, ByteArray>> {
        val file = folder.newFile("finance.db")
        file.writeBytes(if (plaintext) "SQLite format 3\u0000".toByteArray() + ByteArray(80) else ByteArray(100) { 37 })
        val files = listOf(file) + listOf("-wal", "-shm", "-journal").map {
            File(file.path + it).apply { writeBytes(byteArrayOf(1, 2, 3)) }
        } + folder.newFile("wrapped-key").apply { writeBytes(key) }
        return file to files.associateWith { it.readBytes() }
    }

    private fun assertPreserved(before: Map<File, ByteArray>) {
        before.forEach { (file, bytes) -> assertArrayEquals(file.path, bytes, file.readBytes()) }
    }

    @Test
    fun `native failure preserves file sidecars and wrapped key and permits retry`() {
        val (file, before) = fixture()
        var readKey = false
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, { throw UnsatisfiedLinkError("temporary failure") },
                { readKey = true; key }, { error("must not create") }, { _, _ -> error("must not migrate") })
        }
        assertEquals(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error.reason)
        assertFalse(readKey)
        assertPreserved(before)
        assertArrayEquals(key, prepareDatabaseKey(file, {}, { key },
            { error("must not create") }, { _, _ -> error("must not migrate") }))
        assertPreserved(before)
    }

    @Test
    fun `temporary unwrap failure cannot replace the stored key`() {
        val (file, before) = fixture()
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { throw IllegalStateException("Keystore unavailable") },
                { error("must not create") }, { _, _ -> error("must not migrate") })
        }
        assertEquals(DatabaseAccessException.Reason.KEY_UNAVAILABLE, error.reason)
        assertPreserved(before)
    }

    @Test
    fun `missing key for encrypted data never starts fresh`() {
        val (file, before) = fixture()
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { null }, { error("must not create") }, { _, _ -> false })
        }
        assertEquals(DatabaseAccessException.Reason.KEY_UNAVAILABLE, error.reason)
        assertPreserved(before)
    }

    @Test
    fun `failed plaintext migration blocks plaintext fallback and can be retried`() {
        val (file, before) = fixture(plaintext = true)
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { key }, { error("must not create") }, { _, _ -> false })
        }
        assertEquals(DatabaseAccessException.Reason.MIGRATION_FAILED, error.reason)
        assertPreserved(before)
        assertArrayEquals(key, prepareDatabaseKey(file, {}, { key },
            { error("must not create") }, { _, actual -> actual.contentEquals(key) }))
    }

    @Test
    fun `native symbol failure during export blocks fallback`() {
        val (file, before) = fixture(plaintext = true)
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { key }, { error("must not create") }, { _, _ -> throw UnsatisfiedLinkError() })
        }
        assertEquals(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error.reason)
        assertPreserved(before)
    }

    @Test
    fun `first install creates a key only when the encryption engine is available`() {
        val file = File(folder.root, "new.db")
        var created = false
        assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, { throw UnsatisfiedLinkError() }, { null },
                { created = true; key }, { _, _ -> true })
        }
        assertFalse(created)
        assertFalse(file.exists())
        assertArrayEquals(key, prepareDatabaseKey(file, {}, { null },
            { created = true; key }, { _, _ -> error("must not migrate") }))
        assertEquals(true, created)
        assertFalse(file.exists())
    }

    @Test
    fun `interrupted swap with only plaintext backup refuses a fresh database`() {
        val file = File(folder.root, "new.db")
        val backup = File(file.path + ".plaintext").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { null }, { error("must not create") }, { _, _ -> false })
        }
        assertEquals(DatabaseAccessException.Reason.FILE_UNAVAILABLE, error.reason)
        assertArrayEquals(byteArrayOf(4, 5, 6), backup.readBytes())
        assertFalse(file.exists())
    }

    @Test
    fun `invalid key length cannot open a database`() {
        val (file, before) = fixture()
        val error = assertThrows(DatabaseAccessException::class.java) {
            prepareDatabaseKey(file, {}, { ByteArray(12) }, { error("must not create") }, { _, _ -> false })
        }
        assertEquals(DatabaseAccessException.Reason.KEY_UNAVAILABLE, error.reason)
        assertPreserved(before)
    }
}
