package com.personal.financemanager.data

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Operational change tokens only: no SMS, names, drafts or snapshots.
 * Triggers cover direct DAO/portability writes too, including delete/recreate/delete cycles.
 */
internal class SmsPatternChangeJournal(private val sql: SupportSQLiteDatabase) {
    fun install() {
        requireTransaction()
        sql.execSQL(CREATE_TABLE)
        for (statement in TRIGGERS) sql.execSQL(statement)
    }

    fun generation(id: String): String? {
        requireTransaction()
        val exists = sql.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='local_sms_pattern_changes'").use { it.moveToFirst() }
        if (!exists) return null
        return sql.query("SELECT generation FROM local_sms_pattern_changes WHERE patternId=?", arrayOf(id)).use {
            if (!it.moveToFirst()) null else it.getString(0).also { value ->
                check(value != null && value.matches(Regex("[0-9a-f]{32}"))) { "Pattern change token is invalid" }
            }
        }
    }

    private fun requireTransaction() = check(sql.inTransaction()) { "Pattern change tokens require the setting transaction" }

    companion object {
        internal const val CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS local_sms_pattern_changes(patternId TEXT NOT NULL PRIMARY KEY, generation TEXT NOT NULL)"
        internal val TRIGGERS = listOf(
            "CREATE TRIGGER IF NOT EXISTS local_sms_pattern_insert_generation AFTER INSERT ON sms_patterns BEGIN INSERT OR REPLACE INTO local_sms_pattern_changes(patternId,generation) VALUES(NEW.id,lower(hex(randomblob(16)))); END",
            "CREATE TRIGGER IF NOT EXISTS local_sms_pattern_update_generation AFTER UPDATE ON sms_patterns BEGIN INSERT OR REPLACE INTO local_sms_pattern_changes(patternId,generation) VALUES(NEW.id,lower(hex(randomblob(16)))); END",
            "CREATE TRIGGER IF NOT EXISTS local_sms_pattern_delete_generation AFTER DELETE ON sms_patterns BEGIN INSERT OR REPLACE INTO local_sms_pattern_changes(patternId,generation) VALUES(OLD.id,lower(hex(randomblob(16)))); END"
        )
    }
}
