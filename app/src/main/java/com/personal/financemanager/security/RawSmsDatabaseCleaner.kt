
package com.personal.financemanager.security

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personal.financemanager.data.FinanceDatabase

/**
 * Clears legacy raw SMS columns without changing the Room schema. Column discovery
 * is conservative and only targets names that explicitly indicate raw SMS/message data.
 */
object RawSmsDatabaseCleaner {
    data class CleanupResult(val clearedRows: Int, val databases: Int, val errors: List<String>)

    fun purgeAll(context: Context): CleanupResult = clean(context, retentionDays = 0)

    fun applyRetention(context: Context, retentionDays: Int): CleanupResult {
        if (retentionDays < 0) return CleanupResult(0, 0, emptyList())
        return clean(context, retentionDays)
    }

    private fun clean(context: Context, retentionDays: Int): CleanupResult {
        // Goes through Room's own connection: the file may be encrypted, so a plain
        // framework SQLiteDatabase could no longer open it.
        return try {
            val database = FinanceDatabase.get(context)
            val changed = cleanDatabase(database.openHelper.writableDatabase, retentionDays)
            // Raw SQL runs outside Room's normal DAO transaction wrapper. Publish
            // purged bodies to active review screens and invalidate unsafe undo.
            database.invalidationTracker.refreshAsync()
            CleanupResult(changed, 1, emptyList())
        } catch (error: Throwable) {
            CleanupResult(0, 0, listOf("${FinanceDatabase.DATABASE_NAME}: ${error.javaClass.simpleName}"))
        }
    }

    private fun cleanDatabase(db: SupportSQLiteDatabase, retentionDays: Int): Int {
        var changed = 0
        val tables = mutableListOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'").use { cursor ->
            while (cursor.moveToNext()) tables += cursor.getString(0)
        }
        db.beginTransaction()
        try {
            for (table in tables) {
                val columns = columns(db, table)
                val sensitive = columns.filter { isSensitiveColumn(it.name) }
                if (sensitive.isEmpty()) continue
                val time = columns.firstOrNull { isTimeColumn(it.name) && isNumericType(it.type) }
                for (column in sensitive) {
                    val where = when {
                        retentionDays == 0 -> "${q(column.name)} IS NOT NULL AND ${q(column.name)} <> ''"
                        time != null -> {
                            val cutoffMillis = System.currentTimeMillis() - retentionDays.toLong() * 86_400_000L
                            val cutoffSeconds = cutoffMillis / 1_000L
                            "${q(column.name)} IS NOT NULL AND ${q(column.name)} <> '' AND (CASE WHEN ABS(${q(time.name)}) >= 100000000000 THEN ${q(time.name)} < $cutoffMillis ELSE ${q(time.name)} < $cutoffSeconds END)"
                        }
                        else -> continue
                    }
                    db.execSQL("UPDATE ${q(table)} SET ${q(column.name)} = '' WHERE $where")
                    db.query("SELECT changes()").use { c -> if (c.moveToFirst()) changed += c.getInt(0) }
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    private data class ColumnInfo(val name: String, val type: String)

    private fun columns(db: SupportSQLiteDatabase, table: String): List<ColumnInfo> {
        val result = mutableListOf<ColumnInfo>()
        db.query("PRAGMA table_info(${q(table)})").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val typeIndex = cursor.getColumnIndex("type")
            while (cursor.moveToNext()) {
                result += ColumnInfo(cursor.getString(nameIndex), cursor.getString(typeIndex).orEmpty())
            }
        }
        return result
    }

    private fun isSensitiveColumn(name: String): Boolean {
        val value = name.lowercase().replace("_", "")
        return value in setOf("rawsms", "rawmessage", "rawbody", "smsbody", "messageraw") ||
            (value.contains("raw") && (value.contains("sms") || value.contains("message") || value.contains("body")))
    }

    private fun isTimeColumn(name: String): Boolean {
        val value = name.lowercase().replace("_", "")
        return listOf("occurredat", "receivedat", "createdat", "timestamp", "date", "time").any(value::contains)
    }

    private fun isNumericType(type: String): Boolean {
        val value = type.uppercase()
        return value.contains("INT") || value.contains("REAL") || value.contains("NUM")
    }

    private fun q(identifier: String): String = "\"" + identifier.replace("\"", "\"\"") + "\""
}
