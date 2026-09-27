package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.parser.BankSmsContextParser
import com.personal.financemanager.parser.SmartTransactionClassifier
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * One instalment plan inferred from payments: same payee, near-identical amount.
 * [totalCount] is what the user told us; without it only the paid side is known.
 */
internal data class InstallmentSeries(
    val id: String,
    val title: String,
    val amountToman: Long,
    val paidCount: Int,
    val paidToman: Long,
    val firstPaidAt: Long,
    val lastPaidAt: Long,
    val intervalDays: Int,
    val nextDueAt: Long,
    val totalCount: Int?,
    val transactionIds: List<String>
) {
    val remainingCount: Int? get() = totalCount?.let { (it - paidCount).coerceAtLeast(0) }
    val remainingToman: Long? get() = remainingCount?.let { it * amountToman }
    val finished: Boolean get() = remainingCount == 0

    fun daysUntilDue(nowMillis: Long): Long = Math.floorDiv(nextDueAt - nowMillis, DAY_MS)
    fun overdue(nowMillis: Long): Boolean = !finished && nowMillis > nextDueAt + GRACE_DAYS * DAY_MS

    companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val GRACE_DAYS = 3L
    }
}

internal object InstallmentTracker {
    private const val DEFAULT_INTERVAL_DAYS = 30
    private const val AMOUNT_TOLERANCE = 0.03
    private const val SUGGESTION_MIN_CONFIDENCE = 0.85

    /**
     * Builds instalment series from expenses the user confirmed as instalments, bank loan
     * repayments, and confidently suggested instalments still waiting for review.
     */
    fun build(
        transactions: List<TransactionEntity>,
        totals: Map<String, Int> = emptyMap()
    ): List<InstallmentSeries> {
        val payments = transactions.filter(::isInstallment)
        return payments
            .groupBy(::payeeKey)
            .flatMap { (payee, rows) -> clusterByAmount(rows).map { cluster -> toSeries(payee, cluster, totals) } }
            .sortedWith(compareBy<InstallmentSeries> { it.finished }.thenBy { it.nextDueAt })
    }

    fun isInstallment(tx: TransactionEntity): Boolean {
        if (tx.deletedAt != null || tx.type != "EXPENSE") return false
        if (tx.contextKind == BankSmsContextParser.KIND_LOAN_REPAYMENT) return true
        if (tx.category == SmartTransactionClassifier.CATEGORY_INSTALLMENTS) return true
        return tx.status == "PENDING" &&
            tx.suggestedCategory == SmartTransactionClassifier.CATEGORY_INSTALLMENTS &&
            (tx.suggestionConfidence ?: 0.0) >= SUGGESTION_MIN_CONFIDENCE
    }

    private fun payeeKey(tx: TransactionEntity): String {
        val merchant = SmartTransactionClassifier.normalizeMerchant(tx.merchantName)
        if (merchant.isNotEmpty()) return "M:$merchant"
        val counterparty = SmartTransactionClassifier.normalizeMerchant(tx.counterpartyHint)
        if (counterparty.isNotEmpty()) return "C:$counterparty"
        return "A:${tx.bankName.orEmpty()}|${tx.accountHint.orEmpty()}"
    }

    /** Payments to one payee split into plans by amount (two Snapp Pay plans, for example). */
    private fun clusterByAmount(rows: List<TransactionEntity>): List<List<TransactionEntity>> {
        val clusters = mutableListOf<MutableList<TransactionEntity>>()
        rows.sortedBy(::amountToman).forEach { tx ->
            val amount = amountToman(tx)
            val cluster = clusters.lastOrNull()?.takeIf { current ->
                val reference = current.map(::amountToman).average()
                abs(amount - reference) <= reference * AMOUNT_TOLERANCE
            }
            if (cluster != null) cluster += tx else clusters += mutableListOf(tx)
        }
        return clusters
    }

    private fun toSeries(payee: String, rows: List<TransactionEntity>, totals: Map<String, Int>): InstallmentSeries {
        val ordered = rows.sortedBy { it.transactionAt }
        val amount = ordered.map(::amountToman).average().roundToLong()
        val gaps = ordered.zipWithNext { a, b -> ((b.transactionAt - a.transactionAt) / InstallmentSeries.DAY_MS).toInt() }
            .filter { it >= 7 }
        val interval = gaps.sorted().let { if (it.isEmpty()) DEFAULT_INTERVAL_DAYS else it[(it.size - 1) / 2] }
        val id = seriesId(payee, amount)
        return InstallmentSeries(
            id = id,
            title = title(ordered.last()),
            amountToman = amount,
            paidCount = ordered.size,
            paidToman = ordered.sumOf(::amountToman),
            firstPaidAt = ordered.first().transactionAt,
            lastPaidAt = ordered.last().transactionAt,
            intervalDays = interval,
            nextDueAt = ordered.last().transactionAt + interval * InstallmentSeries.DAY_MS,
            totalCount = totals[id],
            transactionIds = ordered.map { it.id }
        )
    }

    /** Stable across launches: payee plus the amount rounded to thousands of toman. */
    fun seriesId(payee: String, amountToman: Long): String = "$payee#${(amountToman + 500) / 1_000}"

    private fun title(tx: TransactionEntity): String =
        tx.merchantName?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.counterpartyHint?.trim()?.takeIf { it.isNotEmpty() }?.let { "قسط وام · $it" }
            ?: listOfNotNull(tx.bankName, tx.accountHint).joinToString(" ").ifBlank { "قسط" }

    private fun amountToman(tx: TransactionEntity): Long = MoneyFormatter.toToman(tx.amount, tx.amountUnit)
}
