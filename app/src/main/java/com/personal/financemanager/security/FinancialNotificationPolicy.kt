package com.personal.financemanager.security

/** Launcher and notifications stay private even during the app-lock grace period. */
internal object FinancialNotificationPolicy {
    val updateLock = Any()
    fun showDetails(appLockEnabled: Boolean, hideAmounts: Boolean): Boolean =
        !appLockEnabled && !hideAmounts
}
