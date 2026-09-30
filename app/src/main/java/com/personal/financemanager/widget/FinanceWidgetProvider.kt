package com.personal.financemanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.personal.financemanager.MainActivity
import com.personal.financemanager.R
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.DatabaseAccessException
import com.personal.financemanager.security.FinancialNotificationPolicy
import com.personal.financemanager.security.PrivacyPreferences
import com.personal.financemanager.ui.FinanceAnalytics
import com.personal.financemanager.ui.homeDaysLeftInMonth
import com.personal.financemanager.ui.homeSafeToSpend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Home-screen widget: today's safe-to-spend and the review queue.
 * Amounts are masked whenever the app lock or "hide amounts" is on, since the
 * launcher is visible to anyone holding the unlocked phone.
 */
class FinanceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                render(context, manager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Re-renders every placed widget; cheap no-op when none are on the home screen. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, FinanceWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { render(app, manager, ids) }
            }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val privacy = PrivacyPreferences.get(context)
            val masked = !FinancialNotificationPolicy.showDetails(privacy.appLockEnabled, privacy.hideAmounts)
            val today = LocalDate.now(ZoneId.systemDefault())
            val content = try {
                val db = FinanceDatabase.get(context)
                val transactions = db.transactionDao().observeAll().first()
                val pendingCount = db.transactionDao().observePendingCount().first()
                val pace = if (masked) {
                    null
                } else {
                    homeSafeToSpend(FinanceAnalytics.build(transactions, db.budgetDao().getAll()), today)
                }
                financeWidgetContent(
                    dailyToman = if (masked) 0L else pace?.dailyToman,
                    overspent = pace?.overspent == true,
                    daysLeft = pace?.daysLeft ?: homeDaysLeftInMonth(today),
                    pendingCount = pendingCount,
                    masked = masked
                )
            } catch (_: DatabaseAccessException) {
                FinanceWidgetContent("دسترسی به اطلاعات متوقف شده", "—", "برای تلاش مجدد، برنامه را باز کنید")
            }
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val views = RemoteViews(context.packageName, R.layout.widget_finance).apply {
                setTextViewText(R.id.widget_label, content.label)
                setTextViewText(R.id.widget_amount, content.amount)
                setTextViewText(R.id.widget_footer, content.footer)
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
