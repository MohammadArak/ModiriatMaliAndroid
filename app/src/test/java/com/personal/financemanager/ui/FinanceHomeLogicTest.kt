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
}
