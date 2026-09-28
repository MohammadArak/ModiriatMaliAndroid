package com.personal.financemanager.data

import com.personal.financemanager.parser.SmartTransactionClassifier
import com.personal.financemanager.parser.SmartTransactionSuggestion
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

/**
 * Suggests a category from the user's own confirmed history, on the device.
 *
 * Every confirmed transaction that resembles the new one votes for its category. The
 * vote weight combines who was paid (merchant, counterparty or, failing that, the same
 * account), how close the amount is, whether it repeats on the same day of the month,
 * and how recent it is. So one merchant can mean two things: a 500k monthly payment to
 * Snapp Pay learns "instalments" while 80k rides stay "transport".
 */
object PersonalCategoryModel {
    /** How far back confirmed history is consulted. */
    const val HISTORY_DAYS = 400L

    private const val SAME_PAYEE = 1.0
    private const val SAME_ACCOUNT_ONLY = 0.35
    private const val AMOUNT_FLOOR = 0.15
    private const val MIN_EVIDENCE = 0.3
    private const val MIN_SHARE = 0.55
    private const val SINGLE_EXAMPLE_CAP = 0.78

    private data class Vote(val category: String, val weight: Double, val closeAmount: Boolean, val recurring: Boolean)

    private fun votes(
        target: TransactionEntity,
        history: List<TransactionEntity>,
        zone: ZoneId
    ): List<Vote> {
        val targetAmount = amountRial(target)
        if (targetAmount <= 0L) return emptyList()
        val targetPayee = payeeKey(target)
        val targetAccount = accountKey(target)
        val targetDay = dayOfMonth(target.transactionAt, zone)

        return history.asSequence()
            .filter { it.id != target.id && it.deletedAt == null && it.status == "CONFIRMED" }
            .filter { it.type == target.type && !it.category.isNullOrBlank() && it.category != TransferCategories.LEGACY }
            .mapNotNull { past ->
                val pastAmount = amountRial(past)
                if (pastAmount <= 0L) return@mapNotNull null
                val amount = amountSimilarity(targetAmount, pastAmount)
                val pastPayee = payeeKey(past)
                val identity = when {
                    targetPayee != null && targetPayee == pastPayee -> SAME_PAYEE
                    // Without a merchant, only a near-identical amount from the same account
                    // is meaningful (rent, a loan instalment, a fixed transfer).
                    targetPayee == null && pastPayee == null && targetAccount != null &&
                        targetAccount == accountKey(past) && amount > 0.9 -> SAME_ACCOUNT_ONLY
                    else -> return@mapNotNull null
                }
                val close = amount > 0.9
                val dayGap = abs(dayOfMonth(past.transactionAt, zone) - targetDay).let { min(it, 31 - it) }
                val monthsApart = abs(target.transactionAt - past.transactionAt) > 20L * DAY_MS
                val recurring = close && monthsApart && dayGap <= 3
                val ageDays = abs(target.transactionAt - past.transactionAt) / DAY_MS
                val recency = if (ageDays > 180) 0.5 else 1.0
                val weight = identity *
                    (AMOUNT_FLOOR + (1 - AMOUNT_FLOOR) * amount) *
                    (if (recurring) 1.5 else 1.0) *
                    recency
                Vote(past.category!!, weight, close, recurring)
            }
            .toList()
    }

    /** Categories the user's history points to, strongest first, with their share of the vote. */
    fun rank(
        target: TransactionEntity,
        history: List<TransactionEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<Pair<String, Double>> {
        val totals = votes(target, history, zone).groupBy { it.category }.mapValues { (_, v) -> v.sumOf { it.weight } }
        val sum = totals.values.sum()
        if (sum <= 0.0) return emptyList()
        return totals.map { it.key to it.value / sum }.sortedByDescending { it.second }
    }

    fun suggest(
        target: TransactionEntity,
        history: List<TransactionEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): SmartTransactionSuggestion? {
        val votes = votes(target, history, zone)
        if (votes.isEmpty()) return null

        val byCategory = votes.groupBy { it.category }
        val totals = byCategory.mapValues { (_, v) -> v.sumOf { it.weight } }
        val (best, bestWeight) = totals.maxBy { it.value }
        val share = bestWeight / totals.values.sum()
        if (bestWeight < MIN_EVIDENCE || share < MIN_SHARE) return null

        val supporting = byCategory.getValue(best)
        // A single example suggests but never reaches one-tap confirmation.
        val cap = if (supporting.size < 2) SINGLE_EXAMPLE_CAP else 0.97
        val confidence = min(cap, 0.55 + 0.43 * share * min(1.0, bestWeight / 2.0))
        return SmartTransactionSuggestion(best, reason(target, supporting, share < 0.8), confidence)
    }

    private fun reason(target: TransactionEntity, votes: List<Vote>, mixed: Boolean): String {
        val name = target.merchantName?.trim()?.takeIf { it.isNotEmpty() }
            ?: target.counterpartyHint?.trim()?.takeIf { it.isNotEmpty() }
        val count = votes.size
        val base = if (name != null) "مثل $count تراکنش تأییدشده قبلی به $name" else "مثل $count تراکنش تأییدشده قبلی از همین حساب"
        val detail = when {
            votes.any { it.recurring } -> "با همین مبلغ، ماهانه"
            votes.any { it.closeAmount } -> "با مبلغ مشابه"
            else -> null
        }
        val suffix = if (mixed) " (این پذیرنده دسته‌های دیگری هم داشته)" else ""
        return listOfNotNull(base, detail).joinToString("، ") + suffix
    }

    /** 1.0 for equal amounts, about 0.64 at ±10%, about 0.17 at ±20%, near 0 beyond. */
    private fun amountSimilarity(a: Long, b: Long): Double {
        val r = abs(ln(a.toDouble() / b.toDouble()))
        return exp(-(r / 0.15) * (r / 0.15))
    }

    private fun payeeKey(tx: TransactionEntity): String? {
        val merchant = SmartTransactionClassifier.normalizeMerchant(tx.merchantName)
        if (merchant.isNotEmpty()) return "M:$merchant"
        val counterparty = SmartTransactionClassifier.normalizeMerchant(tx.counterpartyHint)
        return counterparty.takeIf { it.isNotEmpty() }?.let { "C:$it" }
    }

    private fun accountKey(tx: TransactionEntity): String? {
        val bank = tx.bankName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val hint = tx.accountHint?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "$bank|$hint"
    }

    private fun amountRial(tx: TransactionEntity): Long = when (tx.amountUnit) {
        "RIAL" -> tx.amount
        "TOMAN" -> tx.amount * 10L
        else -> 0L
    }

    private fun dayOfMonth(at: Long, zone: ZoneId): Int = Instant.ofEpochMilli(at).atZone(zone).dayOfMonth

    private const val DAY_MS = 24L * 60L * 60L * 1000L
}
