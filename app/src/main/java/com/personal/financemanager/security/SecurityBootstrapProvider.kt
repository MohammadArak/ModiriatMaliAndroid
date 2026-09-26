
package com.personal.financemanager.security

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.database.Cursor
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class SecurityBootstrapProvider : ContentProvider() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cleanupExecutor = Executors.newSingleThreadExecutor()
    private val cleanupRunning = AtomicBoolean(false)
    private var startedActivities = 0

    override fun onCreate(): Boolean {
        val appContext = context?.applicationContext ?: return false
        PrivacyRuntime.initialize(appContext)
        val application = appContext as? Application ?: return true
        application.registerActivityLifecycleCallbacks(callbacks)
        registerPrivacyShortcut(appContext)
        scheduleCleanup(appContext)
        SyncDiagnosticsStore.get(appContext).refreshWorkManagerState()
        return true
    }

    private val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, state: Bundle?) { applySecureFlag(activity) }
        override fun onActivityStarted(activity: Activity) {
            startedActivities += 1
            applySecureFlag(activity)
        }
        override fun onActivityResumed(activity: Activity) {
            applySecureFlag(activity)
            val appContext = activity.applicationContext
            scheduleCleanup(appContext)
            SyncDiagnosticsStore.get(appContext).refreshWorkManagerState()
            // Only the gate itself is exempt. Privacy settings can be opened straight from the
            // launcher shortcut and can turn the lock off, so it must sit behind the gate too.
            if (activity is PrivacyGateActivity) return
            val settings = PrivacyPreferences.get(appContext)
            when {
                AppSecurityCoordinator.shouldAuthenticate(settings) -> launchGate(activity)
                !settings.privacyOnboardingShown -> {
                    settings.privacyOnboardingShown = true
                    mainHandler.post {
                        activity.startActivity(Intent(activity, PrivacySettingsActivity::class.java).putExtra(PrivacySettingsActivity.EXTRA_ONBOARDING, true))
                    }
                }
            }
        }
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) {
            startedActivities = (startedActivities - 1).coerceAtLeast(0)
            if (startedActivities == 0) AppSecurityCoordinator.markBackgrounded()
        }
        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private fun launchGate(activity: Activity) {
        if (!AppSecurityCoordinator.beginGate()) return
        mainHandler.post {
            runCatching {
                activity.startActivity(
                    Intent(activity, PrivacyGateActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                )
            }.onFailure { AppSecurityCoordinator.cancelGate() }
        }
    }

    private fun applySecureFlag(activity: Activity) {
        val block = PrivacyPreferences.get(activity).blockScreenshots
        if (block) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun scheduleCleanup(context: Context) {
        if (!cleanupRunning.compareAndSet(false, true)) return
        cleanupExecutor.execute {
            try {
                val settings = PrivacyPreferences.get(context)
                if (!settings.storeRawSmsLocally) RawSmsDatabaseCleaner.purgeAll(context)
                else RawSmsDatabaseCleaner.applyRetention(context, settings.rawSmsRetentionDays)
            } finally { cleanupRunning.set(false) }
        }
    }

    private fun registerPrivacyShortcut(context: Context) {
        runCatching {
            val manager = context.getSystemService(ShortcutManager::class.java) ?: return
            val intent = Intent(context, PrivacySettingsActivity::class.java).setAction(Intent.ACTION_VIEW)
            val builder = ShortcutInfo.Builder(context, "privacy-security")
                .setShortLabel("حریم خصوصی")
                .setLongLabel("امنیت و حریم خصوصی")
                .setIntent(intent)
            val iconRes = context.applicationInfo.icon
            if (iconRes != 0) builder.setIcon(Icon.createWithResource(context, iconRes))
            manager.dynamicShortcuts = listOf(builder.build())
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
