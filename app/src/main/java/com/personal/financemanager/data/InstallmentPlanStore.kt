package com.personal.financemanager.data

import android.content.Context
import androidx.core.content.edit

/**
 * The total number of instalments per plan, entered by the user. Kept on the device:
 * banks never send the plan length, and payments alone only show the paid side.
 */
class InstallmentPlanStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("installment_plans", Context.MODE_PRIVATE)

    fun totals(): Map<String, Int> = prefs.all.mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }.toMap()

    fun setTotal(seriesId: String, total: Int?) {
        prefs.edit {
            if (total == null || total <= 0) remove(seriesId) else putInt(seriesId, total)
        }
    }

    private val reminderPrefs = context.applicationContext.getSharedPreferences("installment_reminders", Context.MODE_PRIVATE)

    var remindersEnabled: Boolean
        get() = reminderPrefs.getBoolean(KEY_ENABLED, true)
        set(value) = reminderPrefs.edit { putBoolean(KEY_ENABLED, value) }

    fun sentReminderKeys(): Set<String> = reminderPrefs.getStringSet(KEY_SENT, emptySet()).orEmpty()

    /** Remembers sent reminders; keeps only the most recent ones so the set stays small. */
    fun markRemindersSent(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val next = (sentReminderKeys() + keys).toList().takeLast(MAX_SENT_KEYS).toSet()
        reminderPrefs.edit { putStringSet(KEY_SENT, next) }
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_SENT = "sent_keys"
        const val MAX_SENT_KEYS = 200
    }
}
