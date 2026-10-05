
package com.personal.financemanager.security

import android.content.Context
import android.content.SharedPreferences

/**
 * Privacy settings intentionally live outside Room so security controls can be
 * read before the database and the Compose hierarchy are created.
 */
class PrivacyPreferences private constructor(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK, false)
        set(value) = updateNotificationPrivacy(KEY_APP_LOCK, value)

    var blockScreenshots: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SCREENSHOTS, value).apply()

    var hideAmounts: Boolean
        get() = prefs.getBoolean(KEY_HIDE_AMOUNTS, false)
        set(value) = updateNotificationPrivacy(KEY_HIDE_AMOUNTS, value)

    private val appContext = context.applicationContext

    private fun updateNotificationPrivacy(key: String, enabled: Boolean) {
        synchronized(FinancialNotificationPolicy.updateLock) {
            prefs.edit().putBoolean(key, enabled).apply()
            if (enabled) {
                // Pending transactions remain in Room; only exposed notices are removed.
                runCatching { com.personal.financemanager.sms.NotificationHelper.clearFinancialNotifications(appContext) }
            }
        }
    }

    var storeRawSmsLocally: Boolean
        get() = prefs.getBoolean(KEY_STORE_RAW_SMS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_STORE_RAW_SMS, value).apply()
            if (!value) syncSanitizedRawSms = false
        }

    /** Raw text is never sent by default. When enabled, only a redacted copy is sent. */
    var syncSanitizedRawSms: Boolean
        get() = prefs.getBoolean(KEY_SYNC_RAW_SMS, false)
        set(value) = prefs.edit().putBoolean(KEY_SYNC_RAW_SMS, value && storeRawSmsLocally).apply()

    /** 0 = do not retain, -1 = keep until manual purge. */
    var rawSmsRetentionDays: Int
        get() = prefs.getInt(KEY_RETENTION_DAYS, 30)
        set(value) = prefs.edit().putInt(KEY_RETENTION_DAYS, value.coerceIn(-1, 365)).apply()

    var appLockGraceSeconds: Int
        get() = prefs.getInt(KEY_LOCK_GRACE_SECONDS, 30)
        set(value) = prefs.edit().putInt(KEY_LOCK_GRACE_SECONDS, value.coerceIn(0, 300)).apply()

    var privacyOnboardingShown: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_SHOWN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_SHOWN, value).apply()

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        private const val FILE_NAME = "privacy_and_security"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_HIDE_AMOUNTS = "hide_amounts"
        private const val KEY_STORE_RAW_SMS = "store_raw_sms_locally"
        private const val KEY_SYNC_RAW_SMS = "sync_sanitized_raw_sms"
        private const val KEY_RETENTION_DAYS = "raw_sms_retention_days"
        private const val KEY_LOCK_GRACE_SECONDS = "app_lock_grace_seconds"
        private const val KEY_ONBOARDING_SHOWN = "privacy_onboarding_shown_v1"

        @Volatile private var instance: PrivacyPreferences? = null

        fun get(context: Context): PrivacyPreferences = instance ?: synchronized(this) {
            instance ?: PrivacyPreferences(context).also { instance = it }
        }
    }
}
