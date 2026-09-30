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
import com.personal.financemanager.security.FinancialNotificationPolicy
import com.personal.financemanager.security.PrivacyPreferences

object NotificationHelper {
    const val EXTRA_TRANSACTION_ID = "transaction_id"
    private const val CHANNEL_ID = "transaction_review"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "بررسی تراکنش‌ها", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "تراکنش‌هایی که نیاز به دلیل و دسته‌بندی دارند" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun notificationId(transactionId: String): Int = transactionId.hashCode()

    /** Removes old detailed notices/actions when the user tightens privacy settings. */
    internal fun clearFinancialNotifications(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.activeNotifications
            .filter { it.notification.channelId in setOf(CHANNEL_ID, InstallmentReminderWorker.CHANNEL_ID) }
            .forEach { manager.cancel(it.tag, it.id) }
    }

    fun showReviewNotification(context: Context, transaction: TransactionEntity) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // Preference changes and posting share a lock: an old detailed notice cannot
        // be posted after the preference setter has finished removing such notices.
        synchronized(FinancialNotificationPolicy.updateLock) {
            val privacy = PrivacyPreferences.get(context)
            val showDetails = FinancialNotificationPolicy.showDetails(privacy.appLockEnabled, privacy.hideAmounts)
            val content = reviewNotificationContent(transaction, showDetails)
            val id = notificationId(transaction.id)
            val openIntent = PendingIntent.getActivity(
                context, id,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_TRANSACTION_ID, transaction.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_finance)
                .setContentTitle("تراکنش جدید")
                .setContentText("برای بررسی تراکنش، برنامه را باز کنید")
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
                    context, id,
                    Intent(context, NotificationActionReceiver::class.java).apply {
                        action = NotificationActionReceiver.ACTION_CONFIRM
                        putExtra(EXTRA_TRANSACTION_ID, transaction.id)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, label, confirmIntent)
            }
            builder.addAction(0, if (showDetails) "دسته دیگر" else "بررسی تراکنش", openIntent)
            try {
                NotificationManagerCompat.from(context).notify(id, builder.build())
            } catch (_: SecurityException) {
                // Permission can be revoked after the initial check.
            }
        }
    }
}
