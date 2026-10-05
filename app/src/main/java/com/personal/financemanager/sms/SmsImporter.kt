package com.personal.financemanager.sms

import android.content.Context
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.SmsIngestResult
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason
import com.personal.financemanager.sync.SyncScheduler
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

class SmsPreviewChangedException : IllegalStateException()

object SmsImporter {
    data class Progress(val scanned: Int, val total: Int, val imported: Int, val duplicates: Int)
    data class Result(val scanned: Int, val imported: Int, val duplicates: Int, val contextMessages: Int,
        val ignoredByRuleOrSafety: Int, val unrecognizedFinancial: Int, val skippedNonFinancial: Int,
        val rejectionReasons: Map<SmsProcessingReason, Int>) { val notImported: Int get() = scanned - imported }

    suspend fun prepare(context: Context, daysBack: Int = 30, maxMessages: Int = 20_000): SmsImportPlan =
        SmsInboxAnalyzer.prepare(context, FinanceDatabase.get(context).smsPatternDao().getEnabled(),
            daysBack, maxMessages, maxSamples = 160)

    /** User confirms this exact bounded selection; changed SMS or patterns require a new preview. */
    suspend fun importPrepared(context: Context, plan: SmsImportPlan,
        onProgress: suspend (Progress) -> Unit = {}): Result {
        val (messages, truncated) = SmsInboxAnalyzer.readInbox(context, plan.since, plan.until, plan.limit)
        val patterns = FinanceDatabase.get(context).smsPatternDao().getEnabled()
        if (!plan.stillMatches(messages, patterns, truncated)) throw SmsPreviewChangedException()
        val repo = TransactionRepository(context)
        var scanned = 0; var imported = 0; var duplicates = 0; var contexts = 0
        var ignored = 0; var unrecognized = 0; var nonFinancial = 0
        val reasons = linkedMapOf<SmsProcessingReason, Int>()
        var startedRow = false
        try {
            onProgress(Progress(0, messages.size, 0, 0))
            for (message in messages) {
                coroutineContext.ensureActive()
                startedRow = true
                when (val result = repo.ingestSmsDetailed(message.sender, message.body, message.timestamp,
                    message.receivedAt, "SMS_IMPORT", false, message.receivedAt, plan.patterns)) {
                    is SmsIngestResult.Inserted -> imported++
                    is SmsIngestResult.Duplicate -> duplicates++
                    is SmsIngestResult.ContextHandled -> contexts++
                    is SmsIngestResult.Skipped -> when (result.inspection.outcome) {
                        SmsProcessingOutcome.IGNORED -> ignored++
                        SmsProcessingOutcome.UNRECOGNIZED -> {
                            unrecognized++
                            reasons[result.inspection.reason] = (reasons[result.inspection.reason] ?: 0) + 1
                        }
                        SmsProcessingOutcome.NOT_FINANCIAL -> nonFinancial++
                        else -> Unit
                    }
                }
                scanned++
                if (scanned % 25 == 0 || scanned == messages.size) onProgress(Progress(scanned, messages.size, imported, duplicates))
            }
        } finally {
            // Stop means stop remaining rows; completed inserts still need their sync and statistics.
            if (startedRow) SyncScheduler.enqueueNow(context)
            ImportStatsStore.get(context).recordImport(duplicates, imported)
        }
        return Result(scanned, imported, duplicates, contexts, ignored, unrecognized, nonFinancial,
            reasons.toList().sortedByDescending { it.second }.toMap())
    }
}
