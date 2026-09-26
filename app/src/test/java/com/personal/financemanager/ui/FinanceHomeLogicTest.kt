package com.personal.financemanager.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceHomeLogicTest {
    @Test
    fun `bank accounts take priority even when total balance is zero`() {
        val summary = selectHomeBalance(
            hasAccounts = true,
            totalLiquidityToman = 0L,
            hasWealth = true,
            netWorthToman = 12_000_000L,
            monthlyNetToman = 500_000L
        )

        assertEquals(HomeBalanceKind.ACCOUNTS, summary.kind)
        assertEquals("موجودی حساب‌ها", summary.label)
        assertEquals(0L, summary.amountToman)
    }

    @Test
    fun `wealth is used when no account snapshot exists`() {
        val summary = selectHomeBalance(
            hasAccounts = false,
            totalLiquidityToman = 0L,
            hasWealth = true,
            netWorthToman = -2_000_000L,
            monthlyNetToman = 800_000L
        )

        assertEquals(HomeBalanceKind.NET_WORTH, summary.kind)
        assertEquals("ارزش خالص", summary.label)
        assertEquals(-2_000_000L, summary.amountToman)
    }

    @Test
    fun `monthly net is the fallback when account and wealth data are absent`() {
        val summary = selectHomeBalance(
            hasAccounts = false,
            totalLiquidityToman = 0L,
            hasWealth = false,
            netWorthToman = 0L,
            monthlyNetToman = -350_000L
        )

        assertEquals(HomeBalanceKind.MONTHLY_NET, summary.kind)
        assertEquals("خالص جریان مالی ماه", summary.label)
        assertEquals(-350_000L, summary.amountToman)
    }

    @Test
    fun `masked money does not expose numeric value`() {
        assertEquals("•••••• تومان", MoneyFormatter.maskedToman())
    }

    @Test
    fun `expense progress is capped but share preserves overspending`() {
        assertEquals(1f, homeExpenseProgress(1_000_000L, 1_400_000L), 0f)
        assertEquals(140.0, homeExpenseSharePercent(1_000_000L, 1_400_000L)!!, 0.001)
        assertNull(homeExpenseSharePercent(0L, 1_000L))
    }

    @Test
    fun `sync state prioritizes configuration errors and pending data`() {
        assertEquals(HomeSyncKind.DISABLED, classifyHomeSync(false, "failed", 4, 100L))
        assertEquals(HomeSyncKind.ERROR, classifyHomeSync(true, "failed", 4, 100L))
        assertEquals(HomeSyncKind.PENDING, classifyHomeSync(true, null, 4, 100L))
        assertEquals(HomeSyncKind.SYNCED, classifyHomeSync(true, null, 0, 100L))
        assertEquals(HomeSyncKind.READY, classifyHomeSync(true, null, 0, 0L))
    }

    @Test
    fun `spending pace spreads net minus upcoming bills over remaining days`() {
        val pace = homeSpendingPace(netToman = 12_480_000L, upcomingThisMonthToman = 1_900_000L, daysLeft = 25)!!

        assertEquals(423_000L, pace.dailyToman)
        assertEquals(1_900_000L, pace.reservedToman)
        assertEquals(false, pace.overspent)
    }

    @Test
    fun `spending pace reports overspending instead of a negative daily amount`() {
        val pace = homeSpendingPace(netToman = 1_000_000L, upcomingThisMonthToman = 1_500_000L, daysLeft = 10)!!

        assertEquals(0L, pace.dailyToman)
        assertEquals(true, pace.overspent)
    }

    @Test
    fun `spending pace is undefined when no days are left`() {
        assertNull(homeSpendingPace(netToman = 5_000_000L, upcomingThisMonthToman = 0L, daysLeft = 0))
    }

    @Test
    fun `days left counts today through the last day of the Persian month`() {
        // 2026-09-27 is 5 Mehr 1405; Mehr has 30 days, so 26 days remain including today.
        assertEquals(26, homeDaysLeftInMonth(java.time.LocalDate.of(2026, 9, 27)))
    }

    @Test
    fun `upcoming payments keep only the near horizon, soonest first`() {
        fun prediction(name: String, days: Long) = RecurringExpensePrediction(
            identity = name, category = null, averageAmountToman = 100_000L, occurrenceCount = 3,
            cadenceDays = 30, nextExpectedAt = 0L, daysUntilNext = days, confidence = 0.9
        )
        val result = homeUpcomingPayments(
            listOf(prediction("far", 20), prediction("late", 9), prediction("soon", 2), prediction("past", -1))
        )

        assertEquals(listOf("soon", "late"), result.map { it.identity })
    }
}
