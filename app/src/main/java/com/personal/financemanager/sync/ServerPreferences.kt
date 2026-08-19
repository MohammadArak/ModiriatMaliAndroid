package com.personal.financemanager.sync

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class ServerState(
    val baseUrl: String = "",
    val apiKey: String = "",
    val lastCursor: Long = 0L,
    val lastSyncAt: Long = 0L,
    val lastError: String? = null
) {
    val configured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank()
}

class ServerPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun snapshot(): ServerState = ServerState(
        baseUrl = prefs.getString(KEY_BASE_URL, "").orEmpty(),
        apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
        lastCursor = prefs.getLong(KEY_CURSOR, 0L),
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC, 0L),
        lastError = prefs.getString(KEY_LAST_ERROR, null)
    )

    fun observe(): Flow<ServerState> = callbackFlow {
        trySend(snapshot())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(snapshot()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun saveConfig(baseUrl: String, apiKey: String) {
        val normalized = baseUrl.trim().trimEnd('/')
        val serverChanged = prefs.getString(KEY_BASE_URL, "").orEmpty() != normalized
        val edit = prefs.edit().putString(KEY_BASE_URL, normalized).putString(KEY_API_KEY, apiKey.trim()).remove(KEY_LAST_ERROR)
        if (serverChanged) edit.putLong(KEY_CURSOR, 0L).putLong(KEY_LAST_SYNC, 0L)
        edit.apply()
    }

    fun setCursor(cursor: Long) = prefs.edit().putLong(KEY_CURSOR, cursor).apply()
    fun markSuccess(at: Long = System.currentTimeMillis()) { prefs.edit().putLong(KEY_LAST_SYNC, at).remove(KEY_LAST_ERROR).apply() }
    fun markError(message: String) { prefs.edit().putString(KEY_LAST_ERROR, message.take(500)).apply() }

    companion object {
        private const val NAME = "finance_server"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_CURSOR = "last_cursor"
        private const val KEY_LAST_SYNC = "last_sync_at"
        private const val KEY_LAST_ERROR = "last_error"
    }
}
