package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceTransactionsLogicTest {
    private val zone = ZoneId.systemDefault()
    private val now = LocalDate.of(2026, 8, 20)
        .atTime(12, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun searchNormalizesPersianDigitsAndArabicCharacters() {
        val row = transaction(
            id = "search",
            bank = "بانك ملت",
            account = "۶۱۰۴••۱۲۳۴",
            note = "خريد روزانه"
        )

        assertEquals(1, filterTransactions(listOf(row), TransactionFilterState(query = "بانک"), now, zone).rows.size)
        assertEquals(1, filterTransactions(listOf(row), TransactionFilterState(query = "6104"), now, zone).rows.size)
        assertEquals(1, filterTransactions(listOf(row), TransactionFilterState(query = "خرید"), now, zone).rows.size)
    }

    @Test
    fun transferContextIsNotCountedAsExpense() {
        val transfer = transaction(
            id = "transfer",
            type = "EXPENSE",
            amount = 3_000_000L,
            contextKind = "TRANSFER"
        )

        val expenseResult = filterTransactions(
            listOf(transfer),
            TransactionFilterState(type = TransactionTypeFilter.EXPENSE),
            now,
            zone
        )
        val transferResult = filterTransactions(
            listOf(transfer),
            TransactionFilterState(type = TransactionTypeFilter.TRANSFER),
            now,
            zone
        )

        assertTrue(expenseResult.rows.isEmpty())
        assertEquals(listOf("transfer"), transferResult.rows.map { it.id })
        assertEquals(0L, transferResult.expenseToman)
        assertEquals(3_000_000L, transferResult.transferToman)
    }

    @Test
    fun currentMonthFilterUsesPersianCalendarBoundary() {
        val inside = LocalDate.of(2026, 7, 23)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val before = LocalDate.of(2026, 7, 22)
            .atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        val lastDay = LocalDate.of(2026, 8, 22)
            .atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
        val nextMonth = LocalDate.of(2026, 8, 23)
            .atStartOfDay(zone).toInstant().toEpochMilli()

        val result = filterTransactions(
            listOf(
                transaction("inside", at = inside),
                transaction("before", at = before),
                transaction("last", at = lastDay),
                transaction("next", at = nextMonth)
            ),
            TransactionFilterState(date = TransactionDateFilter.CURRENT_PERSIAN_MONTH),
            now,
            zone
        )

        assertEquals(listOf("last", "inside"), result.rows.map { it.id })
    }

    @Test
    fun amountSortAndStatusFiltersComposeCorrectly() {
        val rows = listOf(
            transaction("small", amount = 100_000L, status = "CONFIRMED", at = now - 1_000L),
            transaction("large", amount = 900_000L, status = "CONFIRMED", at = now - 2_000L),
            transaction("pending", amount = 2_000_000L, status = "PENDING", at = now)
        )

        val result = filterTransactions(
            rows,
            TransactionFilterState(
                status = TransactionStatusFilter.CONFIRMED,
                sort = TransactionSort.HIGHEST_AMOUNT
            ),
            now,
            zone
        )

        assertEquals(listOf("large", "small"), result.rows.map { it.id })
    }

    @Test
    fun daySummarySeparatesIncomeExpenseAndTransfer() {
        val date = LocalDate.of(2026, 8, 20)
        val rows = listOf(
            transaction("income", type = "INCOME", amount = 2_000_000L),
            transaction("expense", type = "EXPENSE", amount = 600_000L),
            transaction("transfer", type = "EXPENSE", amount = 500_000L, contextKind = "TRANSFER")
        )

        val summary = transactionDaySummary(date, rows)

        assertEquals(2_000_000L, summary.incomeToman)
        assertEquals(600_000L, summary.expenseToman)
        assertEquals(500_000L, summary.transferToman)
        assertEquals(3, summary.count)
    }

    @Test
    fun daySummaryExcludesUnknownUnitsFromMoneyTotals() {
        val date = LocalDate.of(2026, 8, 20)
        val summary = transactionDaySummary(
            date,
            listOf(transaction("unknown", amount = 9_000_000L, amountUnit = "UNKNOWN"))
        )

        assertEquals(0L, summary.expenseToman)
        assertEquals(1, summary.count)
    }

    @Test
    fun quickConfirmRequiresSuggestionAndKnownUnit() {
        val valid = transaction("valid", status = "PENDING", suggestedCategory = "خوراک")
        val unknown = valid.copy(id = "unknown", amountUnit = "UNKNOWN")
        val lowConfidence = valid.copy(id = "low", suggestionConfidence = 0.72)
        val withoutSuggestion = valid.copy(id = "none", suggestedCategory = null)

        assertTrue(canQuickConfirm(valid))
        assertFalse(canQuickConfirm(unknown))
        assertFalse(canQuickConfirm(lowConfidence))
        assertFalse(canQuickConfirm(withoutSuggestion))
    }

    @Test
    fun activeFilterCountIgnoresSearchButCountsAdvancedChoices() {
        val state = TransactionFilterState(
            query = "ملت",
            type = TransactionTypeFilter.EXPENSE,
            date = TransactionDateFilter.CURRENT_PERSIAN_MONTH,
            bank = "ملت",
            sort = TransactionSort.OLDEST
        )

        assertEquals(4, state.activeFilterCount)
    }

    private fun transaction(
        id: String,
        type: String = "EXPENSE",
        amount: Long = 500_000L,
        amountUnit: String = "TOMAN",
        bank: String? = "ملت",
        account: String? = null,
        note: String? = null,
        status: String = "CONFIRMED",
        at: Long = now,
        contextKind: String? = null,
        suggestedCategory: String? = null
    ) = TransactionEntity(
        id = id,
        dedupeKey = "d-$id",
        type = type,
        amount = amount,
        amountUnit = amountUnit,
        balanceAfter = null,
        balanceUnit = null,
        bankName = bank,
        accountHint = account,
        sender = "BANK",
        rawSms = "sample-$id",
        transactionAt = at,
        receivedAt = at,
        category = if (status != "CONFIRMED") null else if (contextKind == "TRANSFER") "انتقال" else "سایر",
        subcategory = null,
        note = note,
        status = status,
        source = "SMS",
        confidence = 1.0,
        syncStatus = "SYNCED",
        merchantName = null,
        counterpartyHint = null,
        contextKind = contextKind,
        contextAmount = null,
        contextAmountUnit = null,
        feeAmount = null,
        suggestedCategory = suggestedCategory,
        suggestedReason = suggestedCategory?.let { "پیشنهاد آزمایشی" },
        suggestionConfidence = suggestedCategory?.let { 0.9 },
        createdAt = at,
        updatedAt = at,
        deletedAt = null
    )
}
