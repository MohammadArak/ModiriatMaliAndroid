package com.personal.financemanager.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.financemanager.MainActivity
import com.personal.financemanager.R
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.MoneyFormatter

internal data class ReviewNotificationContent(
    val title: String,
    val text: String,
    val confirmLabel: String?
)

/** Pure text for the review notification, kept separate so it can be unit-tested. */
internal fun reviewNotificationContent(transaction: TransactionEntity): ReviewNotificationContent {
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
    return ReviewNotificationContent(
        title = title,
        text = details.joinToString(" · "),
        confirmLabel = suggestion?.let { "تأیید: $it" }
    )
}

object NotificationHelper {
    const val EXTRA_TRANSACTION_ID = "transaction_id"
    private const val CHANNEL_ID = "transaction_review"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "بررسی تراکنش‌ها",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تراکنش‌هایی که نیاز به دلیل و دسته‌بندی دارند" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun notificationId(transactionId: String): Int = transactionId.hashCode()

    fun showReviewNotification(context: Context, transaction: TransactionEntity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val id = notificationId(transaction.id)
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_TRANSACTION_ID, transaction.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val content = reviewNotificationContent(transaction)

        // Lock screen shows no amount or merchant: this is financial data.
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_finance)
            .setContentTitle("تراکنش جدید")
            .setContentText("برای دیدن جزئیات، قفل گوشی را باز کنید")
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_finance)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(openIntent)

        content.confirmLabel?.let { label ->
            val confirmIntent = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_CONFIRM
                    putExtra(EXTRA_TRANSACTION_ID, transaction.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, label, confirmIntent)
        }
        builder.addAction(0, "دسته دیگر", openIntent)

        NotificationManagerCompat.from(context).notify(id, builder.build())
    }
}
