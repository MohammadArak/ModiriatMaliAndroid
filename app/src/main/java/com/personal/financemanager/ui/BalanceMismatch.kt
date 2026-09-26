package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import kotlin.math.abs

/**
 * A gap between two balance-reporting SMS of the same account that the transactions
 * recorded in between cannot explain. Usually one bank message was missed or not parsed.
 */
data class BalanceMismatch(
    val accountKey: String,
    val bankName: String,
    val accountHint: String?,
    val expectedBalanceToman: Long,
    val reportedBalanceToman: Long,
    val differenceToman: Long,
    val detectedAt: Long
)

object BalanceMismatchDetector {
    private const val LOOKBACK_MS = 60L * 24L * 60L * 60L * 1000L

    /**
     * Walks each account's history in time order and compares every reported balance
     * with the previous one plus the signed amounts in between. Returns at most one
     * (the latest) mismatch per account, newest first.
     */
    fun detect(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BalanceMismatch> {
        val from = nowMillis - LOOKBACK_MS
        return transactions
            .asSequence()
            .filter { it.deletedAt == null && !it.source.startsWith("DEMO") && it.transactionAt >= from }
            .mapNotNull { tx -> key(tx)?.let { it to tx } }
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (key, rows) -> latestMismatch(key, rows) }
            .sortedByDescending { it.detectedAt }
    }

    private fun latestMismatch(key: String, rows: List<TransactionEntity>): BalanceMismatch? {
        val ordered = rows.sortedWith(compareBy<TransactionEntity> { it.transactionAt }.thenBy { it.receivedAt })
        var anchor: Long? = null
        var delta = 0L
        var feeDelta = 0L
        var ambiguous = false
        var found: BalanceMismatch? = null
        for (tx in ordered) {
            when (tx.type) {
                "INCOME" -> delta += toman(tx.amount, tx.amountUnit)
                "EXPENSE" -> {
                    delta -= toman(tx.amount, tx.amountUnit)
                    feeDelta -= tx.feeAmount?.let { toman(it, tx.amountUnit) } ?: 0L
                }
                // Direction of a generic transfer is unknown; the gap cannot be judged.
                else -> ambiguous = true
            }
            val reported = tx.balanceAfter?.let { toman(it, tx.balanceUnit ?: tx.amountUnit) } ?: continue
            val start = anchor
            if (start != null && !ambiguous) {
                val expected = start + delta
                // Some banks fold the fee into the amount, others report it separately.
                val diff = reported - expected
                val diffWithFee = reported - (expected + feeDelta)
                val best = if (abs(diffWithFee) < abs(diff)) diffWithFee else diff
                if (abs(best) > tolerance(reported)) {
                    found = BalanceMismatch(
                        accountKey = key,
                        bankName = tx.bankName?.trim().orEmpty().ifBlank { "بانک" },
                        accountHint = tx.accountHint,
                        expectedBalanceToman = reported - best,
                        reportedBalanceToman = reported,
                        differenceToman = best,
                        detectedAt = tx.transactionAt
                    )
                } else {
                    found = null
                }
            }
            anchor = reported
            delta = 0L
            feeDelta = 0L
            ambiguous = false
        }
        return found
    }

    /** 1,000 toman or 0.5% of the balance, whichever is larger: rounding and small fees stay quiet. */
    private fun tolerance(balance: Long): Long = maxOf(1_000L, abs(balance) / 200L)

    private fun toman(value: Long, unit: String): Long = MoneyFormatter.toToman(value, unit)

    private fun key(tx: TransactionEntity): String? {
        val bank = tx.bankName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val hint = tx.accountHint?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "$bank|$hint"
    }
}
