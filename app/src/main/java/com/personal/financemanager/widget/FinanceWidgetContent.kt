package com.personal.financemanager.widget

import com.personal.financemanager.ui.MoneyFormatter

/** Text shown on the home-screen widget. Pure so it can be unit-tested. */
data class FinanceWidgetContent(
    val label: String,
    val amount: String,
    val footer: String
)

internal fun financeWidgetContent(
    dailyToman: Long?,
    overspent: Boolean,
    daysLeft: Int,
    pendingCount: Int,
    masked: Boolean
): FinanceWidgetContent {
    val amount = when {
        masked -> "••••••"
        dailyToman == null -> "—"
        else -> MoneyFormatter.fullToman(dailyToman)
    }
    val label = when {
        masked -> "برآورد روزانه از خالص ماه"
        dailyToman == null -> "هنوز درآمدی برای این ماه ثبت نشده"
        overspent -> "خالص ماه پس از پرداخت‌های پیش رو کافی نیست"
        else -> "برآورد روزانه از خالص ماه"
    }
    val footer = if (pendingCount > 0) {
        "${MoneyFormatter.toPersianDigits(pendingCount.toString())} تراکنش منتظر تأیید"
    } else if (masked) {
        "برای دیدن جزئیات، برنامه را باز کنید"
    } else if (dailyToman != null) {
        "${MoneyFormatter.toPersianDigits(daysLeft.toString())} روز تا پایان ماه"
    } else {
        "برای شروع، پیامک‌ها را وارد کنید"
    }
    return FinanceWidgetContent(label, amount, footer)
}
