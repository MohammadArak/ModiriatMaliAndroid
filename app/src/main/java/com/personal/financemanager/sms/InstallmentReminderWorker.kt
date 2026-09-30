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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.personal.financemanager.MainActivity
import com.personal.financemanager.R
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.DatabaseAccessException
import com.personal.financemanager.security.FinancialNotificationPolicy
import com.personal.financemanager.data.InstallmentPlanStore
import com.personal.financemanager.security.PrivacyPreferences
import com.personal.financemanager.ui.InstallmentReminders
import com.personal.financemanager.ui.InstallmentTracker
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Once a day: notify about instalments due in two days, due today, or overdue. */
class InstallmentReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val store = InstallmentPlanStore(applicationContext)
        if (!store.remindersEnabled || !canNotify(applicationContext)) return Result.success()
        val transactions = try {
            FinanceDatabase.get(applicationContext).transactionDao().observeAll().first()
        } catch (_: DatabaseAccessException) {
            return Result.retry()
        }
        val totals = com.personal.financemanager.data.LearningRuleRepository(applicationContext).installmentTotals()
        val series = InstallmentTracker.build(transactions, totals)
        val privacy = PrivacyPreferences.get(applicationContext)
        val reminders = InstallmentReminders.due(
            series = series,
            nowMillis = System.currentTimeMillis(),
            alreadySent = store.sentReminderKeys(),
            showAmounts = FinancialNotificationPolicy.showDetails(privacy.appLockEnabled, privacy.hideAmounts)
        )
        reminders.forEach { reminder -> notify(applicationContext, reminder.seriesId.hashCode(), reminder.title, reminder.text) }
        store.markRemindersSent(reminders.map { it.key })
        return Result.success()
    }

    companion object {
        internal const val CHANNEL_ID = "installment_reminders"
        private const val WORK_NAME = "installment-reminders-daily"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "یادآور اقساط", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "یادآوری قبل از سررسید و هشدار قسط عقب‌افتاده" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<InstallmentReminderWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        private fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        private fun notify(context: Context, id: Int, title: String, text: String) {
            synchronized(FinancialNotificationPolicy.updateLock) {
                // Re-read at posting time; settings may have changed since due() ran.
                val privacy = PrivacyPreferences.get(context)
                val showDetails = FinancialNotificationPolicy.showDetails(privacy.appLockEnabled, privacy.hideAmounts)
                val open = PendingIntent.getActivity(
                    context,
                    id,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                // The lock screen never shows which plan or how much.
                val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_finance)
                    .setContentTitle("یادآور قسط")
                    .setContentText("برای دیدن جزئیات، قفل گوشی را باز کنید")
                    .build()
                val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_finance)
                    .setContentTitle(if (showDetails) title else "یادآور قسط")
                    .setContentText(if (showDetails) text else "برای بررسی اقساط، برنامه را باز کنید")
                    .setStyle(NotificationCompat.BigTextStyle().bigText(if (showDetails) text else "برای بررسی اقساط، برنامه را باز کنید"))
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setPublicVersion(publicVersion)
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .build()
                if (!canNotify(context)) return
                try {
                    NotificationManagerCompat.from(context).notify(REMINDER_ID_BASE + (id and 0xFFFF), notification)
                } catch (_: SecurityException) {
                    // Permission revoked between the check and the call; skip silently.
                }
            }
        }

        private const val REMINDER_ID_BASE = 0x51000000
    }
}
