package com.personal.financemanager.export

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.sync.ServerPreferences
import com.personal.financemanager.data.recordSyncDispatchIntent
import com.personal.financemanager.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class PortabilityResult(
    val records: Int,
    val message: String,
)

internal object FinanceDataPortability {
    private const val BACKUP_FORMAT_VERSION = 1
    private const val DATABASE_VERSION = 10

    /** Backups from these versions restore; newer columns missing from old files become null. */
    private val RESTORABLE_DATABASE_VERSIONS = 8..DATABASE_VERSION
    private const val MAX_BACKUP_BYTES = 25L * 1024L * 1024L

    private val tableColumns = linkedMapOf(
        "transactions" to listOf(
            "id", "dedupeKey", "type", "amount", "amountUnit", "balanceAfter", "balanceUnit",
            "bankName", "accountHint", "sender", "rawSms", "transactionAt", "receivedAt", "category",
            "subcategory", "note", "status", "source", "confidence", "syncStatus", "merchantName",
            "counterpartyHint", "contextKind", "contextAmount", "contextAmountUnit", "feeAmount",
            "suggestedCategory", "suggestedReason", "suggestionConfidence", "createdAt", "updatedAt", "deletedAt",
            "tags", "splits"
        ),
        "sms_patterns" to listOf(
            "id", "name", "bankName", "enabled", "priority", "action", "senderContains", "requiredTerms",
            "amountMarker", "balanceMarker", "accountMarker", "amountUnit", "createdAt", "updatedAt"
        ),
        "sms_contexts" to listOf(
            "id", "dedupeKey", "bankName", "kind", "amount", "amountUnit", "merchantName", "counterpartyHint",
            "sender", "rawSms", "smsTimestamp", "matchedTransactionId", "createdAt"
        ),
        "learning_rules" to listOf(
            "id", "matchType", "matchValue", "displayValue", "category", "reason", "confirmations", "corrections",
            "confidence", "createdAt", "updatedAt", "deletedAt"
        ),
        "budgets" to listOf("category", "monthlyLimitToman", "enabled", "createdAt", "updatedAt", "deletedAt"),
        "wealth_items" to listOf(
            "id", "kind", "title", "category", "amountToman", "note", "includeInNetWorth", "createdAt", "updatedAt", "deletedAt"
        ),
        "financial_goals" to listOf(
            "id", "title", "category", "targetAmountToman", "targetDateAt", "priority", "status", "createdAt", "updatedAt", "deletedAt"
        ),
        "goal_movements" to listOf(
            "id", "goalId", "amountToman", "note", "occurredAt", "createdAt", "updatedAt", "deletedAt"
        )
    )

    suspend fun exportEncryptedBackup(context: Context, uri: Uri, passphrase: CharArray): PortabilityResult =
        withContext(Dispatchers.IO) {
            val db = FinanceDatabase.get(context)
            val payload = db.withTransaction { buildBackupPayload(db) }
            val encrypted = BackupCrypto.encrypt(payload.toString(), passphrase)
            context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                OutputStreamWriter(stream, StandardCharsets.UTF_8).use { it.write(encrypted) }
            } ?: error("فایل برای نوشتن باز نشد")
            val records = tableColumns.keys.sumOf { payload.getJSONArray(it).length() }
            PortabilityResult(records, "پشتیبان رمزگذاری‌شده با $records رکورد ذخیره شد")
        }

    suspend fun restoreEncryptedBackup(context: Context, uri: Uri, passphrase: CharArray): PortabilityResult =
        withContext(Dispatchers.IO) {
            val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            require(size < 0L || size <= MAX_BACKUP_BYTES) { "فایل پشتیبان بیش از حد بزرگ است" }
            val envelope = context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { it.readTextLimited(MAX_BACKUP_BYTES) }
            } ?: error("فایل برای خواندن باز نشد")
            val payload = JSONObject(BackupCrypto.decrypt(envelope, passphrase))
            validatePayload(payload)
            val db = FinanceDatabase.get(context)
            val serverPreferences = ServerPreferences(context)
            val restored = db.withTransaction {
                val count = restorePayload(db, payload)
                // Invalidate inside the restore transaction: an in-flight sync
                // response must never overwrite the newly restored financial data.
                com.personal.financemanager.sync.SyncStateStore.invalidate(db.openHelper.writableDatabase)
                db.recordSyncDispatchIntent()
                if (serverPreferences.snapshot().configured) serverPreferences.resetCursor()
                count
            }
            if (serverPreferences.snapshot().configured) {
                SyncScheduler.enqueueNow(context)
            }
            PortabilityResult(restored, "$restored رکورد با موفقیت بازیابی شد")
        }

    suspend fun exportTransactionsCsv(context: Context, uri: Uri): PortabilityResult = withContext(Dispatchers.IO) {
        val db = FinanceDatabase.get(context)
        var count = 0
        context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            OutputStreamWriter(stream, StandardCharsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write("شناسه,تاریخ,نوع,مبلغ,واحد,بانک,حساب,دسته,زیرگروه,پذیرنده,طرف مقابل,توضیح,وضعیت,برچسب‌ها\r\n")
                val cursor = db.openHelper.readableDatabase.query(
                    "SELECT id, transactionAt, type, amount, amountUnit, bankName, accountHint, category, subcategory, merchantName, counterpartyHint, note, status, tags FROM transactions WHERE deletedAt IS NULL ORDER BY transactionAt DESC"
                )
                cursor.use {
                    val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                    val zone = ZoneId.systemDefault()
                    while (it.moveToNext()) {
                        val values = (0 until it.columnCount).map { index ->
                            when {
                                index == 1 && !it.isNull(index) ->
                                    Instant.ofEpochMilli(it.getLong(index)).atZone(zone).format(dateFormatter)
                                index == 2 -> transactionTypeLabel(it.valueAsString(index))
                                index == 4 -> amountUnitLabel(it.valueAsString(index))
                                index == 12 -> transactionStatusLabel(it.valueAsString(index))
                                else -> it.valueAsString(index)
                            }
                        }
                        writer.write(values.joinToString(",") { value -> csvEscape(value) })
                        writer.write("\r\n")
                        count++
                    }
                }
            }
        } ?: error("فایل CSV برای نوشتن باز نشد")
        PortabilityResult(count, "خروجی CSV شامل $count تراکنش ذخیره شد")
    }

    private fun buildBackupPayload(database: FinanceDatabase): JSONObject {
        val root = JSONObject()
            .put("format", "modiriatmali-data")
            .put("formatVersion", BACKUP_FORMAT_VERSION)
            .put("databaseVersion", DATABASE_VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("privacy", JSONObject().put("rawSmsIncluded", false).put("apiKeysIncluded", false))
        val readable = database.openHelper.readableDatabase
        tableColumns.forEach { (table, columns) ->
            val rows = JSONArray()
            readable.query("SELECT ${columns.joinToString(",")} FROM $table").use { cursor ->
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    columns.forEachIndexed { index, column ->
                        if (column == "rawSms") {
                            row.put(column, "")
                        } else {
                            row.putCursorValue(column, cursor, index)
                        }
                    }
                    if (table == "transactions") row.put("syncStatus", "PENDING")
                    rows.put(row)
                }
            }
            root.put(table, rows)
        }
        return root
    }

    private fun validatePayload(payload: JSONObject) {
        require(payload.optString("format") == "modiriatmali-data") { "این فایل متعلق به پشتیبان مدیریت مالی نیست" }
        require(payload.optInt("formatVersion") == BACKUP_FORMAT_VERSION) { "نسخه فرمت پشتیبان پشتیبانی نمی‌شود" }
        require(payload.optInt("databaseVersion") in RESTORABLE_DATABASE_VERSIONS) { "نسخه دیتابیس پشتیبان با این نسخه برنامه سازگار نیست" }
        tableColumns.forEach { (table, _) -> require(payload.optJSONArray(table) != null) { "جدول $table در فایل پشتیبان وجود ندارد" } }
    }

    private fun restorePayload(database: FinanceDatabase, payload: JSONObject): Int {
        val writable = database.openHelper.writableDatabase
        listOf(
            "duplicate_delete_undo", "unknown_sms_reviews",
            "goal_movements", "financial_goals", "wealth_items", "budgets", "learning_rules",
            "sms_contexts", "sms_patterns", "transactions"
        ).forEach { writable.execSQL("DELETE FROM $it") }

        var total = 0
        tableColumns.forEach { (table, columns) ->
            val rows = payload.getJSONArray(table)
            for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                val values = ContentValues()
                columns.forEach { column ->
                    if (!row.has(column) || row.isNull(column)) {
                        values.putNull(column)
                    } else {
                        when (val value = row.get(column)) {
                            is Int -> values.put(column, value)
                            is Long -> values.put(column, value)
                            is Double -> values.put(column, value)
                            is Boolean -> values.put(column, if (value) 1 else 0)
                            else -> values.put(column, value.toString())
                        }
                    }
                }
                if (table == "transactions") {
                    values.put("rawSms", "")
                    values.put("syncStatus", "PENDING")
                }
                if (table == "sms_contexts") values.put("rawSms", "")
                val inserted = writable.insert(table, SQLiteDatabase.CONFLICT_REPLACE, values)
                check(inserted != -1L) { "بازیابی جدول $table ناموفق بود" }
                total++
            }
        }
        return total
    }

    private fun JSONObject.putCursorValue(name: String, cursor: Cursor, index: Int) {
        when (cursor.getType(index)) {
            Cursor.FIELD_TYPE_NULL -> put(name, JSONObject.NULL)
            Cursor.FIELD_TYPE_INTEGER -> put(name, cursor.getLong(index))
            Cursor.FIELD_TYPE_FLOAT -> put(name, cursor.getDouble(index))
            Cursor.FIELD_TYPE_BLOB -> put(name, android.util.Base64.encodeToString(cursor.getBlob(index), android.util.Base64.NO_WRAP))
            else -> put(name, cursor.getString(index))
        }
    }

    private fun Cursor.valueAsString(index: Int): String = if (isNull(index)) "" else getString(index)

    private fun csvEscape(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun transactionTypeLabel(value: String): String = when (value) {
        "EXPENSE" -> "هزینه"
        "INCOME" -> "درآمد"
        "TRANSFER" -> "انتقال"
        else -> value
    }

    private fun amountUnitLabel(value: String): String = when (value) {
        "RIAL" -> "ریال"
        "TOMAN" -> "تومان"
        "UNKNOWN" -> "نامشخص"
        else -> value
    }

    private fun transactionStatusLabel(value: String): String = when (value) {
        "CONFIRMED" -> "تأییدشده"
        "PENDING" -> "نیازمند بررسی"
        else -> value
    }

    private fun BufferedReader.readTextLimited(limitBytes: Long): String {
        val out = StringBuilder()
        val buffer = CharArray(8192)
        var approximateBytes = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            approximateBytes += read.toLong()
            require(approximateBytes <= limitBytes) { "فایل پشتیبان بیش از حد بزرگ است" }
            out.append(buffer, 0, read)
        }
        return out.toString()
    }
}
