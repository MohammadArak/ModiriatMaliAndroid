package com.personal.financemanager.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

/**
 * Opens the finance database encrypted with SQLCipher, migrating an existing
 * plaintext file in place. Unavailable keys/engine stop access without resetting
 * the database; the caller can present recovery and retry after a transient error.
 */
internal object DatabaseEncryption {
    fun fileState(file: File): DatabaseFileState = databaseFileState(file)

    /** SQLCipher raw-key syntax: skips the passphrase KDF, the key is already random. */
    fun keySpec(key: ByteArray): String = "x'" + key.joinToString("") { "%02X".format(it) } + "'"

    /** Returns an encrypted factory or throws; never downgrades to plain SQLite. */
    fun openHelperFactory(context: Context, name: String): SupportSQLiteOpenHelper.Factory {
        val file = context.getDatabasePath(name)
        val keyStore = DatabaseKeyStore(context)
        val key = prepareDatabaseKey(
            file = file,
            loadNative = { System.loadLibrary("sqlcipher") },
            loadKey = keyStore::load,
            createKey = keyStore::create,
            migrate = { plain, secret -> encryptInPlace(plain, keySpec(secret)) }
        )
        return try {
            SupportOpenHelperFactory(keySpec(key).toByteArray(Charsets.US_ASCII))
        } catch (error: LinkageError) {
            throw DatabaseAccessException(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error)
        }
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

}
