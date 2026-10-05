package com.personal.financemanager.sms

import com.personal.financemanager.widget.FinanceWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.data.DatabaseAccessException
import com.personal.financemanager.security.FinancialNotificationPolicy
import com.personal.financemanager.security.PrivacyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Handles "تأیید: <دسته>" on the review notification without opening the app. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CONFIRM) return
        val transactionId = intent.getStringExtra(NotificationHelper.EXTRA_TRANSACTION_ID) ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Also guard stale PendingIntents created before a privacy change.
                val privacy = PrivacyPreferences.get(context)
                if (!FinancialNotificationPolicy.showDetails(privacy.appLockEnabled, privacy.hideAmounts)) return@launch
                if (TransactionRepository(context).confirmSuggestion(transactionId)) {
                    NotificationManagerCompat.from(context).cancel(NotificationHelper.notificationId(transactionId))
                    FinanceWidgetProvider.refresh(context)
                }
            } catch (_: DatabaseAccessException) {
                // Leave the transaction pending until database access is recovered.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_CONFIRM = "com.personal.financemanager.action.CONFIRM_SUGGESTION"
    }
}
