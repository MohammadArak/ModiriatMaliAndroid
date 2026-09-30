package com.personal.financemanager.ui

import com.personal.financemanager.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TransferFeeReportingTest {
    private val zone = ZoneId.systemDefault()
    private val date = LocalDate.of(2026, 8, 10)
    private val now = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun pair(fee: Long = 1_000, at: Long = now, incomingAt: Long = at + 60_000): List<TransactionEntity> {
        val out = financialRow("out", 100_000 + fee, at).copy(category = TransferCategories.LEGACY,
            contextKind = "TRANSFER", contextAmount = 100_000, contextAmountUnit = "TOMAN", feeAmount = fee)
        val incoming = financialRow("in", 100_000, incomingAt).copy(type = "INCOME", category = "انتقال دریافتی", accountHint = "5678")
        return listOf(out, incoming)
    }
    @Test fun internalPrincipalIsExcludedAndFeeCountsExactlyOnceEverywhere() {
        val rows = pair()
        val budget = BudgetEntity(TransferReporting.FEE_CATEGORY, 10_000, true, 1, 1, null)
        val report = FinanceAnalytics.build(rows, listOf(budget), nowMillis = now + 120_000)
        assertEquals(1_000L, report.expenseToman)
        assertEquals(0L, report.incomeToman)
        assertEquals(-1_000L, report.netToman)
        assertEquals(1_000L, report.categories.single().amountToman)
        assertEquals(TransferReporting.FEE_CATEGORY, report.categories.single().name)
        assertEquals(1_000L, report.budgets.single().spentToman)
        assertEquals(1_000L, report.comparison.currentComparableExpenseToman)
        assertEquals(1_000L, report.forecast.spentSoFarToman)
        assertEquals(1_000L, report.monthlyTrend.last().expenseToman)
        assertEquals(1_000L, report.pace!!.current.last())
        assertEquals(1_000L, report.days.sumOf { it.expenseToman })
        assertEquals(1_000L, report.accounts.sumOf { it.monthExpenseToman })
        assertEquals(101_000L, rows.first().amount)
    }
    @Test fun noFeeCreatesNoArtificialExpense() {
        val report = FinanceAnalytics.build(pair(0), nowMillis = now + 120_000)
        assertEquals(0L, report.expenseToman)
        assertEquals(0L, report.incomeToman)
        assertTrue(report.categories.isEmpty())
    }
    @Test fun rialAndTomanGiveTheSameReport() {
        val rial = pair().map { it.copy(amount = it.amount * 10, amountUnit = "RIAL",
            contextAmount = it.contextAmount?.times(10), contextAmountUnit = "RIAL", feeAmount = it.feeAmount?.times(10)) }
        assertEquals(1_000L, FinanceAnalytics.build(rial, nowMillis = now + 120_000).expenseToman)
    }
    @Test fun manualOwnTransferIncludesOnlyKnownFeeWithoutACounterpart() {
        val out = pair().first().copy(category = TransferCategories.OWN_OUT)
        assertEquals(1_000L, FinanceAnalytics.build(listOf(out), nowMillis = now).expenseToman)
        assertEquals(1_000L, FinanceAnalytics.build(listOf(out.copy(type = "TRANSFER")), nowMillis = now).expenseToman)
        assertEquals(0L, FinanceAnalytics.build(listOf(out.copy(contextAmount = null, feeAmount = null)), nowMillis = now).expenseToman)
    }
    @Test fun manualIncomingFeeMetadataNeverCreatesAnotherExpense() {
        val incoming = pair().last().copy(category = TransferCategories.OWN_IN, feeAmount = 1_000)
        assertTrue(TransferReporting.rows(listOf(incoming), emptyList()).isEmpty())
    }
    @Test fun principalSplitsAreNotReusedForFeeBudget() {
        val rows = pair().map { if (it.id == "out") it.copy(splits = "خوراک=50000") else it }
        val report = FinanceAnalytics.build(rows, nowMillis = now + 120_000)
        assertEquals(listOf(TransferReporting.FEE_CATEGORY), report.categories.map { it.name })
        assertEquals(1_000L, report.expenseToman)
    }
    @Test fun feeBelongsToDebitMonthWhenCreditIsNextMonth() {
        val range = PersianDateFormatter.monthRange(date)
        val boundary = range.endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = pair(at = boundary - 30_000, incomingAt = boundary + 30_000)
        val current = FinanceAnalytics.build(rows, nowMillis = boundary - 1)
        val next = FinanceAnalytics.build(rows, nowMillis = boundary + 60_000)
        assertEquals(1_000L, current.expenseToman)
        assertEquals(0L, next.expenseToman)
        assertEquals(1_000L, next.comparison.previous.expenseToman)
        assertEquals(0L, next.incomeToman)
    }
    @Test fun externalTransferKeepsItsFullExpense() {
        val out = pair().first().copy(category = "خرید")
        assertEquals(101_000L, FinanceAnalytics.build(listOf(out), nowMillis = now).expenseToman)
    }
    @Test fun deletedRowsAndUnknownUnitsDoNotCreateFees() {
        assertEquals(0L, FinanceAnalytics.build(pair().map { it.copy(deletedAt = 1) }, nowMillis = now).expenseToman)
        assertEquals(0L, FinanceAnalytics.build(listOf(pair().first().copy(category = TransferCategories.OWN_OUT, amountUnit = "UNKNOWN")), nowMillis = now).expenseToman)
    }
}
