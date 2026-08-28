package com.personal.financemanager.ui

internal enum class HomeBalanceKind {
    ACCOUNTS,
    NET_WORTH,
    MONTHLY_NET
}

internal data class HomeBalanceSummary(
    val kind: HomeBalanceKind,
    val label: String,
    val amountToman: Long
)

internal enum class HomeSyncKind {
    DISABLED,
    ERROR,
    PENDING,
    SYNCED,
    READY
}

internal fun selectHomeBalance(
    hasAccounts: Boolean,
    totalLiquidityToman: Long,
    hasWealth: Boolean,
    netWorthToman: Long,
    monthlyNetToman: Long
): HomeBalanceSummary = when {
    hasAccounts -> HomeBalanceSummary(HomeBalanceKind.ACCOUNTS, "موجودی حساب‌ها", totalLiquidityToman)
    hasWealth -> HomeBalanceSummary(HomeBalanceKind.NET_WORTH, "ارزش خالص", netWorthToman)
    else -> HomeBalanceSummary(HomeBalanceKind.MONTHLY_NET, "خالص جریان مالی ماه", monthlyNetToman)
}

internal fun homeExpenseProgress(incomeToman: Long, expenseToman: Long): Float {
    if (incomeToman <= 0L) return if (expenseToman > 0L) 1f else 0f
    return (expenseToman.toDouble() / incomeToman.toDouble()).coerceIn(0.0, 1.0).toFloat()
}

internal fun homeExpenseSharePercent(incomeToman: Long, expenseToman: Long): Double? {
    if (incomeToman <= 0L) return null
    return expenseToman.toDouble() / incomeToman.toDouble() * 100.0
}

internal fun classifyHomeSync(
    configured: Boolean,
    lastError: String?,
    pendingSyncCount: Int,
    lastSyncAt: Long
): HomeSyncKind = when {
    !configured -> HomeSyncKind.DISABLED
    !lastError.isNullOrBlank() -> HomeSyncKind.ERROR
    pendingSyncCount > 0 -> HomeSyncKind.PENDING
    lastSyncAt > 0L -> HomeSyncKind.SYNCED
    else -> HomeSyncKind.READY
}
