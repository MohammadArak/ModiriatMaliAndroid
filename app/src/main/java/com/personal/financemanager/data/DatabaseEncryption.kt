package com.personal.financemanager.data

import android.content.Context
import android.util.Log
import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

/**
 * Opens the finance database encrypted with SQLCipher, migrating an existing
 * plaintext file in place. Every failure path keeps the user's data: a failed
 * migration leaves the plaintext file untouched and is retried on next launch.
 */
internal object DatabaseEncryption {
    private const val TAG = "DatabaseEncryption"

    enum class FileState { MISSING, PLAINTEXT, ENCRYPTED }

    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    fun fileState(file: File): FileState {
        if (!file.exists() || file.length() == 0L) return FileState.MISSING
        val header = ByteArray(SQLITE_HEADER.size)
        val read = file.inputStream().use { it.read(header) }
        return if (read == header.size && header.contentEquals(SQLITE_HEADER)) FileState.PLAINTEXT else FileState.ENCRYPTED
    }

    /** SQLCipher raw-key syntax: skips the passphrase KDF, the key is already random. */
    fun keySpec(key: ByteArray): String = "x'" + key.joinToString("") { "%02X".format(it) } + "'"

    /** Returns the factory Room should use, or null to open the database as plain SQLite. */
    fun openHelperFactory(context: Context, name: String): SupportSQLiteOpenHelper.Factory? {
        val file = context.getDatabasePath(name)
        val state = fileState(file)
        val nativeReady = runCatching { System.loadLibrary("sqlcipher") }.isSuccess
        val keyStore = DatabaseKeyStore(context)
        val key: ByteArray? = if (!nativeReady) null else try {
            keyStore.load() ?: if (state == FileState.ENCRYPTED) null else keyStore.create()
        } catch (error: Exception) {
            Log.w(TAG, "database key unavailable: ${error.javaClass.simpleName}")
            null
        }

        if (key == null) {
            if (state == FileState.ENCRYPTED) {
                // The file cannot be read without its key; set it aside rather than crash
                // on every launch, and start clean.
                setAside(file, "unreadable")
                keyStore.clear()
            }
            return null
        }

        if (state == FileState.PLAINTEXT) {
            val migrated = runCatching { encryptInPlace(file, keySpec(key)) }
                .onFailure { Log.w(TAG, "encryption migration failed; staying on plaintext", it) }
                .getOrDefault(false)
            if (!migrated) return null
        }
        return SupportOpenHelperFactory(keySpec(key).toByteArray(Charsets.US_ASCII))
    }

    /** Copies [file] into an encrypted twin, verifies it, then swaps it in. */
    fun encryptInPlace(file: File, keySpec: String): Boolean {
        val tmp = File(file.path + ".encrypting")
        val backup = File(file.path + ".plaintext")
        tmp.delete()
        val expectedTables: Map<String, Long>
        val userVersion: Int
        SQLiteDatabase.openDatabase(file.path, "", null, SQLiteDatabase.OPEN_READWRITE, null, null).use { plain ->
            userVersion = plain.version
            expectedTables = rowCounts(plain)
            plain.rawExecSQL("ATTACH DATABASE ? AS encrypted KEY ?", tmp.path, keySpec)
            plain.rawExecSQL("SELECT sqlcipher_export('encrypted')")
            plain.rawExecSQL("PRAGMA encrypted.user_version = $userVersion")
            plain.rawExecSQL("DETACH DATABASE encrypted")
        }
        val verified = SQLiteDatabase.openDatabase(tmp.path, keySpec, null, SQLiteDatabase.OPEN_READONLY, null, null).use { enc ->
            enc.version == userVersion && rowCounts(enc) == expectedTables
        }
        if (!verified) {
            tmp.delete()
            return false
        }
        // The plaintext connection is closed, so its WAL has been checkpointed into the file.
        if (!file.renameTo(backup)) {
            tmp.delete()
            return false
        }
        sidecars(file).forEach { it.delete() }
        if (!tmp.renameTo(file)) {
            backup.renameTo(file)
            return false
        }
        backup.delete()
        sidecars(backup).forEach { it.delete() }
        return true
    }

    private fun rowCounts(db: SQLiteDatabase): Map<String, Long> {
        val tables = mutableListOf<String>()
        db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'", emptyArray<String>()).use { c ->
            while (c.moveToNext()) tables += c.getString(0)
        }
        return tables.associateWith { table ->
            db.rawQuery("SELECT COUNT(*) FROM \"${table.replace("\"", "\"\"")}\"", emptyArray<String>()).use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            }
        }
    }

    private fun sidecars(file: File) = listOf("-wal", "-shm", "-journal").map { File(file.path + it) }

    private fun setAside(file: File, reason: String) {
        val target = File(file.path + ".$reason-${System.currentTimeMillis()}")
        if (file.renameTo(target)) sidecars(file).forEach { it.delete() }
        Log.w(TAG, "database set aside as ${target.name}")
    }
}
