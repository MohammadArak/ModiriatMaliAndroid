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

/**
 * Monzo-style "safe to spend": what is left of this month's net flow after the
 * recurring payments still expected before month end, spread over the remaining days.
 */
internal data class HomeSpendingPace(
    val dailyToman: Long,
    val daysLeft: Int,
    val reservedToman: Long,
    val overspent: Boolean
)

internal fun homeSpendingPace(
    netToman: Long,
    upcomingThisMonthToman: Long,
    daysLeft: Int
): HomeSpendingPace? {
    if (daysLeft <= 0) return null
    val available = netToman - upcomingThisMonthToman
    return if (available <= 0L) {
        HomeSpendingPace(0L, daysLeft, upcomingThisMonthToman, overspent = true)
    } else {
        // Rounded down to whole thousands: a guide, not a false-precision figure.
        HomeSpendingPace(available / daysLeft / 1_000L * 1_000L, daysLeft, upcomingThisMonthToman, overspent = false)
    }
}

/** Safe-to-spend per day for the rest of this month, after reserving the bills still to come. */
internal fun homeSafeToSpend(snapshot: FinanceSnapshot, today: java.time.LocalDate): HomeSpendingPace? {
    if (snapshot.incomeToman <= 0L) return null
    val monthEnd = PersianDateFormatter.monthRange(today).endExclusive
    val upcomingThisMonth = snapshot.recurringExpenses
        .filter { it.daysUntilNext >= 0L && today.plusDays(it.daysUntilNext).isBefore(monthEnd) }
        .sumOf { it.averageAmountToman }
    return homeSpendingPace(snapshot.netToman, upcomingThisMonth, homeDaysLeftInMonth(today))
}

/** Days left in the current Persian month, today included. */
internal fun homeDaysLeftInMonth(today: java.time.LocalDate): Int =
    java.time.temporal.ChronoUnit.DAYS
        .between(today, PersianDateFormatter.monthRange(today).endExclusive)
        .toInt()

/** Recurring payments expected within [horizonDays], soonest first. */
internal fun homeUpcomingPayments(
    recurring: List<RecurringExpensePrediction>,
    horizonDays: Long = 10L,
    limit: Int = 3
): List<RecurringExpensePrediction> = recurring
    .filter { it.daysUntilNext in 0L..horizonDays }
    .sortedBy { it.daysUntilNext }
    .take(limit)
