package com.personal.financemanager.ui

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitAnalyticsTest {
    private val now = System.currentTimeMillis()

    private fun tx(id: String, amountToman: Long, category: String, splits: String? = null) = TransactionEntity(
        id = id, dedupeKey = id, type = "EXPENSE", amount = amountToman, amountUnit = "TOMAN", balanceAfter = null,
        balanceUnit = null, bankName = "ملت", accountHint = "1", sender = "S", rawSms = "", transactionAt = now,
        receivedAt = now, category = category, subcategory = null, note = null, status = "CONFIRMED", source = "SMS",
        confidence = 1.0, syncStatus = "SYNCED", merchantName = "هایپر نمونه", counterpartyHint = null, contextKind = null,
        contextAmount = null, contextAmountUnit = null, feeAmount = null, suggestedCategory = null, suggestedReason = null,
        suggestionConfidence = null, createdAt = now, updatedAt = now, deletedAt = null, splits = splits
    )

    @Test
    fun splitAmountsCountTowardTheirOwnCategoriesAndBudgets() {
        val snapshot = FinanceAnalytics.build(
            transactions = listOf(tx("a", 1_000_000, "خانه", splits = "خوراک|300000")),
            budgets = listOf(BudgetEntity("خوراک", 1_000_000, true, now, now, null))
        )
        val byName = snapshot.categories.associate { it.name to it.amountToman }
        assertEquals(700_000L, byName["خانه"])
        assertEquals(300_000L, byName["خوراک"])
        assertEquals(1_000_000L, snapshot.expenseToman)
        assertEquals(300_000L, snapshot.budgets.single { it.category == "خوراک" }.spentToman)
    }
}
