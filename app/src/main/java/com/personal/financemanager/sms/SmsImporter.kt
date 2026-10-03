package com.personal.financemanager.sms

import android.content.Context
import android.net.Uri
import com.personal.financemanager.data.SmsIngestResult
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason
import com.personal.financemanager.sync.SyncScheduler

object SmsImporter {
    data class Result(
        val scanned: Int,
        val imported: Int,
        val duplicates: Int,
        val contextMessages: Int,
        val ignoredByRuleOrSafety: Int,
        val unrecognizedFinancial: Int,
        val skippedNonFinancial: Int,
        val rejectionReasons: Map<SmsProcessingReason, Int>
    ) {
        val notImported: Int get() = scanned - imported
    }

    suspend fun importInbox(
        context: Context,
        daysBack: Int = 30,
        maxMessages: Int = 20_000
    ): Result {
        val repo = TransactionRepository(context)
        val uri = Uri.parse("content://sms/inbox")
        val projection = arrayOf("address", "body", "date", "date_sent")
        val since = System.currentTimeMillis() - daysBack.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        var scanned = 0
        var imported = 0
        var duplicates = 0
        var contexts = 0
        var ignored = 0
        var unrecognized = 0
        var nonFinancial = 0
        val reasons = linkedMapOf<SmsProcessingReason, Int>()

        context.contentResolver.query(
            uri,
            projection,
            "date >= ?",
            arrayOf(since.toString()),
            "date DESC"
        )?.use { cursor ->
            val addressIndex = cursor.getColumnIndexOrThrow("address")
            val bodyIndex = cursor.getColumnIndexOrThrow("body")
            val dateIndex = cursor.getColumnIndexOrThrow("date")
            val sentIndex = cursor.getColumnIndex("date_sent")
            while (cursor.moveToNext() && scanned < maxMessages) {
                scanned++
                val sender = cursor.getString(addressIndex).orEmpty()
                val body = cursor.getString(bodyIndex).orEmpty()
                val date = cursor.getLong(dateIndex)
                val sent = if (sentIndex >= 0 && !cursor.isNull(sentIndex)) cursor.getLong(sentIndex) else null
                when (
                    val result = repo.ingestSmsDetailed(
                        sender = sender,
                        body = body,
                        smsTimestamp = SmsIdentity.sentTimestamp(date, sent),
                        receivedAt = date,
                        legacySmsTimestamp = date,
                        source = "SMS_IMPORT",
                        scheduleSync = false
                    )
                ) {
                    is SmsIngestResult.Inserted -> imported++
                    is SmsIngestResult.Duplicate -> duplicates++
                    is SmsIngestResult.ContextHandled -> contexts++
                    is SmsIngestResult.Skipped -> when (result.inspection.outcome) {
                        SmsProcessingOutcome.IGNORED -> ignored++
                        SmsProcessingOutcome.UNRECOGNIZED -> {
                            unrecognized++
                            val reason = result.inspection.reason
                            reasons[reason] = (reasons[reason] ?: 0) + 1
                        }
                        SmsProcessingOutcome.NOT_FINANCIAL -> nonFinancial++
                        SmsProcessingOutcome.TRANSACTION,
                        SmsProcessingOutcome.CONTEXT -> Unit
                    }
                }
            }
        }
        if (imported > 0) SyncScheduler.enqueueNow(context)
        ImportStatsStore.get(context).recordImport(duplicates, imported)
        return Result(
            scanned = scanned,
            imported = imported,
            duplicates = duplicates,
            contextMessages = contexts,
            ignoredByRuleOrSafety = ignored,
            unrecognizedFinancial = unrecognized,
            skippedNonFinancial = nonFinancial,
            rejectionReasons = reasons.toList().sortedByDescending { it.second }.toMap(linkedMapOf())
        )
    }
}
