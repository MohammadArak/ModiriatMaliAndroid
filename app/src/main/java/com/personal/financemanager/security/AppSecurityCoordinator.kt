
package com.personal.financemanager.security

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean

object AppSecurityCoordinator {
    private val gateVisible = AtomicBoolean(false)
    @Volatile private var authenticatedInProcess = false
    @Volatile private var lastBackgroundAt = 0L

    fun shouldAuthenticate(settings: PrivacyPreferences): Boolean {
        if (!settings.appLockEnabled) return false
        if (!authenticatedInProcess) return true
        val backgroundAt = lastBackgroundAt
        if (backgroundAt == 0L) return false
        val graceMillis = settings.appLockGraceSeconds.toLong() * 1_000L
        return SystemClock.elapsedRealtime() - backgroundAt > graceMillis
    }

    fun beginGate(): Boolean = gateVisible.compareAndSet(false, true)
    fun cancelGate() { gateVisible.set(false) }
    fun markAuthenticated() {
        authenticatedInProcess = true
        lastBackgroundAt = 0L
        gateVisible.set(false)
    }
    fun markBackgrounded() { lastBackgroundAt = SystemClock.elapsedRealtime() }
    fun resetAuthentication() {
        authenticatedInProcess = false
        lastBackgroundAt = 0L
    }
}
