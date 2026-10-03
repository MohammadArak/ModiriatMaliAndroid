package com.personal.financemanager.sms

import android.content.Context
import android.net.Uri
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.parser.SmsProcessingInspection
import com.personal.financemanager.parser.SmsProcessingInspector
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason

data class SmsInboxSample(
    val sender: String,
    val body: String,
    val timestamp: Long,
    val inspection: SmsProcessingInspection,
    val alreadyImported: Boolean
)

data class SmsInboxReport(
    val scanned: Int,
    val financialCandidates: Int,
    val recognizedTransactions: Int,
    val duplicateTransactions: Int,
    val contextMessages: Int,
    val ignoredMessages: Int,
    val unrecognizedMessages: Int,
    val skippedNonFinancial: Int,
    val reasonCounts: Map<SmsProcessingReason, Int>,
    val samples: List<SmsInboxSample>,
    val daysBack: Int,
    val truncated: Boolean
)

object SmsInboxAnalyzer {
    suspend fun analyze(
        context: Context,
        patterns: List<SmsPatternEntity>,
        daysBack: Int = 30,
        maxMessages: Int = 20_000,
        maxSamples: Int = 160
    ): SmsInboxReport {
        val safeDays = daysBack.coerceIn(1, 365)
        val safeLimit = maxMessages.coerceIn(1, 100_000)
        val since = System.currentTimeMillis() - safeDays * 24L * 60L * 60L * 1000L
        val knownKeys = FinanceDatabase.get(context)
            .transactionDao()
            .getDedupeKeys()
            .toHashSet()
        val enabledPatterns = patterns.filter { it.enabled }
        val samples = ArrayList<SmsInboxSample>(maxSamples.coerceAtLeast(0))
        val reasons = linkedMapOf<SmsProcessingReason, Int>()
        var scanned = 0
        var financialCandidates = 0
        var recognized = 0
        var duplicates = 0
        var contexts = 0
        var ignored = 0
        var unrecognized = 0
        var skipped = 0
        var hitLimit = false

        context.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("address", "body", "date", "date_sent"),
            "date >= ?",
            arrayOf(since.toString()),
            "date DESC"
        )?.use { cursor ->
            val addressIndex = cursor.getColumnIndexOrThrow("address")
            val bodyIndex = cursor.getColumnIndexOrThrow("body")
            val dateIndex = cursor.getColumnIndexOrThrow("date")
            val sentIndex = cursor.getColumnIndex("date_sent")
            while (cursor.moveToNext()) {
                if (scanned >= safeLimit) {
                    hitLimit = true
                    break
                }
                scanned++
                val sender = cursor.getString(addressIndex).orEmpty()
                val body = cursor.getString(bodyIndex).orEmpty()
                val received = cursor.getLong(dateIndex)
                val sent = if (sentIndex >= 0 && !cursor.isNull(sentIndex)) cursor.getLong(sentIndex) else null
                val timestamp = SmsIdentity.sentTimestamp(received, sent)
                val inspection = SmsProcessingInspector.inspect(sender, body, enabledPatterns)
                val alreadyImported = SmsIdentity.transactionKeys(sender, body, timestamp, received).any { it in knownKeys }

                when (inspection.outcome) {
                    SmsProcessingOutcome.TRANSACTION -> {
                        financialCandidates++
                        recognized++
                        if (alreadyImported) duplicates++
                    }

                    SmsProcessingOutcome.CONTEXT -> {
                        financialCandidates++
                        contexts++
                    }

                    SmsProcessingOutcome.IGNORED -> {
                        financialCandidates++
                        ignored++
                    }

                    SmsProcessingOutcome.UNRECOGNIZED -> {
                        financialCandidates++
                        unrecognized++
                        reasons[inspection.reason] = (reasons[inspection.reason] ?: 0) + 1
                    }

                    SmsProcessingOutcome.NOT_FINANCIAL -> skipped++
                }

                if (inspection.outcome != SmsProcessingOutcome.NOT_FINANCIAL && samples.size < maxSamples) {
                    samples += SmsInboxSample(
                        sender = sender,
                        body = body,
                        timestamp = timestamp,
                        inspection = inspection,
                        alreadyImported = alreadyImported
                    )
                }
            }
        }

        return SmsInboxReport(
            scanned = scanned,
            financialCandidates = financialCandidates,
            recognizedTransactions = recognized,
            duplicateTransactions = duplicates,
            contextMessages = contexts,
            ignoredMessages = ignored,
            unrecognizedMessages = unrecognized,
            skippedNonFinancial = skipped,
            reasonCounts = reasons.toList().sortedByDescending { it.second }.toMap(linkedMapOf()),
            samples = samples,
            daysBack = safeDays,
            truncated = hitLimit
        )
    }
}
