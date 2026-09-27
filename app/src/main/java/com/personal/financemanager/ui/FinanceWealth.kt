package com.personal.financemanager.ui

import com.personal.financemanager.data.WealthItemEntity
import kotlin.math.abs

internal data class WealthBreakdown(
    val label: String,
    val amountToman: Long,
    val kind: String
)

internal data class WealthSummary(
    val bankLiquidityToman: Long,
    val bankAssetsToman: Long,
    val bankOverdraftToman: Long,
    val manualAssetsToman: Long,
    val receivablesToman: Long,
    val manualLiabilitiesToman: Long,
    val liabilitiesToman: Long,
    val grossAssetsToman: Long,
    val netWorthToman: Long,
    val debtToAssetsRatio: Double,
    val bankDebtCoverageRatio: Double?,
    val includedItemCount: Int,
    val excludedItemCount: Int,
    val excludedAmountToman: Long,
    val breakdown: List<WealthBreakdown>,
    /** Remaining debt of instalment plans whose total length the user entered. */
    val installmentDebtToman: Long = 0L
)

internal enum class WealthHealthLevel {
    HEALTHY,
    WATCH,
    HIGH_RISK
}

internal enum class WealthItemFilter(val label: String) {
    ALL("همه"),
    ASSET("دارایی"),
    RECEIVABLE("طلب"),
    LIABILITY("بدهی"),
    EXCLUDED("خارج از محاسبه")
}

internal fun filterWealthItems(
    items: List<WealthItemEntity>,
    filter: WealthItemFilter
): List<WealthItemEntity> = items
    .filter { it.deletedAt == null }
    .filter { item ->
        when (filter) {
            WealthItemFilter.ALL -> true
            WealthItemFilter.ASSET -> item.kind == "ASSET" && item.includeInNetWorth
            WealthItemFilter.RECEIVABLE -> item.kind == "RECEIVABLE" && item.includeInNetWorth
            WealthItemFilter.LIABILITY -> item.kind == "LIABILITY" && item.includeInNetWorth
            WealthItemFilter.EXCLUDED -> !item.includeInNetWorth
        }
    }
    .sortedWith(
        compareBy<WealthItemEntity> { if (it.includeInNetWorth) 0 else 1 }
            .thenBy { wealthKindOrder(it.kind) }
            .thenByDescending { it.amountToman }
            .thenBy { it.title }
    )

internal fun wealthItemsNetTotal(
    items: List<WealthItemEntity>,
    includeExcluded: Boolean = false
): Long = items.asSequence()
    .filter { includeExcluded || it.includeInNetWorth }
    .sumOf { item ->
        when (item.kind) {
            "LIABILITY" -> -item.amountToman
            else -> item.amountToman
        }
    }

private fun wealthKindOrder(kind: String): Int = when (kind) {
    "ASSET" -> 0
    "RECEIVABLE" -> 1
    "LIABILITY" -> 2
    else -> 3
}

internal object WealthAnalytics {
    fun build(
        bankLiquidityToman: Long,
        items: List<WealthItemEntity>,
        installmentDebtToman: Long = 0L
    ): WealthSummary {
        val existing = items.filter { it.deletedAt == null && it.amountToman > 0L }
        val included = existing.filter { it.includeInNetWorth }
        val excluded = existing.filterNot { it.includeInNetWorth }

        val manualAssets = included
            .filter { it.kind == "ASSET" }
            .sumOf { it.amountToman }
        val receivables = included
            .filter { it.kind == "RECEIVABLE" }
            .sumOf { it.amountToman }
        val manualLiabilities = included
            .filter { it.kind == "LIABILITY" }
            .sumOf { it.amountToman }

        val bankAssets = bankLiquidityToman.coerceAtLeast(0L)
        val bankOverdraft = if (bankLiquidityToman < 0L) abs(bankLiquidityToman) else 0L
        val installmentDebt = installmentDebtToman.coerceAtLeast(0L)
        val liabilities = manualLiabilities + bankOverdraft + installmentDebt
        val grossAssets = bankAssets + manualAssets + receivables
        val netWorth = grossAssets - liabilities
        val debtRatio = if (grossAssets > 0L) {
            liabilities.toDouble() / grossAssets.toDouble()
        } else if (liabilities > 0L) {
            1.0
        } else {
            0.0
        }
        val bankCoverage = liabilities
            .takeIf { it > 0L }
            ?.let { bankAssets.toDouble() / it.toDouble() }

        val breakdown = buildList {
            if (bankAssets > 0L) {
                add(WealthBreakdown("موجودی بانک‌ها", bankAssets, "ASSET"))
            }
            included.asSequence()
                .filter { it.kind == "ASSET" }
                .groupBy { it.category.ifBlank { "سایر" } }
                .forEach { (category, rows) ->
                    add(WealthBreakdown(category, rows.sumOf { it.amountToman }, "ASSET"))
                }
            included.asSequence()
                .filter { it.kind == "RECEIVABLE" }
                .groupBy { it.category.ifBlank { "سایر" } }
                .forEach { (category, rows) ->
                    add(WealthBreakdown("طلب · $category", rows.sumOf { it.amountToman }, "RECEIVABLE"))
                }
            if (bankOverdraft > 0L) {
                add(WealthBreakdown("کسری حساب‌ها", bankOverdraft, "LIABILITY"))
            }
            if (installmentDebt > 0L) {
                add(WealthBreakdown("بدهی · اقساط باقی‌مانده", installmentDebt, "LIABILITY"))
            }
            included.asSequence()
                .filter { it.kind == "LIABILITY" }
                .groupBy { it.category.ifBlank { "سایر" } }
                .forEach { (category, rows) ->
                    add(WealthBreakdown("بدهی · $category", rows.sumOf { it.amountToman }, "LIABILITY"))
                }
        }.sortedWith(
            compareBy<WealthBreakdown> { if (it.kind == "LIABILITY") 1 else 0 }
                .thenByDescending { it.amountToman }
        )

        return WealthSummary(
            bankLiquidityToman = bankLiquidityToman,
            bankAssetsToman = bankAssets,
            bankOverdraftToman = bankOverdraft,
            manualAssetsToman = manualAssets,
            receivablesToman = receivables,
            manualLiabilitiesToman = manualLiabilities,
            liabilitiesToman = liabilities,
            grossAssetsToman = grossAssets,
            netWorthToman = netWorth,
            debtToAssetsRatio = debtRatio,
            bankDebtCoverageRatio = bankCoverage,
            includedItemCount = included.size,
            excludedItemCount = excluded.size,
            excludedAmountToman = excluded.sumOf { it.amountToman },
            breakdown = breakdown,
            installmentDebtToman = installmentDebt
        )
    }

    fun healthLevel(summary: WealthSummary): WealthHealthLevel = when {
        summary.netWorthToman < 0L -> WealthHealthLevel.HIGH_RISK
        summary.debtToAssetsRatio >= 0.50 -> WealthHealthLevel.HIGH_RISK
        summary.debtToAssetsRatio >= 0.25 -> WealthHealthLevel.WATCH
        else -> WealthHealthLevel.HEALTHY
    }
}
