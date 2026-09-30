package com.personal.financemanager.sync

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.UUID
import com.personal.financemanager.util.Hashing
import com.personal.financemanager.data.FinanceDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ServerState(
    val baseUrl: String = "",
    val apiKey: String = "",
    val lastCursor: Long = 0L,
    val lastCursorId: String = "",
    val lastSyncAt: Long = 0L,
    val lastError: String? = null
) {
    val configured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank()
    val hasApiKey: Boolean get() = apiKey.isNotBlank()
}

class ServerPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    private val secretStore = ApiKeySecretStore()

    fun snapshot(): ServerState = ServerState(
        baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty(),
        apiKey = readApiKey(),
        lastCursor = prefs.getLong(KEY_CURSOR, 0L),
        lastCursorId = prefs.getString(KEY_CURSOR_ID, "").orEmpty(),
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L),
        lastError = prefs.getString(KEY_LAST_ERROR, null)
    )

    fun observe(): Flow<ServerState> = callbackFlow {
        trySend(snapshot())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(snapshot()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /**
     * Blank apiKey means "keep the currently stored key". This lets Settings avoid
     * ever putting the saved secret back into a visible text field.
     */
    suspend fun saveConfig(baseUrl: String, apiKey: String) = withContext(Dispatchers.IO) {
        val database = FinanceDatabase.get(appContext)
        database.withTransaction {
            saveConfigInTransaction(baseUrl, apiKey, database)
        }
    }

    private fun saveConfigInTransaction(baseUrl: String, apiKey: String, database: FinanceDatabase) {
        val normalized = baseUrl.trim().trimEnd('/')
        val serverChanged = prefs.getString(KEY_BASE_URL, "").orEmpty() != normalized ||
            (apiKey.isNotBlank() && apiKey.trim() != readApiKey())
        val edit = prefs.edit().putString(KEY_BASE_URL, normalized).remove(KEY_LAST_ERROR)
        if (apiKey.isNotBlank()) {
            val encrypted = secretStore.encrypt(apiKey.trim())
            edit.putString(KEY_API_KEY_ENCRYPTED, encrypted).remove(KEY_API_KEY_LEGACY)
        }
        if (serverChanged) {
            SyncStateStore.invalidate(database.openHelper.writableDatabase)
            edit.putString("sync_v2_generation", UUID.randomUUID().toString())
            edit.putLong(KEY_CURSOR, 0L)
                .putString(KEY_CURSOR_ID, "")
                .putLong(KEY_LAST_SYNC, 0L)
                .putLong(KEY_PROFILE_PUSHED, 0L)
        }
        edit.apply()
    }

    suspend fun clearConfig() = withContext(Dispatchers.IO) {
        val database = FinanceDatabase.get(appContext)
        database.withTransaction {
            SyncStateStore.invalidate(database.openHelper.writableDatabase)
            secretStore.deleteKey()
            prefs.edit()
                .putString("sync_v2_generation", UUID.randomUUID().toString())
                .remove(KEY_BASE_URL)
                .remove(KEY_API_KEY_ENCRYPTED)
                .remove(KEY_API_KEY_LEGACY)
                .remove(KEY_CURSOR)
                .remove(KEY_CURSOR_ID)
                .remove(KEY_LAST_SYNC)
                .remove(KEY_LAST_ERROR)
                .remove(KEY_PROFILE_PUSHED)
                .apply()
        }
    }

    fun setCursor(cursor: Long, cursorId: String) = prefs.edit()
        .putLong(KEY_CURSOR, cursor)
        .putString(KEY_CURSOR_ID, cursorId)
        .apply()

    fun resetCursor() = prefs.edit()
        .putString("sync_v2_generation", UUID.randomUUID().toString())
        .putLong(KEY_CURSOR, 0L)
        .putString(KEY_CURSOR_ID, "")
        .putLong(KEY_LAST_SYNC, 0L)
        .putLong(KEY_PROFILE_PUSHED, 0L)
        .remove(KEY_LAST_ERROR)
        .apply()

    /** updatedAt watermark of the last profile push; only newer profile rows are sent. */
    fun profilePushedThrough(): Long = prefs.getLong(KEY_PROFILE_PUSHED, 0L)

    fun setProfilePushedThrough(updatedAt: Long) = prefs.edit().putLong(KEY_PROFILE_PUSHED, updatedAt).apply()

    fun markSuccess(at: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_SYNC, at).remove(KEY_LAST_ERROR).apply()
    }

    fun markError(message: String) {
        prefs.edit().putString(KEY_LAST_ERROR, message.take(500)).apply()
    }

    /** Non-secret identity; financial payloads and revisions stay in SQLCipher. */
    @Synchronized
    fun clientId(): String {
        prefs.getString("sync_v2_client", null)?.let { return it }
        val id = UUID.randomUUID().toString()
        check(prefs.edit().putString("sync_v2_client", id).commit())
        return id
    }

    fun syncSession(state: ServerState = snapshot()): String = Hashing.sha256(
        state.baseUrl + "|" + state.apiKey + "|" + prefs.getString("sync_v2_generation", "initial")
    )

    private fun readApiKey(): String {
        val encrypted = prefs.getString(KEY_API_KEY_ENCRYPTED, null)
        if (!encrypted.isNullOrBlank()) {
            return secretStore.decrypt(encrypted).orEmpty()
        }

        // One-time migration from versions that kept the API key as plaintext.
        val legacy = prefs.getString(KEY_API_KEY_LEGACY, null)?.trim().orEmpty()
        if (legacy.isBlank()) return ""
        return runCatching {
            val migrated = secretStore.encrypt(legacy)
            prefs.edit().putString(KEY_API_KEY_ENCRYPTED, migrated).remove(KEY_API_KEY_LEGACY).apply()
            legacy
        }.getOrDefault("")
    }

    companion object {
        private const val NAME = "finance_server"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_API_KEY_LEGACY = "api_key"
        private const val KEY_API_KEY_ENCRYPTED = "api_key_encrypted_v1"
        private const val KEY_CURSOR = "last_cursor"
        private const val KEY_CURSOR_ID = "last_cursor_id"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_PROFILE_PUSHED = "profile_pushed_through"
    }
}

private class ApiKeySecretStore {
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val payload = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$iv:$payload"
    }

    fun deleteKey() {
        runCatching {
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    fun decrypt(value: String): String? = runCatching {
        val separator = value.indexOf(':')
        require(separator > 0 && separator < value.lastIndex)
        val iv = Base64.decode(value.substring(0, separator), Base64.NO_WRAP)
        val encrypted = Base64.decode(value.substring(separator + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    private fun getOrCreateKey(): SecretKey {
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "finance_server_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
