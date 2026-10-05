package com.personal.financemanager.sms

import android.content.Context
import android.net.Uri
import android.database.Cursor
import android.os.CancellationSignal
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.SmsPatternEntity
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.coroutineContext

object SmsInboxAnalyzer {
    internal suspend fun readInbox(context: Context, since: Long, until: Long, limit: Int): Pair<List<InboxSms>, Boolean> {
        val messages = ArrayList<InboxSms>()
        var truncated = false
        val cursor = suspendCancellableCoroutine<Cursor?> { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                val result = context.contentResolver.query(Uri.parse("content://sms/inbox"),
                    arrayOf("_id", "address", "body", "date", "date_sent"), "date >= ? AND date <= ?",
                    arrayOf(since.toString(), until.toString()), "date DESC, _id DESC", signal)
                continuation.resume(result) { _, abandoned, _ -> abandoned?.close() }
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        } ?: error("صندوق پیامک در دسترس نیست")
        cursor.use {
            val idIndex = it.getColumnIndexOrThrow("_id")
            val addressIndex = it.getColumnIndexOrThrow("address")
            val bodyIndex = it.getColumnIndexOrThrow("body")
            val dateIndex = it.getColumnIndexOrThrow("date")
            val sentIndex = it.getColumnIndex("date_sent")
            while (it.moveToNext()) {
                coroutineContext.ensureActive()
                if (messages.size >= limit) { truncated = true; break }
                messages += InboxSms(it.getLong(idIndex), it.getString(addressIndex).orEmpty(),
                    it.getString(bodyIndex).orEmpty(), it.getLong(dateIndex),
                    if (sentIndex >= 0 && !it.isNull(sentIndex)) it.getLong(sentIndex) else null)
            }
        }
        return messages to truncated
    }

    suspend fun prepare(context: Context, patterns: List<SmsPatternEntity>, daysBack: Int = 30,
        maxMessages: Int = 20_000, maxSamples: Int = 160): SmsImportPlan {
        val days = daysBack.coerceIn(1, 365)
        val limit = maxMessages.coerceIn(1, 100_000)
        val until = System.currentTimeMillis()
        val since = until - days * 86_400_000L
        val (messages, truncated) = readInbox(context, since, until, limit)
        val snapshot = patterns.filter { it.enabled }.toList()
        val known = FinanceDatabase.get(context).transactionDao().getDedupeKeys().toHashSet()
        val report = SmsImportPreview.report(messages, snapshot, known, days, truncated, maxSamples) {
            coroutineContext.ensureActive()
        }
        return SmsImportPlan(messages, snapshot, report, since, until, limit)
    }

    suspend fun analyze(context: Context, patterns: List<SmsPatternEntity>, daysBack: Int = 30,
        maxMessages: Int = 20_000, maxSamples: Int = 160): SmsInboxReport =
        prepare(context, patterns, daysBack, maxMessages, maxSamples).report
}
