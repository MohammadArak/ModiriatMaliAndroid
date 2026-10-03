package com.personal.financemanager.data

import com.personal.financemanager.util.Hashing

enum class DuplicateEvidence { SENT_RECEIVED_TIME, SAME_MESSAGE, SAME_BALANCE }

data class DuplicateCandidate(
    val first: TransactionEntity,
    val second: TransactionEntity,
    val evidence: DuplicateEvidence
) {
    // Local decision expires whenever either record changes. No SMS or amount is stored in prefs.
    val decisionKey: String get() = Hashing.sha256(listOf(first, second).sortedBy { it.id }
        .joinToString("\n") { it.copy(syncStatus = "").toString() })
}

data class DuplicateReviewReport(val candidates: List<DuplicateCandidate>, val truncated: Boolean)

/** Suggestions only: a similar amount never authorizes a merge or deletion. */
object DuplicateTransactions {
    private const val WINDOW_MS = 120_000L
    private fun normalized(value: String?) = value.orEmpty().trim().lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').map { char ->
            when (char) {
                in '۰'..'۹' -> '0' + (char - '۰')
                in '٠'..'٩' -> '0' + (char - '٠')
                else -> char
            }
        }.joinToString("").replace(Regex("\\s+"), " ")

    private fun key(row: TransactionEntity): List<Any>? {
        if (row.deletedAt != null || row.source !in setOf("SMS", "SMS_IMPORT") || row.amount <= 0 ||
            row.amountUnit !in setOf("RIAL", "TOMAN") || row.transactionAt <= 0 || row.receivedAt <= 0) return null
        val bank = normalized(row.bankName); val account = normalized(row.accountHint); val sender = normalized(row.sender)
        if (bank.isEmpty() || account.isEmpty() || sender.isEmpty()) return null
        return listOf(row.type, row.amount, row.amountUnit, bank, account, sender)
    }

    fun evidence(first: TransactionEntity, second: TransactionEntity): DuplicateEvidence? {
        val identity = key(first) ?: return null
        if (first.id == second.id || first.dedupeKey == second.dedupeKey || identity != key(second)) return null
        val delta = kotlin.math.abs(first.transactionAt - second.transactionAt)
        if (delta > WINDOW_MS) return null
        val sameMessage = first.rawSms.isNotBlank() && normalized(first.rawSms) == normalized(second.rawSms)
        val sameBalance = first.balanceAfter != null && first.balanceAfter == second.balanceAfter &&
            first.balanceUnit in setOf("RIAL", "TOMAN") && first.balanceUnit == second.balanceUnit
        val legacyTime = first.receivedAt == second.receivedAt && first.transactionAt != second.transactionAt &&
            (first.transactionAt == first.receivedAt || second.transactionAt == second.receivedAt)
        return when {
            legacyTime -> DuplicateEvidence.SENT_RECEIVED_TIME
            sameMessage -> DuplicateEvidence.SAME_MESSAGE
            sameBalance -> DuplicateEvidence.SAME_BALANCE
            else -> null
        }
    }

    fun review(rows: List<TransactionEntity>, keptBoth: Set<String> = emptySet(), maxCandidates: Int = 200): DuplicateReviewReport {
        val candidates = ArrayList<DuplicateCandidate>()
        var comparisons = 0
        // Bound work even for a malformed or very dense history; the UI explicitly reports truncation.
        for (group in rows.mapNotNull { row -> key(row)?.let { it to row } }.groupBy({ it.first }, { it.second }).values) {
            val sorted = group.sortedWith(compareBy<TransactionEntity> { it.transactionAt }.thenBy { it.id })
            for (index in sorted.indices) {
                for (other in index + 1 until sorted.size) {
                    if (sorted[other].transactionAt - sorted[index].transactionAt > WINDOW_MS) break
                    if (++comparisons > 100_000) return DuplicateReviewReport(candidates, true)
                    val evidence = evidence(sorted[index], sorted[other]) ?: continue
                    val candidate = DuplicateCandidate(sorted[index], sorted[other], evidence)
                    if (candidate.decisionKey in keptBoth) continue
                    if (candidates.size >= maxCandidates.coerceAtLeast(1)) return DuplicateReviewReport(candidates, true)
                    candidates += candidate
                }
            }
        }
        return DuplicateReviewReport(candidates.sortedByDescending { maxOf(it.first.transactionAt, it.second.transactionAt) }, false)
    }
}

data class DuplicateDeleteReceipt(val removedAfter: TransactionEntity)
sealed interface DuplicateDeleteResult {
    data class Deleted(val receipt: DuplicateDeleteReceipt) : DuplicateDeleteResult
    data object Changed : DuplicateDeleteResult
    data object Linked : DuplicateDeleteResult
}
