package com.personal.financemanager.sms

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the last inbox import merged as duplicates, for the transactions banner. */
data class DuplicateMergeNotice(val duplicates: Int, val imported: Int, val at: Long)

class ImportStatsStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sms_import_stats", Context.MODE_PRIVATE)
    private val _notice = MutableStateFlow(read())
    val notice: StateFlow<DuplicateMergeNotice?> = _notice.asStateFlow()

    fun recordImport(duplicates: Int, imported: Int, at: Long = System.currentTimeMillis()) {
        prefs.edit {
            putInt(KEY_DUPLICATES, duplicates)
            putInt(KEY_IMPORTED, imported)
            putLong(KEY_AT, at)
            putBoolean(KEY_DISMISSED, duplicates == 0)
        }
        _notice.value = read()
    }

    fun dismiss() {
        prefs.edit { putBoolean(KEY_DISMISSED, true) }
        _notice.value = null
    }

    private fun read(): DuplicateMergeNotice? {
        if (prefs.getBoolean(KEY_DISMISSED, true)) return null
        val duplicates = prefs.getInt(KEY_DUPLICATES, 0).takeIf { it > 0 } ?: return null
        return DuplicateMergeNotice(duplicates, prefs.getInt(KEY_IMPORTED, 0), prefs.getLong(KEY_AT, 0L))
    }

    companion object {
        private const val KEY_DUPLICATES = "duplicates"
        private const val KEY_IMPORTED = "imported"
        private const val KEY_AT = "at"
        private const val KEY_DISMISSED = "dismissed"

        @Volatile private var instance: ImportStatsStore? = null
        fun get(context: Context): ImportStatsStore = instance ?: synchronized(this) {
            instance ?: ImportStatsStore(context).also { instance = it }
        }
    }
}
