package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.sms.SmsImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun FinanceSettingsScreen(
    vm: FinanceViewModel,
    patterns: List<SmsPatternEntity>,
    learningRules: List<LearningRuleEntity>,
    initialUrl: String,
    hasSavedKey: Boolean,
    lastSyncAt: Long,
    lastError: String?,
    pendingSync: Int,
    importRequested: Boolean = false,
    onImportRequestHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    var apiKey by remember { mutableStateOf("") }
    var importStatus by rememberSaveable { mutableStateOf<String?>(null) }
    var serverStatus by rememberSaveable { mutableStateOf<String?>(null) }
    var serverStatusIsError by rememberSaveable { mutableStateOf(false) }
    var showSmsLab by rememberSaveable { mutableStateOf(false) }
    var showClearServerConfirm by remember { mutableStateOf(false) }
    var importAfterPermission by remember { mutableStateOf(false) }
    var importing by rememberSaveable { mutableStateOf(false) }
    var hasReadSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasReceiveSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val hasSmsPermission = hasReadSmsPermission && hasReceiveSmsPermission
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun importInbox() {
        if (importing) return
        scope.launch {
            importing = true
            try {
                val imported = withContext(Dispatchers.IO) { SmsImporter.importInbox(context) }
                importStatus = buildString {
                    append("از ${MoneyFormatter.toPersianDigits(imported.scanned.toString())} پیامک، ")
                    append("${MoneyFormatter.toPersianDigits(imported.imported.toString())} تراکنش جدید ثبت شد")
                    if (imported.duplicates > 0) {
                        append("؛ ${MoneyFormatter.toPersianDigits(imported.duplicates.toString())} مورد تکراری بود")
                    }
                    if (imported.contextMessages > 0) {
                        append("؛ ${MoneyFormatter.toPersianDigits(imported.contextMessages.toString())} پیام تکمیلی پردازش شد")
                    }
                    if (imported.ignoredByRuleOrSafety > 0) {
                        append("؛ ${MoneyFormatter.toPersianDigits(imported.ignoredByRuleOrSafety.toString())} پیام امنیتی یا مستثنا نادیده گرفته شد")
                    }
                    if (imported.unrecognizedFinancial > 0) {
                        append("؛ ${MoneyFormatter.toPersianDigits(imported.unrecognizedFinancial.toString())} پیام مالی نیازمند الگو است")
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                importStatus = "ورود پیامک‌ها انجام نشد: ${error.message ?: "دسترسی یا Inbox را بررسی کن"}"
            } finally {
                importing = false
            }
        }
    }


    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val shouldImport = importAfterPermission
        hasReadSmsPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        hasReceiveSmsPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        when {
            hasReadSmsPermission && shouldImport -> importInbox()
            shouldImport -> importStatus = "برای وارد کردن تاریخچه، مجوز خواندن پیامک لازم است"
        }
        importAfterPermission = false
    }
    val smsPermissions = arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotificationPermission = granted }

    LaunchedEffect(importRequested) {
        if (importRequested) {
            if (hasReadSmsPermission) {
                importInbox()
            } else {
                importAfterPermission = true
                permissionLauncher.launch(arrayOf(Manifest.permission.READ_SMS))
            }
            onImportRequestHandled()
        }
    }

    BackHandler(enabled = showSmsLab) {
        showSmsLab = false
    }

    if (showSmsLab) {
        FinanceSmsLabScreen(
            vm = vm,
            patterns = patterns,
            learningRules = learningRules,
            hasReadSmsPermission = hasReadSmsPermission,
            onRequestReadPermission = {
                permissionLauncher.launch(arrayOf(Manifest.permission.READ_SMS))
            },
            onBack = { showSmsLab = false }
        )
        return
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        item { FinanceHeader("تنظیمات", "کنترل دسترسی‌ها، پیامک، پشتیبان و همگام‌سازی") }
        item {
            SettingsOverviewCard(
                hasSmsPermission = hasSmsPermission,
                hasNotificationPermission = hasNotificationPermission,
                lastSyncAt = lastSyncAt,
                lastError = lastError,
                pendingSync = pendingSync
            )
            Spacer(Modifier.height(18.dp))
        }
        item {
            FinanceSection(
                title = "امنیت و داده",
                subtitle = "حریم خصوصی، پشتیبان رمزگذاری‌شده و خروجی فایل"
            )
            PrivacySecuritySettingsEntry()
            Spacer(Modifier.height(10.dp))
            DataPortabilitySettingsEntry()
            Spacer(Modifier.height(18.dp))
        }
        item {
            FinanceSection(
                title = "پیامک و اتوماسیون",
                subtitle = "دسترسی‌ها، ورود پیامک‌های قبلی و یادگیری الگوها"
            )
        }

        item {
            FinanceSettingCard(
                title = "دسترسی پیامک",
                subtitle = "برای ثبت خودکار تراکنش‌های بانکی"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (hasReadSmsPermission) "خواندن تاریخچه پیامک فعال است" else "خواندن تاریخچه پیامک غیرفعال است",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasReadSmsPermission) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (hasReceiveSmsPermission) "ثبت خودکار پیامک‌های جدید فعال است" else "ثبت خودکار پیامک‌های جدید غیرفعال است",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasReceiveSmsPermission) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        if (!hasSmsPermission) {
                            Button(onClick = { permissionLauncher.launch(smsPermissions) }) {
                                Text("فعال‌سازی کامل")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        if (Build.VERSION.SDK_INT >= 33) {
            item {
                FinanceSettingCard(
                    title = "اعلان بررسی تراکنش",
                    subtitle = "بعد از دریافت پیامک بانکی، برای تأیید دسته و دلیل بهت یادآوری می‌کند"
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (hasNotificationPermission) "اعلان‌ها فعال‌اند" else "اعلان‌ها غیرفعال‌اند",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasNotificationPermission) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        if (!hasNotificationPermission) {
                            OutlinedButton(
                                onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                            ) { Text("فعال‌سازی") }
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
            }
        }

        item {
            FinanceSettingCard(
                title = "وارد کردن پیامک‌های قبلی",
                subtitle = "تاریخچه مالی را از Inbox گوشی بساز"
            ) {
                OutlinedButton(
                    enabled = !importing,
                    onClick = {
                        if (!hasReadSmsPermission) {
                            importAfterPermission = true
                            permissionLauncher.launch(arrayOf(Manifest.permission.READ_SMS))
                        } else {
                            importInbox()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (importing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("در حال بررسی Inbox…")
                    } else {
                        Text("وارد کردن پیامک‌های ۳۰ روز اخیر")
                    }
                }
                importStatus?.let {
                    val failed = it.startsWith("ورود پیامک‌ها انجام نشد")
                    Text(
                        it,
                        modifier = Modifier.padding(top = 7.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            FinanceSettingCard(
                title = "مرکز پیامک و آموزش",
                subtitle = "گزارش پیام‌های ناشناخته، تست الگو و مدیریت یادگیری"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingStatusPill(
                        label = "${MoneyFormatter.toPersianDigits(patterns.count { it.enabled }.toString())} الگوی فعال",
                        active = patterns.any { it.enabled },
                        modifier = Modifier.weight(1f)
                    )
                    SettingStatusPill(
                        label = "${MoneyFormatter.toPersianDigits(learningRules.size.toString())} یادگیری",
                        active = learningRules.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Inbox را تحلیل کن، علت رد هر پیام مالی را ببین و قبل از ذخیره، الگو را روی همان نمونه آزمایش کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showSmsLab = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" باز کردن مرکز پیامک")
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            FinanceSettingCard(
                title = "همگام‌سازی و پشتیبان‌گیری",
                subtitle = "نسخه امن اطلاعات روی سرور شخصی؛ داده اصلی روی گوشی می‌ماند"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("آدرس HTTPS سرور") },
                        supportingText = {
                            if (url.isNotBlank() && !url.trim().startsWith("https://", ignoreCase = true)) {
                                Text("برای همگام‌سازی امن، آدرس باید با https:// شروع شود")
                            }
                        },
                        isError = url.isNotBlank() && !url.trim().startsWith("https://", ignoreCase = true),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(if (hasSavedKey) "API Key جدید (اختیاری)" else "API Key") },
                        supportingText = {
                            if (hasSavedKey && apiKey.isBlank()) Text("کلید ذخیره‌شده امن باقی می‌ماند")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(16.dp)
                    )
                    val httpsValid = url.trim().startsWith("https://", ignoreCase = true)
                    val serverInputValid = httpsValid && (hasSavedKey || apiKey.isNotBlank())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = serverInputValid,
                            onClick = {
                                vm.saveServer(url.trim(), apiKey)
                                apiKey = ""
                                serverStatus = "تنظیمات سرور ذخیره شد"
                                serverStatusIsError = false
                            }
                        ) { Text("ذخیره") }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            enabled = serverInputValid,
                            onClick = {
                                vm.saveServer(url.trim(), apiKey)
                                apiKey = ""
                                vm.testServer { ok, message ->
                                    serverStatus = message
                                    serverStatusIsError = !ok
                                }
                            }
                        ) { Text("تست اتصال") }
                    }
                    FilledTonalButton(
                        onClick = vm::syncNow,
                        enabled = httpsValid && hasSavedKey,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" همگام‌سازی اکنون")
                    }
                    if (hasSavedKey || initialUrl.isNotBlank()) {
                        TextButton(
                            onClick = { showClearServerConfirm = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("قطع اتصال و حذف کلید ذخیره‌شده", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    val syncedBefore = lastSyncAt > 0L
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (syncedBefore && lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (syncedBefore && lastError == null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                when {
                                    lastError != null -> "همگام‌سازی نیازمند بررسی است"
                                    syncedBefore -> "همگام‌سازی فعال است"
                                    else -> "هنوز همگام‌سازی موفق ثبت نشده"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (syncedBefore) "آخرین موفق: ${formatSyncTimestamp(lastSyncAt)}"
                                else "بعد از ذخیره سرور، تست اتصال را اجرا کن",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pendingSync > 0) {
                                Text(
                                    "${MoneyFormatter.toPersianDigits(pendingSync.toString())} تراکنش منتظر همگام‌سازی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    serverStatus?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (serverStatusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    lastError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

    }

    if (showClearServerConfirm) {
        AlertDialog(
            onDismissRequest = { showClearServerConfirm = false },
            title = { Text("اتصال سرور قطع شود؟") },
            text = { Text("آدرس، API Key رمزگذاری‌شده و وضعیت همگام‌سازی از این گوشی پاک می‌شود؛ داده‌های محلی حذف نمی‌شوند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.clearServer()
                        url = ""
                        apiKey = ""
                        serverStatus = "اتصال سرور پاک شد"
                        serverStatusIsError = false
                        showClearServerConfirm = false
                    }
                ) { Text("قطع اتصال", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearServerConfirm = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SettingsOverviewCard(
    hasSmsPermission: Boolean,
    hasNotificationPermission: Boolean,
    lastSyncAt: Long,
    lastError: String?,
    pendingSync: Int
) {
    val syncHealthy = lastSyncAt > 0L && lastError == null
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = androidx.compose.ui.graphics.Color.Transparent
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "وضعیت برنامه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    when {
                        lastError != null -> "همگام‌سازی نیازمند بررسی است"
                        syncHealthy && pendingSync > 0 -> "${MoneyFormatter.toPersianDigits(pendingSync.toString())} مورد منتظر همگام‌سازی"
                        syncHealthy -> "همگام‌سازی سالم و آماده است"
                        else -> "همگام‌سازی هنوز تنظیم نشده"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingStatusPill(
                label = if (hasSmsPermission) "پیامک آماده" else "پیامک غیرفعال",
                active = hasSmsPermission,
                modifier = Modifier.weight(1f)
            )
            SettingStatusPill(
                label = if (hasNotificationPermission) "اعلان آماده" else "اعلان غیرفعال",
                active = hasNotificationPermission,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SettingStatusPill(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val semantic = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) semantic.successContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (active) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FinanceSettingCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val icon = when {
        title.contains("سرور") || title.contains("همگام") -> Icons.Rounded.CloudDone
        title.contains("یادگیری") -> Icons.Rounded.AutoAwesome
        title.contains("الگو") -> Icons.Rounded.Add
        title.contains("پیامک") -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Sync
    }
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(icon = icon, contentDescription = null, tone = FinanceTone.PRIMARY)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

private fun formatSyncTimestamp(timestamp: Long): String {
    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(timestamp).atZone(zone)
    return "${PersianDateFormatter.format(zoned.toLocalDate())}، ${PersianDateFormatter.timeLabel(timestamp, zone)}"
}
