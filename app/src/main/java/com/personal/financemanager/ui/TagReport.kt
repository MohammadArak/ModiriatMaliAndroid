package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransactionTags

/** Totals for one tag across all time, e.g. what a trip cost in the end. */
internal data class TagSummary(
    val tag: String,
    val expenseToman: Long,
    val incomeToman: Long,
    val transactionCount: Int,
    val firstAt: Long,
    val lastAt: Long,
    /** Biggest expense categories inside this tag, largest first. */
    val topCategories: List<Pair<String, Long>>
)

internal object TagReport {
    fun build(transactions: List<TransactionEntity>): List<TagSummary> =
        transactions.asSequence()
            .filter { it.deletedAt == null && !isTransferTransaction(it) }
            .flatMap { tx -> TransactionTags.parse(tx.tags).asSequence().map { it to tx } }
            .groupBy({ it.first }, { it.second })
            .map { (tag, rows) -> summarize(tag, rows) }
            .sortedWith(compareByDescending<TagSummary> { it.lastAt }.thenByDescending { it.expenseToman })

    private fun summarize(tag: String, rows: List<TransactionEntity>): TagSummary {
        val expenses = rows.filter { it.type == "EXPENSE" }
        val categories = expenses
            .flatMap { tx ->
                val main = tx.category ?: tx.suggestedCategory ?: "بدون دسته"
                com.personal.financemanager.data.TransactionSplits.allocate(
                    MoneyFormatter.toToman(tx.amount, tx.amountUnit),
                    main,
                    com.personal.financemanager.data.TransactionSplits.parse(tx.splits)
                )
            }
            .groupBy({ it.first }, { it.second })
            .map { (category, parts) -> category to parts.sum() }
            .sortedByDescending { it.second }
        return TagSummary(
            tag = tag,
            expenseToman = expenses.sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) },
            incomeToman = rows.filter(::countsAsIncome).sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) },
            transactionCount = rows.size,
            firstAt = rows.minOf { it.transactionAt },
            lastAt = rows.maxOf { it.transactionAt },
            topCategories = categories.take(3)
        )
    }
}
