package com.personal.financemanager.ui

import com.personal.financemanager.data.WealthItemEntity

data class WealthBreakdown(
    val label: String,
    val amountToman: Long,
    val kind: String
)

data class WealthSummary(
    val bankLiquidityToman: Long,
    val manualAssetsToman: Long,
    val receivablesToman: Long,
    val liabilitiesToman: Long,
    val grossAssetsToman: Long,
    val netWorthToman: Long,
    val debtToAssetsRatio: Double,
    val breakdown: List<WealthBreakdown>
)

object WealthAnalytics {
    fun build(
        bankLiquidityToman: Long,
        items: List<WealthItemEntity>
    ): WealthSummary {
        val active = items.filter { it.deletedAt == null && it.includeInNetWorth && it.amountToman > 0L }
        val assets = active.filter { it.kind == "ASSET" }.sumOf { it.amountToman }
        val receivables = active.filter { it.kind == "RECEIVABLE" }.sumOf { it.amountToman }
        val liabilities = active.filter { it.kind == "LIABILITY" }.sumOf { it.amountToman }
        val grossAssets = bankLiquidityToman.coerceAtLeast(0L) + assets + receivables
        val netWorth = grossAssets - liabilities
        val debtRatio = if (grossAssets > 0L) liabilities.toDouble() / grossAssets.toDouble() else 0.0

        val breakdown = buildList {
            if (bankLiquidityToman > 0L) add(WealthBreakdown("موجودی بانک‌ها", bankLiquidityToman, "ASSET"))
            active.filter { it.kind == "ASSET" }
                .groupBy { it.category }
                .forEach { (category, rows) -> add(WealthBreakdown(category, rows.sumOf { it.amountToman }, "ASSET")) }
            if (receivables > 0L) add(WealthBreakdown("طلب‌ها", receivables, "RECEIVABLE"))
            if (liabilities > 0L) add(WealthBreakdown("بدهی‌ها", liabilities, "LIABILITY"))
        }.sortedByDescending { it.amountToman }

        return WealthSummary(
            bankLiquidityToman = bankLiquidityToman,
            manualAssetsToman = assets,
            receivablesToman = receivables,
            liabilitiesToman = liabilities,
            grossAssetsToman = grossAssets,
            netWorthToman = netWorth,
            debtToAssetsRatio = debtRatio,
            breakdown = breakdown
        )
    }
}
