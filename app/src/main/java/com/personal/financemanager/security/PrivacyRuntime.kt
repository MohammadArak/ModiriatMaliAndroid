
package com.personal.financemanager.security

import android.content.Context

/** Entry point used by SMS import/receiver and sync mapping code. */
object PrivacyRuntime {
    @Volatile private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun rawSmsForLocalStorage(value: String?): String {
        val context = appContext ?: return value.orEmpty()
        val settings = PrivacyPreferences.get(context)
        return if (settings.storeRawSmsLocally && settings.rawSmsRetentionDays != 0) value.orEmpty() else ""
    }

    fun rawSmsForSync(value: String?): String {
        val context = appContext ?: return ""
        val settings = PrivacyPreferences.get(context)
        return if (settings.syncSanitizedRawSms) SensitiveDataRedactor.redactForSync(value) else ""
    }

    fun senderForSync(value: String?): String = SensitiveDataRedactor.redactSender(value)
}
