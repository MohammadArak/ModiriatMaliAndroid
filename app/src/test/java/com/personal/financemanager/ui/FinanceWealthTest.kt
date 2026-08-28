package com.personal.financemanager.ui

import com.personal.financemanager.data.WealthItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceWealthTest {
    @Test
    fun calculatesNetWorthFromBankAssetsReceivablesAndLiabilities() {
        val items = listOf(
            item("a1", "ASSET", "کارگزاری مفید", "سرمایه‌گذاری", 20_000_000L),
            item("r1", "RECEIVABLE", "طلب از علی", "طلب شخصی", 5_000_000L),
            item("l1", "LIABILITY", "وام", "وام", 7_000_000L)
        )

        val summary = WealthAnalytics.build(10_000_000L, items)

        assertEquals(20_000_000L, summary.manualAssetsToman)
        assertEquals(5_000_000L, summary.receivablesToman)
        assertEquals(7_000_000L, summary.liabilitiesToman)
        assertEquals(35_000_000L, summary.grossAssetsToman)
        assertEquals(28_000_000L, summary.netWorthToman)
        assertTrue(summary.debtToAssetsRatio in 0.19..0.21)
    }

    @Test
    fun negativeBankLiquidityIsCountedAsOverdraftLiability() {
        val summary = WealthAnalytics.build(
            bankLiquidityToman = -2_000_000L,
            items = listOf(
                item("a1", "ASSET", "طلا", "طلا و ارز", 10_000_000L),
                item("l1", "LIABILITY", "وام", "وام", 4_000_000L)
            )
        )

        assertEquals(0L, summary.bankAssetsToman)
        assertEquals(2_000_000L, summary.bankOverdraftToman)
        assertEquals(6_000_000L, summary.liabilitiesToman)
        assertEquals(4_000_000L, summary.netWorthToman)
        assertEquals(WealthHealthLevel.HIGH_RISK, WealthAnalytics.healthLevel(summary))
    }

    @Test
    fun excludedItemsAreReportedButDoNotChangeNetWorth() {
        val summary = WealthAnalytics.build(
            3_000_000L,
            listOf(
                item("a1", "ASSET", "طلا", "طلا و ارز", 4_000_000L),
                item("a2", "ASSET", "نمایشی", "سایر", 100_000_000L, include = false),
                item("l1", "LIABILITY", "قدیمی", "قرض", 20_000_000L, deletedAt = 123L)
            )
        )

        assertEquals(7_000_000L, summary.grossAssetsToman)
        assertEquals(0L, summary.liabilitiesToman)
        assertEquals(7_000_000L, summary.netWorthToman)
        assertEquals(1, summary.excludedItemCount)
        assertEquals(100_000_000L, summary.excludedAmountToman)
    }

    @Test
    fun filtersKeepExcludedItemsSeparateAndSortIncludedKinds() {
        val items = listOf(
            item("l", "LIABILITY", "بدهی", "قرض", 2_000_000L),
            item("a", "ASSET", "طلا", "طلا و ارز", 4_000_000L),
            item("r", "RECEIVABLE", "طلب", "طلب شخصی", 3_000_000L),
            item("x", "ASSET", "نمایشی", "سایر", 5_000_000L, include = false)
        )

        assertEquals(
            listOf("a", "r", "l", "x"),
            filterWealthItems(items, WealthItemFilter.ALL).map { it.id }
        )
        assertEquals(
            listOf("x"),
            filterWealthItems(items, WealthItemFilter.EXCLUDED).map { it.id }
        )
        assertEquals(5_000_000L, wealthItemsNetTotal(items))
        assertEquals(10_000_000L, wealthItemsNetTotal(items, includeExcluded = true))
    }

    @Test
    fun liabilitiesCanMakeNetWorthNegative() {
        val summary = WealthAnalytics.build(
            5_000_000L,
            listOf(item("l1", "LIABILITY", "بدهی", "قرض", 15_000_000L))
        )

        assertEquals(-10_000_000L, summary.netWorthToman)
        assertEquals(WealthHealthLevel.HIGH_RISK, WealthAnalytics.healthLevel(summary))
    }

    private fun item(
        id: String,
        kind: String,
        title: String,
        category: String,
        amount: Long,
        include: Boolean = true,
        deletedAt: Long? = null
    ) = WealthItemEntity(
        id = id,
        kind = kind,
        title = title,
        category = category,
        amountToman = amount,
        note = null,
        includeInNetWorth = include,
        createdAt = 1L,
        updatedAt = 1L,
        deletedAt = deletedAt
    )
}
