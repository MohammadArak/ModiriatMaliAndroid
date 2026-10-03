package com.personal.financemanager.ui

import com.personal.financemanager.data.TransferCategories
import com.personal.financemanager.data.financialRow
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceReportScopeTest {
    private val today = LocalDate.of(2026, 10, 3)
    private val now = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun row(id: String, amount: Long, status: String = "CONFIRMED", at: Long = now) =
        financialRow(id, amount, at).copy(status = status, category = "خوراک", merchantName = "فروشگاه نمونه")

    @Test fun confirmedLensChangesFlowsWithoutChangingLatestAccountSnapshot() {
        val rows = listOf(row("income", 10_000_000).copy(type = "INCOME", balanceAfter = 12_000_000),
            row("confirmed", 300_000), row("pending", 700_000, "PENDING", now + 1_000)
                .copy(balanceAfter = 4_000_000))
        val all = FinanceAnalytics.build(rows, nowMillis = now)
        val confirmed = FinanceAnalytics.build(rows, nowMillis = now, reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(1_000_000L, all.expenseToman)
        assertEquals(300_000L, confirmed.expenseToman)
        assertEquals(9_700_000L, confirmed.netToman)
        assertEquals(all.accounts, confirmed.accounts)
        assertEquals(4_000_000L, confirmed.totalLiquidityToman)
        assertEquals(1, confirmed.pendingReviewCount)
        assertEquals(0, confirmed.comparison.current.pendingCount)
    }

    @Test fun reviewNoticeIgnoresDeletedDemoAndOtherMonths() {
        val rows = listOf(row("live", 100_000, "PENDING"),
            row("deleted", 200_000, "PENDING").copy(deletedAt = now),
            row("demo", 300_000, "PENDING").copy(source = "DEMO_TEST"),
            row("old", 400_000, "PENDING", now - 70L * 86_400_000L))
        val report = FinanceAnalytics.build(rows, nowMillis = now, reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(1, report.pendingReviewCount)
        assertEquals(0L, report.expenseToman)
        assertEquals(FinanceReportScope.CONFIRMED_ONLY, report.reportScope)
    }

    @Test fun comparisonAndCategoriesApplyTheSameScopeToBothMonths() {
        val prior = PersianDateFormatter.monthRange(today).startInclusive.minusDays(2)
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val report = FinanceAnalytics.build(listOf(row("now", 200_000), row("pending-now", 800_000, "PENDING"),
            row("prior", 100_000, at = prior), row("pending-prior", 400_000, "PENDING", prior)),
            nowMillis = now, reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(200_000L, report.comparison.current.expenseToman)
        assertEquals(100_000L, report.comparison.previous.expenseToman)
        assertEquals(200_000L, report.categories.single().amountToman)
        assertEquals(100_000L, report.categories.single().previousAmountToman)
        assertEquals(100.0, report.comparison.expense.changePercent!!, 0.001)
    }

    @Test fun confirmedFeeProjectionDoesNotReintroducePendingTransfers() {
        val outgoing = row("own", 500_000).copy(category = TransferCategories.OWN_OUT, feeAmount = 2_000)
        val pending = row("pending-own", 700_000, "PENDING").copy(category = TransferCategories.OWN_OUT, feeAmount = 4_000)
        val report = FinanceAnalytics.build(listOf(outgoing, pending), nowMillis = now,
            reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(2_000L, report.expenseToman)
        assertEquals(TransferReporting.FEE_CATEGORY, report.categories.single().name)
        assertEquals(2_000L, report.categories.single().amountToman)
    }

    @Test fun unknownAndDeferredStatusesAreNotPresentedAsConfirmed() {
        val report = FinanceAnalytics.build(listOf(row("ok", 100_000), row("unknown", 200_000, "UNKNOWN"),
            row("deferred", 300_000, "DEFERRED")), nowMillis = now,
            reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(100_000L, report.expenseToman)
    }

    @Test fun forecastAndRecurringPredictionsDoNotUseExcludedHistory() {
        val rows = listOf(row("r1", 500_000, "PENDING", now - 60L * 86_400_000L),
            row("r2", 500_000, "PENDING", now - 30L * 86_400_000L), row("r3", 500_000, "PENDING"))
        assertFalse(FinanceAnalytics.build(rows, nowMillis = now).recurringExpenses.isEmpty())
        val report = FinanceAnalytics.build(rows, nowMillis = now, reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertTrue(report.recurringExpenses.isEmpty())
        assertEquals(0L, report.forecast.spentSoFarToman)
        assertEquals(0L, report.forecast.historicalBaselineToman)
    }

    @Test fun dailyEstimateUsesFlowRatherThanAccountBalanceAndKeepsSourceRecords() {
        val rows = listOf(row("income", 10_000_000).copy(type = "INCOME", balanceAfter = 12_000_000),
            row("expense", 1_000_000).copy(balanceAfter = 5_000_000, note = "یادداشت نمونه", tags = "نمونه"))
        val copies = rows.map { it.copy() }
        val first = homeSafeToSpend(FinanceAnalytics.build(rows, nowMillis = now), today)
        val second = homeSafeToSpend(FinanceAnalytics.build(rows.map { it.copy(balanceAfter = 90_000_000) }, nowMillis = now), today)
        assertEquals(first, second)
        assertEquals(copies, rows)
    }

    @Test fun excludedCounterpartyCannotCreateAnInternalTransferInConfirmedReports() {
        val outgoing = row("transfer-out", 702_000).copy(category = TransferCategories.LEGACY,
            contextKind = "TRANSFER", contextAmount = 700_000, contextAmountUnit = "TOMAN")
        val incoming = row("transfer-in", 700_000, "PENDING", now + 1_000)
            .copy(type = "INCOME", bankName = "پاسارگاد", accountHint = "5678")
        val all = FinanceAnalytics.build(listOf(outgoing, incoming), nowMillis = now)
        val confirmed = FinanceAnalytics.build(listOf(outgoing, incoming), nowMillis = now,
            reportScope = FinanceReportScope.CONFIRMED_ONLY)
        assertEquals(1, all.internalTransfers.size)
        assertTrue(confirmed.internalTransfers.isEmpty())
        assertEquals(702_000L, confirmed.expenseToman)
        assertEquals(all.accounts, confirmed.accounts)
    }
}
