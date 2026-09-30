package com.personal.financemanager.data

import java.io.File

internal enum class DatabaseFileState { MISSING, PLAINTEXT, ENCRYPTED }

internal class DatabaseAccessException(
    val reason: Reason,
    cause: Throwable? = null
) : IllegalStateException("دسترسی امن به اطلاعات فعلاً ممکن نیست.", cause) {
    enum class Reason { FILE_UNAVAILABLE, ENGINE_UNAVAILABLE, KEY_UNAVAILABLE, MIGRATION_FAILED, OPEN_FAILED }
}

internal fun databaseFileState(file: File): DatabaseFileState {
    if (!file.exists() || file.length() == 0L) return DatabaseFileState.MISSING
    val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    val actual = ByteArray(header.size)
    val read = file.inputStream().use { it.read(actual) }
    return if (read == header.size && actual.contentEquals(header)) {
        DatabaseFileState.PLAINTEXT
    } else DatabaseFileState.ENCRYPTED
}

/** Dependencies are explicit so failure/retry behavior can be tested without a Keystore.
 * Never clears a key, renames a user's file or chooses an unencrypted fallback.
 */
internal fun prepareDatabaseKey(
    file: File,
    loadNative: () -> Unit,
    loadKey: () -> ByteArray?,
    createKey: () -> ByteArray,
    migrate: (File, ByteArray) -> Boolean
): ByteArray {
    val state = try {
        // A failed swap may have left the original under its backup name. Do not
        // silently create a new database over that unfinished recovery state.
        val detected = databaseFileState(file)
        if (detected == DatabaseFileState.MISSING && File(file.path + ".plaintext").exists()) {
            throw DatabaseAccessException(DatabaseAccessException.Reason.FILE_UNAVAILABLE)
        }
        detected
    } catch (error: DatabaseAccessException) {
        throw error
    } catch (error: Exception) {
        throw DatabaseAccessException(DatabaseAccessException.Reason.FILE_UNAVAILABLE, error)
    }
    try {
        loadNative()
    } catch (error: LinkageError) {
        throw DatabaseAccessException(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error)
    } catch (error: Exception) {
        throw DatabaseAccessException(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error)
    }
    val key = try {
        loadKey() ?: if (state == DatabaseFileState.ENCRYPTED) {
            throw DatabaseAccessException(DatabaseAccessException.Reason.KEY_UNAVAILABLE)
        } else createKey()
    } catch (error: DatabaseAccessException) {
        throw error
    } catch (error: Exception) {
        throw DatabaseAccessException(DatabaseAccessException.Reason.KEY_UNAVAILABLE, error)
    }
    if (key.size != 32) throw DatabaseAccessException(DatabaseAccessException.Reason.KEY_UNAVAILABLE)
    if (state == DatabaseFileState.PLAINTEXT) {
        val migrated = try {
            migrate(file, key)
        } catch (error: LinkageError) {
            throw DatabaseAccessException(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error)
        } catch (error: Exception) {
            throw DatabaseAccessException(DatabaseAccessException.Reason.MIGRATION_FAILED, error)
        }
        if (!migrated) throw DatabaseAccessException(DatabaseAccessException.Reason.MIGRATION_FAILED)
    }
    return key
}
