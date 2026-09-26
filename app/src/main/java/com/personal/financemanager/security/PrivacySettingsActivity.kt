package com.personal.financemanager.security

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.personal.financemanager.R
import com.personal.financemanager.ui.FinanceCard
import com.personal.financemanager.ui.FinanceIconTile
import com.personal.financemanager.ui.MoneyFormatter
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.personal.financemanager.ui.theme.FinanceSpacing
import java.util.Date
import java.util.concurrent.Executors

class PrivacySettingsActivity : FragmentActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var preferences: PrivacyPreferences

    /** Bumped after every preference change so the Compose UI re-reads [preferences]. */
    private var revision by mutableIntStateOf(0)
    private var diagnostics by mutableStateOf("")
    private var pendingDialog by mutableStateOf<SettingsDialog?>(null)

    private val enableLock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        preferences.appLockEnabled = result.resultCode == RESULT_OK
        if (preferences.appLockEnabled) AppSecurityCoordinator.markAuthenticated() else AppSecurityCoordinator.resetAuthentication()
        revision++
    }

    // Turning the lock off is a security downgrade: confirm identity first, even when the
    // settings screen is already open (e.g. left in the foreground on an unlocked phone).
    private val disableLock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            preferences.appLockEnabled = false
            AppSecurityCoordinator.resetAuthentication()
        }
        revision++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = PrivacyPreferences.get(this)
        val onboarding = intent.getBooleanExtra(EXTRA_ONBOARDING, false)
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    // Reading `revision` subscribes this scope to preference changes.
                    revision
                    SettingsScreen(onboarding = onboarding)
                    pendingDialog?.let { dialog -> ConfirmDialog(dialog) }
                }
            }
        }
        refreshDiagnostics()
        applyScreenshotPolicy()
    }

    override fun onResume() {
        super.onResume()
        applyScreenshotPolicy()
        SyncDiagnosticsStore.get(this).refreshWorkManagerState()
        window.decorView.postDelayed({ refreshDiagnostics() }, 250)
    }

    override fun onPause() {
        super.onPause()
        // Lock / hide-amounts decide whether the widget may show figures.
        com.personal.financemanager.widget.FinanceWidgetProvider.refresh(this)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    @Composable
    private fun SettingsScreen(onboarding: Boolean) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val authAvailable = BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.safeDrawingPadding(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = FinanceSpacing.xs, end = FinanceSpacing.sectionHorizontal, top = FinanceSpacing.md),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!onboarding) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (onboarding) "کنترل حریم خصوصی" else "امنیت و حریم خصوصی",
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                "روی همه صفحه‌ها، ورود پیامک و همگام‌سازی اعمال می‌شود. متن خام پیامک به‌صورت پیش‌فرض به سرور نمی‌رود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item {
                    Section(Icons.Rounded.Lock, "ورود و نمایش") {
                        ToggleRow(
                            title = "قفل برنامه",
                            subtitle = if (authAvailable) "بازکردن برنامه با بیومتریک یا قفل دستگاه"
                            else "ابتدا قفل صفحه یا اثر انگشت را در تنظیمات اندروید فعال کنید",
                            checked = preferences.appLockEnabled,
                            enabled = authAvailable
                        ) { checked ->
                            val gate = Intent(this@PrivacySettingsActivity, PrivacyGateActivity::class.java)
                                .putExtra(PrivacyGateActivity.EXTRA_ENABLING, true)
                            if (checked) enableLock.launch(gate) else disableLock.launch(gate)
                        }
                        Divider()
                        ToggleRow(
                            title = "جلوگیری از اسکرین‌شات",
                            subtitle = "صفحه‌های برنامه در اسکرین‌شات و فهرست برنامه‌های اخیر دیده نمی‌شوند",
                            checked = preferences.blockScreenshots
                        ) { checked ->
                            preferences.blockScreenshots = checked
                            applyScreenshotPolicy()
                            revision++
                        }
                        Divider()
                        ToggleRow(
                            title = "مخفی‌کردن مبلغ‌ها",
                            subtitle = "برنامه با مبلغ‌های پنهان باز می‌شود؛ با دکمه چشم موقتاً نمایش داده می‌شوند",
                            checked = preferences.hideAmounts
                        ) { checked ->
                            preferences.hideAmounts = checked
                            revision++
                        }
                    }
                }
                item {
                    Section(Icons.Rounded.Sms, "متن خام پیامک") {
                        ToggleRow(
                            title = "ذخیره محلی متن خام",
                            subtitle = "برای بررسی تشخیص پیامک؛ با خاموش‌کردن، متن‌های قبلی هم پاک می‌شوند",
                            checked = preferences.storeRawSmsLocally
                        ) { checked ->
                            if (checked) {
                                preferences.storeRawSmsLocally = true
                                revision++
                            } else {
                                pendingDialog = SettingsDialog.DISABLE_RAW_SMS
                            }
                        }
                        Divider()
                        ToggleRow(
                            title = "ارسال نسخه پاک‌سازی‌شده در همگام‌سازی",
                            subtitle = "پیش‌فرض خاموش؛ شماره‌ها، مبلغ‌ها و کدها قبل از ارسال ماسک می‌شوند",
                            checked = preferences.syncSanitizedRawSms,
                            enabled = preferences.storeRawSmsLocally
                        ) { checked ->
                            preferences.syncSanitizedRawSms = checked
                            revision++
                        }
                        Divider()
                        Text(
                            "مدت نگهداری متن خام",
                            modifier = Modifier.padding(top = FinanceSpacing.sm, bottom = FinanceSpacing.xxs),
                            style = MaterialTheme.typography.titleSmall
                        )
                        RETENTION_OPTIONS.forEach { (days, label) ->
                            val selected = preferences.rawSmsRetentionDays == days
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .selectable(selected = selected, role = Role.RadioButton) {
                                        preferences.rawSmsRetentionDays = days
                                        runCleanup(days)
                                        revision++
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(FinanceSpacing.xs))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(FinanceSpacing.xs))
                        OutlinedButton(
                            onClick = { pendingDialog = SettingsDialog.PURGE },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("پاک‌سازی فوری همه متن‌های خام") }
                    }
                }
                item {
                    Section(Icons.Rounded.CloudSync, "وضعیت همگام‌سازی") {
                        Text(
                            diagnostics,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(FinanceSpacing.sm))
                        OutlinedButton(
                            onClick = {
                                SyncDiagnosticsStore.get(this@PrivacySettingsActivity).refreshWorkManagerState()
                                window.decorView.postDelayed({ refreshDiagnostics() }, 300)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("به‌روزرسانی وضعیت") }
                        Spacer(Modifier.height(FinanceSpacing.xs))
                        Text(
                            "ویرایش محلی که حین ارسال تغییر کند در صف می‌ماند و دوباره ارسال می‌شود؛ داده محلی بی‌صدا از دست نمی‌رود.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onboarding) {
                    item {
                        Button(
                            onClick = { finish() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = FinanceSpacing.pageHorizontal)
                                .heightIn(min = 52.dp)
                        ) { Text(getString(R.string.privacy_continue)) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Section(icon: ImageVector, title: String, content: @Composable () -> Unit) {
        FinanceCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinanceSpacing.pageHorizontal)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FinanceIconTile(icon = icon, contentDescription = null)
                Spacer(Modifier.width(FinanceSpacing.sm))
                Text(title, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
            content()
        }
    }

    @Composable
    private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

    @Composable
    private fun ToggleRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        enabled: Boolean = true,
        onChange: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
                .padding(vertical = FinanceSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(FinanceSpacing.sm))
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }

    @Composable
    private fun ConfirmDialog(dialog: SettingsDialog) {
        AlertDialog(
            onDismissRequest = { pendingDialog = null },
            title = { Text(dialog.title) },
            text = { Text(dialog.message) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDialog = null
                    if (dialog == SettingsDialog.DISABLE_RAW_SMS) preferences.storeRawSmsLocally = false
                    runCleanup(0)
                    revision++
                }) { Text(dialog.confirmLabel) }
            },
            dismissButton = { TextButton(onClick = { pendingDialog = null }) { Text("انصراف") } }
        )
    }

    private fun runCleanup(days: Int) {
        executor.execute {
            val result = if (days == 0) RawSmsDatabaseCleaner.purgeAll(applicationContext)
            else RawSmsDatabaseCleaner.applyRetention(applicationContext, days)
            runOnUiThread {
                Toast.makeText(
                    this,
                    "${MoneyFormatter.toPersianDigits(result.clearedRows.toString())} رکورد پاک‌سازی شد",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun refreshDiagnostics() {
        val snapshot = SyncDiagnosticsStore.get(this).snapshot()
        val state = when (snapshot.state) {
            "RUNNING" -> "در حال اجرا"
            "SUCCEEDED" -> "موفق"
            "RETRY" -> "در انتظار تلاش مجدد"
            "FAILED" -> "ناموفق"
            else -> "هنوز اجرا نشده"
        }
        val last = if (snapshot.finishedAt > 0) {
            DateFormat.getDateFormat(this).format(Date(snapshot.finishedAt)) + " " +
                DateFormat.getTimeFormat(this).format(Date(snapshot.finishedAt))
        } else {
            "—"
        }
        diagnostics = MoneyFormatter.toPersianDigits(buildString {
            append("آخرین وضعیت: $state\n")
            append("آخرین پایان: $last\n")
            append("مدت اجرا: ${snapshot.durationMillis / 1000} ثانیه\n")
            append("در صف: ${snapshot.queuedCount} · در حال اجرا: ${snapshot.runningCount} · ناموفق: ${snapshot.failedCount}\n")
            append("تلاش مجدد: ${snapshot.retryCount} · تعارض محافظت‌شده: ${snapshot.conflictCount}")
            if (snapshot.lastDetail.isNotBlank()) append("\nجزئیات: ${snapshot.lastDetail}")
        })
    }

    private fun applyScreenshotPolicy() {
        if (preferences.blockScreenshots) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private enum class SettingsDialog(val title: String, val message: String, val confirmLabel: String) {
        DISABLE_RAW_SMS(
            "توقف ذخیره متن خام؟",
            "متن‌های خام موجود پاک می‌شوند. اطلاعات استخراج‌شده تراکنش‌ها باقی می‌مانند.",
            "توقف و پاک‌سازی"
        ),
        PURGE(
            "پاک‌سازی متن خام",
            "این عملیات قابل بازگردانی نیست؛ تراکنش‌های استخراج‌شده حذف نمی‌شوند.",
            "پاک‌سازی"
        )
    }

    companion object {
        const val EXTRA_ONBOARDING = "privacy_onboarding"

        private val RETENTION_OPTIONS = listOf(
            0 to "اصلاً نگهداری نشود",
            7 to "۷ روز",
            30 to "۳۰ روز",
            90 to "۹۰ روز",
            -1 to "تا پاک‌سازی دستی"
        )
    }
}
