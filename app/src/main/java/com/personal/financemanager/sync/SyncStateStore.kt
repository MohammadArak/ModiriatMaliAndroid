package com.personal.financemanager.sync

import androidx.sqlite.db.SupportSQLiteDatabase

/** Operational cache in the SAME encrypted database. Excluded from financial backups.
 * These tables intentionally are not Room financial entities and do not change v9.
 * Call only inside FinanceDatabase.withTransaction; guards reject stale HTTP responses.
 */
internal class SyncStateStore(private val sql: SupportSQLiteDatabase, private val session: String) {
    data class Row(val revision: Long = 0, val ack: String? = null, val conflict: String? = null)

    fun initialize(dataset: String) {
        create(sql)
        if (meta("session") != session || meta("dataset") != dataset) {
            invalidate(sql)
            setMeta("session", session)
            setMeta("dataset", dataset)
            setMeta("cursor", "0")
        }
    }

    fun guard(prefs: ServerPreferences) {
        check(prefs.syncSession() == session && meta("session") == session) {
            "تنظیمات یا اطلاعات دستگاه تغییر کرده؛ همگام‌سازی را دوباره اجرا کنید."
        }
    }

    fun meta(name: String): String? = sql.query("SELECT value FROM sync_v2_meta WHERE name=?", arrayOf(name)).use {
        if (it.moveToFirst()) it.getString(0) else null
    }
    fun setMeta(name: String, value: String) = sql.execSQL(
        "INSERT OR REPLACE INTO sync_v2_meta(name,value) VALUES (?,?)", arrayOf(name, value)
    )
    fun row(key: String): Row = sql.query(
        "SELECT revision,ack,conflict FROM sync_v2_rows WHERE row_key=?", arrayOf(key)
    ).use { if (it.moveToFirst()) Row(it.getLong(0), if (it.isNull(1)) null else it.getString(1),
        if (it.isNull(2)) null else it.getString(2)) else Row() }
    fun save(key: String, value: Row) = sql.execSQL(
        "INSERT OR REPLACE INTO sync_v2_rows(row_key,revision,ack,conflict) VALUES (?,?,?,?)",
        arrayOf<Any?>(key, value.revision, value.ack, value.conflict)
    )
    fun conflicts(): List<Pair<String, String>> = sql.query(
        "SELECT row_key,conflict FROM sync_v2_rows WHERE conflict IS NOT NULL"
    ).use { buildList { while (it.moveToNext()) add(it.getString(0) to it.getString(1)) } }
    fun maximumRevision(): Long = sql.query("SELECT COALESCE(MAX(revision),0) FROM sync_v2_rows").use {
        it.moveToFirst(); it.getLong(0)
    }

    companion object {
        /** A failed or interrupted partial pull must not invent membership from half a profile. */
        fun profilePullComplete(sql: SupportSQLiteDatabase): Boolean {
            val exists = sql.query("SELECT name FROM sqlite_master WHERE type='table' AND name='sync_v2_meta'").use { it.moveToFirst() }
            if (!exists) return true
            return sql.query("SELECT value FROM sync_v2_meta WHERE name='profile_pull_complete'").use {
                !it.moveToFirst() || it.getString(0) != "false"
            }
        }
        private fun create(sql: SupportSQLiteDatabase) {
            sql.execSQL("CREATE TABLE IF NOT EXISTS sync_v2_meta(name TEXT PRIMARY KEY NOT NULL,value TEXT NOT NULL)")
            sql.execSQL("CREATE TABLE IF NOT EXISTS sync_v2_rows(row_key TEXT PRIMARY KEY NOT NULL,revision INTEGER NOT NULL,ack TEXT,conflict TEXT)")
        }
        fun invalidate(sql: SupportSQLiteDatabase) {
            create(sql)
            sql.execSQL("DELETE FROM sync_v2_rows")
            sql.execSQL("DELETE FROM sync_v2_meta")
        }
    }
}
