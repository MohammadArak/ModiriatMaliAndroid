package com.personal.financemanager.ui

/** When to nudge about an instalment: two days before, on the day, and once when overdue. */
internal enum class ReminderStage { DUE_SOON, DUE_TODAY, OVERDUE }

internal data class InstallmentReminder(
    val seriesId: String,
    val stage: ReminderStage,
    /** Identifies this reminder for this due date, so it is sent once. */
    val key: String,
    val title: String,
    val text: String
)

internal object InstallmentReminders {
    fun due(
        series: List<InstallmentSeries>,
        nowMillis: Long,
        alreadySent: Set<String>,
        showAmounts: Boolean
    ): List<InstallmentReminder> = series.mapNotNull { plan ->
        if (plan.finished) return@mapNotNull null
        val left = plan.nextDueAt - nowMillis
        val day = InstallmentSeries.DAY_MS
        val stage = when {
            plan.overdue(nowMillis) -> ReminderStage.OVERDUE
            left in (-day + 1)..0L -> ReminderStage.DUE_TODAY
            left in 1L..2 * day -> ReminderStage.DUE_SOON
            else -> return@mapNotNull null
        }
        // Whole days, rounded up for "soon" and down for "late".
        val days = if (left > 0L) (left + day - 1) / day else plan.daysUntilDue(nowMillis)
        val key = "${plan.id}@${plan.nextDueAt}#$stage"
        if (key in alreadySent) return@mapNotNull null
        val name = MoneyFormatter.toPersianDigits(plan.title)
        val amount = if (showAmounts) " · ${MoneyFormatter.fullToman(plan.amountToman)}" else ""
        val title = when (stage) {
            ReminderStage.DUE_SOON -> "قسط $name به‌زودی"
            ReminderStage.DUE_TODAY -> "امروز سررسید قسط $name است"
            ReminderStage.OVERDUE -> "قسط $name عقب افتاده"
        }
        val text = when (stage) {
            ReminderStage.DUE_SOON -> "${MoneyFormatter.toPersianDigits(days.toString())} روز تا سررسید$amount"
            ReminderStage.DUE_TODAY -> "برای جلوگیری از جریمه دیرکرد، امروز پرداخت کنید$amount"
            ReminderStage.OVERDUE -> "${MoneyFormatter.toPersianDigits((-days).toString())} روز از سررسید گذشته و پرداختی ثبت نشده$amount"
        }
        InstallmentReminder(plan.id, stage, key, title, text)
    }
}
