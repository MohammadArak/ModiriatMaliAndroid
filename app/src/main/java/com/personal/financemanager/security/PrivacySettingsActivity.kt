package com.personal.financemanager.security

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

class PrivacySettingsActivity : FragmentActivity() {
    private lateinit var preferences: PrivacyPreferences
    private val refreshSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = PrivacyPreferences.get(this)
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    PrivacySettingsScreen(
                        onboarding = intent.getBooleanExtra(EXTRA_ONBOARDING, false),
                        preferences = preferences,
                        refreshKey = refreshSignal.intValue,
                        onScreenshotPolicyChanged = ::applyScreenshotPolicy,
                        onClose = ::finish
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyScreenshotPolicy()
        SyncDiagnosticsStore.get(this).refreshWorkManagerState()
        refreshSignal.intValue += 1
    }

    private fun applyScreenshotPolicy() {
        if (preferences.blockScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    companion object {
        const val EXTRA_ONBOARDING = "privacy_onboarding"
    }
}

private data class PrivacyUiState(
    val appLockEnabled: Boolean,
    val blockScreenshots: Boolean,
    val hideAmounts: Boolean,
    val storeRawSmsLocally: Boolean,
    val syncSanitizedRawSms: Boolean,
    val rawSmsRetentionDays: Int
)

@Composable
private fun PrivacySettingsScreen(
    onboarding: Boolean,
    preferences: PrivacyPreferences,
    refreshKey: Int,
    onScreenshotPolicyChanged: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(refreshKey) {
        mutableStateOf(preferences.snapshotUiState())
    }
    var retentionExpanded by remember { mutableStateOf(false) }
    var showDisableRawDialog by remember { mutableStateOf(false) }
    var showPurgeDialog by remember { mutableStateOf(false) }
    var cleaning by remember { mutableStateOf(false) }

    fun refresh() {
        state = preferences.snapshotUiState()
    }

    fun runCleanup(days: Int) {
        if (cleaning) return
        scope.launch {
            cleaning = true
            val result = withContext(Dispatchers.IO) {
                if (days == 0) RawSmsDatabaseCleaner.purgeAll(context.applicationContext)
                else RawSmsDatabaseCleaner.applyRetention(context.applicationContext, days)
            }
            cleaning = false
            Toast.makeText(
                context,
                "${result.clearedRows} رکورد پاک‌سازی شد",
                Toast.LENGTH_LONG
            ).show()
            refresh()
        }
    }

    val gateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        preferences.appLockEnabled = result.resultCode == android.app.Activity.RESULT_OK
        if (preferences.appLockEnabled) {
            AppSecurityCoordinator.markAuthenticated()
        } else {
            AppSecurityCoordinator.resetAuthentication()
        }
        refresh()
    }

    val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val authAvailable = remember(refreshKey) {
        BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }
    var diagnostics by remember(refreshKey) { mutableStateOf(SyncDiagnosticsStore.get(context).snapshot()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FinanceSizes.maxFormWidth),
            contentPadding = PaddingValues(
                start = FinanceSpacing.md,
                end = FinanceSpacing.md,
                top = FinanceSpacing.sm,
                bottom = FinanceSpacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(FinanceSpacing.md)
        ) {
            item {
                PrivacyTopBar(
                    title = if (onboarding) "کنترل حریم خصوصی" else "امنیت و حریم خصوصی",
                    subtitle = "داده مالی حساس است؛ انتخاب کن چه چیزی نمایش، ذخیره یا همگام شود.",
                    onBack = onClose
                )
            }
            item {
                PrivacyHeroCard(
                    appLockEnabled = state.appLockEnabled,
                    screenshotsBlocked = state.blockScreenshots,
                    rawSmsStored = state.storeRawSmsLocally
                )
            }
            item {
                PrivacySectionCard(
                    title = "ورود و نمایش",
                    subtitle = "کنترل دسترسی به خود برنامه و اطلاعات روی صفحه",
                    icon = Icons.Rounded.Shield
                ) {
                    PrivacySwitchRow(
                        title = "قفل برنامه",
                        subtitle = if (authAvailable) {
                            "ورود با اثر انگشت، چهره یا قفل دستگاه"
                        } else {
                            "ابتدا قفل صفحه یا بیومتریک دستگاه را فعال کن"
                        },
                        icon = Icons.Rounded.Fingerprint,
                        checked = state.appLockEnabled,
                        enabled = authAvailable,
                        onCheckedChange = { checked ->
                            if (checked) {
                                gateLauncher.launch(
                                    Intent(context, PrivacyGateActivity::class.java)
                                        .putExtra(PrivacyGateActivity.EXTRA_ENABLING, true)
                                )
                            } else {
                                preferences.appLockEnabled = false
                                AppSecurityCoordinator.resetAuthentication()
                                refresh()
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacySwitchRow(
                        title = "جلوگیری از اسکرین‌شات",
                        subtitle = "محتوای مالی در Screenshot و Recent Apps پنهان می‌شود",
                        icon = Icons.Rounded.Screenshot,
                        checked = state.blockScreenshots,
                        onCheckedChange = {
                            preferences.blockScreenshots = it
                            onScreenshotPolicyChanged()
                            refresh()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacySwitchRow(
                        title = "مخفی‌کردن مبلغ‌ها",
                        subtitle = "انتخاب پیش‌فرض برای داشبورد، گزارش‌ها و تراکنش‌ها",
                        icon = Icons.Rounded.VisibilityOff,
                        checked = state.hideAmounts,
                        onCheckedChange = {
                            preferences.hideAmounts = it
                            refresh()
                        }
                    )
                }
            }
            item {
                PrivacySectionCard(
                    title = "پیامک بانکی",
                    subtitle = "مدیریت متن خام بدون حذف اطلاعات استخراج‌شده",
                    icon = Icons.Rounded.Sms
                ) {
                    PrivacySwitchRow(
                        title = "ذخیره محلی متن خام",
                        subtitle = "برای عیب‌یابی Parser؛ خاموش‌کردن آن متن‌های قبلی را هم پاک می‌کند",
                        icon = Icons.Rounded.Sms,
                        checked = state.storeRawSmsLocally,
                        onCheckedChange = { checked ->
                            if (checked) {
                                preferences.storeRawSmsLocally = true
                                refresh()
                            } else {
                                showDisableRawDialog = true
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacySwitchRow(
                        title = "Sync نسخه پاک‌سازی‌شده",
                        subtitle = "شماره‌ها، مبلغ‌ها و کدهای حساس قبل از ارسال ماسک می‌شوند",
                        icon = Icons.Rounded.CloudSync,
                        checked = state.syncSanitizedRawSms,
                        enabled = state.storeRawSmsLocally,
                        onCheckedChange = {
                            preferences.syncSanitizedRawSms = it
                            refresh()
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(modifier = Modifier.padding(vertical = FinanceSpacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(FinanceSpacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("مدت نگهداری متن خام", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    retentionLabel(state.rawSmsRetentionDays),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box {
                                OutlinedButton(
                                    enabled = state.storeRawSmsLocally,
                                    onClick = { retentionExpanded = true }
                                ) {
                                    Text("تغییر")
                                }
                                DropdownMenu(
                                    expanded = retentionExpanded,
                                    onDismissRequest = { retentionExpanded = false }
                                ) {
                                    retentionOptions().forEach { (label, days) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                retentionExpanded = false
                                                preferences.rawSmsRetentionDays = days
                                                refresh()
                                                runCleanup(days)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    FilledTonalButton(
                        enabled = !cleaning,
                        onClick = { showPurgeDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(FinanceSpacing.xs))
                        Text(if (cleaning) "در حال پاک‌سازی…" else "پاک‌سازی فوری متن‌های خام")
                    }
                }
            }
            item {
                PrivacySectionCard(
                    title = "وضعیت همگام‌سازی",
                    subtitle = "وضعیت Worker و تعارض‌های محافظت‌شده",
                    icon = Icons.Rounded.CloudSync
                ) {
                    SyncDiagnosticsContent(diagnostics)
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                SyncDiagnosticsStore.get(context).refreshWorkManagerState()
                                delay(350)
                                diagnostics = SyncDiagnosticsStore.get(context).snapshot()
                                refresh()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(FinanceSpacing.xs))
                        Text("به‌روزرسانی وضعیت")
                    }
                }
            }
            item {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text(if (onboarding) "ادامه به برنامه" else "بستن")
                }
            }
        }
    }

    if (showDisableRawDialog) {
        AlertDialog(
            onDismissRequest = { showDisableRawDialog = false },
            title = { Text("ذخیره متن خام متوقف شود؟") },
            text = {
                Text("متن‌های خام موجود پاک می‌شوند؛ مبلغ، بانک، تاریخ و دسته‌بندی تراکنش‌ها باقی می‌مانند.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisableRawDialog = false
                        preferences.storeRawSmsLocally = false
                        refresh()
                        runCleanup(0)
                    }
                ) { Text("توقف و پاک‌سازی") }
            },
            dismissButton = {
                TextButton(onClick = { showDisableRawDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showPurgeDialog) {
        AlertDialog(
            onDismissRequest = { showPurgeDialog = false },
            title = { Text("پاک‌سازی متن خام") },
            text = { Text("این عملیات قابل بازگردانی نیست؛ تراکنش‌های استخراج‌شده حذف نمی‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPurgeDialog = false
                        runCleanup(0)
                    }
                ) { Text("پاک‌سازی") }
            },
            dismissButton = {
                TextButton(onClick = { showPurgeDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun PrivacyTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
        }
        Spacer(Modifier.width(FinanceSpacing.xs))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PrivacyHeroCard(
    appLockEnabled: Boolean,
    screenshotsBlocked: Boolean,
    rawSmsStored: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.lg)) {
            Icon(
                Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text("مرکز کنترل داده‌های حساس", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(FinanceSpacing.xs))
            Text(
                buildString {
                    append(if (appLockEnabled) "قفل برنامه فعال" else "قفل برنامه خاموش")
                    append(" · ")
                    append(if (screenshotsBlocked) "ثبت تصویر مسدود" else "ثبت تصویر مجاز")
                    append(" · ")
                    append(if (rawSmsStored) "متن خام محلی" else "بدون متن خام")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun PrivacySectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(FinanceSpacing.sm))
            content()
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(FinanceSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(FinanceSpacing.sm))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SyncDiagnosticsContent(snapshot: SyncDiagnosticsStore.Snapshot) {
    val context = LocalContext.current
    val state = when (snapshot.state) {
        "RUNNING" -> "در حال اجرا"
        "SUCCEEDED" -> "موفق"
        "RETRY" -> "در انتظار تلاش مجدد"
        "FAILED" -> "ناموفق"
        else -> "هنوز اجرا نشده"
    }
    val last = if (snapshot.finishedAt > 0L) {
        DateFormat.getDateFormat(context).format(Date(snapshot.finishedAt)) + " · " +
            DateFormat.getTimeFormat(context).format(Date(snapshot.finishedAt))
    } else {
        "—"
    }
    val rows = listOf(
        "آخرین وضعیت" to state,
        "آخرین پایان" to last,
        "مدت اجرا" to "${snapshot.durationMillis / 1000} ثانیه",
        "در صف" to snapshot.queuedCount.toString(),
        "در حال اجرا" to snapshot.runningCount.toString(),
        "ناموفق" to snapshot.failedCount.toString(),
        "تلاش مجدد" to snapshot.retryCount.toString(),
        "تعارض محافظت‌شده" to snapshot.conflictCount.toString()
    )
    rows.forEachIndexed { index, (label, value) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
        if (index != rows.lastIndex) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        }
    }
    if (snapshot.lastDetail.isNotBlank()) {
        Spacer(Modifier.height(FinanceSpacing.xs))
        Text(
            "جزئیات: ${snapshot.lastDetail}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun PrivacyPreferences.snapshotUiState() = PrivacyUiState(
    appLockEnabled = appLockEnabled,
    blockScreenshots = blockScreenshots,
    hideAmounts = hideAmounts,
    storeRawSmsLocally = storeRawSmsLocally,
    syncSanitizedRawSms = syncSanitizedRawSms,
    rawSmsRetentionDays = rawSmsRetentionDays
)

private fun retentionOptions(): List<Pair<String, Int>> = listOf(
    "اصلاً نگهداری نشود" to 0,
    "۷ روز" to 7,
    "۳۰ روز" to 30,
    "۹۰ روز" to 90,
    "تا پاک‌سازی دستی" to -1
)

private fun retentionLabel(days: Int): String = retentionOptions()
    .firstOrNull { it.second == days }
    ?.first
    ?: "$days روز"
