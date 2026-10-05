package com.personal.financemanager.sms

import com.personal.financemanager.widget.FinanceWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.data.DatabaseAccessException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                if (messages.isEmpty()) return@launch
                val sender = messages.first().displayOriginatingAddress ?: messages.first().originatingAddress ?: "unknown"
                val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
                val smsTimestamp = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
                val transaction = TransactionRepository(context).ingestSms(sender = sender, body = body, smsTimestamp = smsTimestamp)
                if (transaction != null) {
                    NotificationHelper.showReviewNotification(context, transaction)
                    FinanceWidgetProvider.refresh(context)
                }
            } catch (_: DatabaseAccessException) {
                // Do not reset the database or crash the process. The original message
                // remains in the system SMS inbox and can be imported after recovery.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
