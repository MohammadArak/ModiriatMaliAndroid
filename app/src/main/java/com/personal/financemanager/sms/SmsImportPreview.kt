package com.personal.financemanager.sms

import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.parser.SmsProcessingInspection
import com.personal.financemanager.parser.SmsProcessingInspector
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason

data class SmsInboxSample(val sender: String, val body: String, val timestamp: Long,
    val inspection: SmsProcessingInspection, val alreadyImported: Boolean, val inboxId: Long? = null)

data class SmsInboxReport(
    val scanned: Int, val financialCandidates: Int, val recognizedTransactions: Int,
    val duplicateTransactions: Int, val contextMessages: Int, val ignoredMessages: Int,
    val unrecognizedMessages: Int, val skippedNonFinancial: Int,
    val reasonCounts: Map<SmsProcessingReason, Int>, val samples: List<SmsInboxSample>,
    val daysBack: Int, val truncated: Boolean
) { val newTransactions: Int get() = recognizedTransactions - duplicateTransactions }

/** Temporary inbox snapshot. Raw bodies stay in memory and are never saved as preview state. */
data class InboxSms(val id: Long, val sender: String, val body: String, val receivedAt: Long, val sentAt: Long?) {
    val timestamp: Long get() = SmsIdentity.sentTimestamp(receivedAt, sentAt)
}

data class SmsImportPlan(
    val messages: List<InboxSms>, val patterns: List<SmsPatternEntity>, val report: SmsInboxReport,
    val since: Long, val until: Long, val limit: Int
) {
    fun stillMatches(messages: List<InboxSms>, patterns: List<SmsPatternEntity>, truncated: Boolean): Boolean =
        this.messages == messages && this.patterns == patterns && report.truncated == truncated
}

object SmsImportPreview {
    /** Includes legacy identities, tombstones, and repeated entries within the same inbox batch. */
    suspend fun report(
        messages: List<InboxSms>, patterns: List<SmsPatternEntity>, knownKeys: Set<String>,
        daysBack: Int, truncated: Boolean, maxSamples: Int = 160, checkpoint: suspend () -> Unit = {}
    ): SmsInboxReport {
        val known = knownKeys.toMutableSet()
        val samples = ArrayList<SmsInboxSample>()
        val counts = mutableMapOf<SmsProcessingOutcome, Int>()
        val reasons = linkedMapOf<SmsProcessingReason, Int>()
        var duplicates = 0
        for (message in messages) {
            checkpoint()
            val inspection = SmsProcessingInspector.inspect(message.sender, message.body, patterns)
            counts[inspection.outcome] = (counts[inspection.outcome] ?: 0) + 1
            val keys = SmsIdentity.transactionKeys(message.sender, message.body, message.timestamp, message.receivedAt)
            val alreadyImported = keys.any { it in known }
            if (inspection.outcome == SmsProcessingOutcome.TRANSACTION) {
                if (alreadyImported) duplicates++ else known.add(keys.first())
            }
            if (inspection.outcome == SmsProcessingOutcome.UNRECOGNIZED) {
                reasons[inspection.reason] = (reasons[inspection.reason] ?: 0) + 1
            }
            if (inspection.outcome != SmsProcessingOutcome.NOT_FINANCIAL && maxSamples > 0) {
                val sample = SmsInboxSample(message.sender, message.body, message.timestamp, inspection, alreadyImported, message.id)
                if (samples.size < maxSamples) samples += sample
                else if (inspection.outcome == SmsProcessingOutcome.UNRECOGNIZED) {
                    val replace = samples.indexOfFirst { it.inspection.outcome != SmsProcessingOutcome.UNRECOGNIZED }
                    if (replace >= 0) samples[replace] = sample
                }
            }
        }
        fun count(outcome: SmsProcessingOutcome) = counts[outcome] ?: 0
        return SmsInboxReport(messages.size, messages.size - count(SmsProcessingOutcome.NOT_FINANCIAL),
            count(SmsProcessingOutcome.TRANSACTION), duplicates, count(SmsProcessingOutcome.CONTEXT),
            count(SmsProcessingOutcome.IGNORED), count(SmsProcessingOutcome.UNRECOGNIZED),
            count(SmsProcessingOutcome.NOT_FINANCIAL), reasons.toList().sortedByDescending { it.second }.toMap(),
            samples, daysBack, truncated)
    }
}
