package com.personal.financemanager.data

import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

/**
 * One scheduling intent in the SAME encrypted DB transaction as the financial mutation.
 * Operational only: no row IDs, SMS, credentials or snapshots; never part of financial exports.
 * It stays until a successful sync attempt completes the captured generation. A newer mutation
 * replaces the generation, so an older worker cannot clear its intent. It is not server ACK state.
 */
internal class SyncDispatchJournal(private val sql: SupportSQLiteDatabase) {
    fun pendingGeneration(): String? {
        requireTransaction()
        if (!exists()) return null // Healthy read does not create an operational table.
        return sql.query("SELECT generation FROM sync_dispatch_intent WHERE slot=1").use {
            if (!it.moveToFirst()) null else it.getString(0).also { value ->
                check(value != null && UUID.fromString(value).toString() == value) {
                    "Scheduling intent is invalid"
                }
            }
        }
    }

    fun mark(): String {
        requireTransaction()
        sql.execSQL("CREATE TABLE IF NOT EXISTS sync_dispatch_intent(slot INTEGER PRIMARY KEY NOT NULL CHECK(slot=1), generation TEXT NOT NULL)")
        val generation = UUID.randomUUID().toString()
        sql.execSQL("INSERT OR REPLACE INTO sync_dispatch_intent(slot,generation) VALUES (1,?)", arrayOf(generation))
        return generation
    }

    fun complete(expectedGeneration: String?): Boolean {
        requireTransaction()
        if (expectedGeneration == null || !exists()) return false
        return sql.compileStatement("DELETE FROM sync_dispatch_intent WHERE slot=1 AND generation=?").use {
            it.bindString(1, expectedGeneration)
            it.executeUpdateDelete() == 1
        }
    }

    private fun exists(): Boolean = sql.query(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='sync_dispatch_intent'"
    ).use { it.moveToFirst() }

    private fun requireTransaction() = check(sql.inTransaction()) {
        "Scheduling intent requires the financial database transaction"
    }
}

internal fun FinanceDatabase.recordSyncDispatchIntent(required: Boolean = true) {
    if (required) SyncDispatchJournal(openHelper.writableDatabase).mark()
}
