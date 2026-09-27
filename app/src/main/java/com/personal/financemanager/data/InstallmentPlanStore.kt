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
}
