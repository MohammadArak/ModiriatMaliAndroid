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

object NotificationHelper {
    const val EXTRA_TRANSACTION_ID = "transaction_id"
    private const val CHANNEL_ID = "transaction_review"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "بررسی تراکنش‌ها",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "تراکنش‌هایی که نیاز به دلیل و دسته‌بندی دارند" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun showReviewNotification(context: Context, transaction: TransactionEntity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TRANSACTION_ID, transaction.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, transaction.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sign = when {
            transaction.type == "INCOME" -> "+ "
            transaction.type == "EXPENSE" && transaction.contextKind != "TRANSFER" -> "− "
            else -> ""
        }
        val text = "$sign${MoneyFormatter.display(transaction.amount, transaction.amountUnit)} — بابت چی بود؟"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_finance)
            .setContentTitle("تراکنش جدید نیازمند بررسی")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        NotificationManagerCompat.from(context).notify(transaction.id.hashCode(), notification)
    }
}
