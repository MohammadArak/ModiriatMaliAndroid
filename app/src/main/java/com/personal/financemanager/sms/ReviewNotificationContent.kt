package com.personal.financemanager.sms

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.MoneyFormatter

internal data class ReviewNotificationContent(
    val title: String,
    val text: String,
    val confirmLabel: String?
)

/** Pure content: the private branch never contains an amount, party or category. */
internal fun reviewNotificationContent(
    transaction: TransactionEntity,
    showDetails: Boolean = true
): ReviewNotificationContent {
    if (!showDetails) return ReviewNotificationContent(
        title = "تراکنش جدید",
        text = "برای بررسی تراکنش، برنامه را باز کنید",
        confirmLabel = null
    )
    val amount = MoneyFormatter.display(transaction.amount, transaction.amountUnit)
    val transfer = transaction.type == "TRANSFER" || transaction.contextKind == "TRANSFER"
    val signedAmount = when {
        transfer -> amount
        transaction.type == "INCOME" -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, amount)
        else -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, amount)
    }
    val who = transaction.merchantName ?: transaction.counterpartyHint
    val title = listOfNotNull(signedAmount, who).joinToString(" · ")
    val suggestion = transaction.suggestedCategory
    val details = buildList {
        transaction.bankName?.takeIf { it.isNotBlank() }?.let(::add)
        if (suggestion != null) {
            val confidence = transaction.suggestionConfidence
                ?.let { " (${MoneyFormatter.percent(it * 100)})" }.orEmpty()
            add("پیشنهاد: $suggestion$confidence")
        } else {
            add("بابت چه بود؟ دسته را انتخاب کن")
        }
    }
    return ReviewNotificationContent(title, details.joinToString(" · "), suggestion?.let { "تأیید: $it" })
}
