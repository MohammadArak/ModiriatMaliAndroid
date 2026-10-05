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
import com.personal.financemanager.ui.theme.FinanceSpacing
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import kotlinx.coroutines.Job
import com.personal.financemanager.sms.SmsImportPlan
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.FilterChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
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
    var serverSaving by remember { mutableStateOf(false) }
    var showSmsLab by rememberSaveable { mutableStateOf(false) }
    var smsLabReport by remember { mutableStateOf<com.personal.financemanager.sms.SmsInboxReport?>(null) }
    var section by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var showClearServerConfirm by remember { mutableStateOf(false) }
    var importAfterPermission by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var importPlan by remember { mutableStateOf<SmsImportPlan?>(null) }
    var importProgress by remember { mutableStateOf<SmsImporter.Progress?>(null) }
    var importDays by rememberSaveable { mutableStateOf(30) }
    var preparingImport by remember { mutableStateOf(false) }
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
        importing = true
        preparingImport = true
        importPlan = null
        importProgress = null
        importStatus = null
        importJob = scope.launch {
            try {
                importPlan = withContext(Dispatchers.IO) { SmsImporter.prepare(context, importDays) }
            } catch (error: CancellationException) {
                importStatus = "بررسی لغو شد؛ پیامکی از این بررسی ثبت نشد"
                throw error
            } catch (error: Exception) {
                importStatus = "ورود پیامک‌ها انجام نشد: مجوز خواندن و دسترسی به صندوق پیامک را بررسی کن"
            } finally {
                importing = false
                preparingImport = false
            }
        }
    }

    fun confirmImport(plan: SmsImportPlan) {
        if (importing) return
        importPlan = null
        importing = true
        preparingImport = false
        importJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    SmsImporter.importPrepared(context, plan) { progress ->
                        withContext(Dispatchers.Main) { importProgress = progress }
                    }
                }
                importStatus = "${MoneyFormatter.toPersianDigits(result.scanned.toString())} پیامک پردازش شد؛ " +
                    "${MoneyFormatter.toPersianDigits(result.imported.toString())} تراکنش جدید، " +
                    "${MoneyFormatter.toPersianDigits(result.duplicates.toString())} مورد قبلاً ثبت‌شده، " +
                    "${MoneyFormatter.toPersianDigits(result.contextMessages.toString())} پیام تکمیلی و " +
                    "${MoneyFormatter.toPersianDigits(result.unrecognizedFinancial.toString())} پیام نیازمند بررسی"
            } catch (error: CancellationException) {
                importStatus = "پردازش متوقف شد؛ رکوردهای ثبت‌شده حفظ شدند. ادامهٔ خواندن، آن‌ها را دوباره ثبت نمی‌کند."
                throw error
            } catch (error: Exception) {
                importStatus = if (error is com.personal.financemanager.sms.SmsPreviewChangedException) {
                    "ورود پیامک‌ها انجام نشد: صندوق یا الگوها تغییر کرده‌اند؛ پیش‌نمایش را دوباره بگیر"
                } else {
                    "ورود پیامک‌ها انجام نشد: ممکن است بخشی ثبت شده باشد؛ دسترسی را بررسی کن و دوباره پیش‌نمایش بگیر"
                }
            } finally { importing = false }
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
            // Show the import card so its progress and result are visible.
            section = SettingsSection.SMS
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
        smsLabReport = null
    }
    BackHandler(enabled = !showSmsLab && section != null) {
        section = null
    }

    BackHandler(enabled = importing) { importJob?.cancel() }
    importPlan?.let { plan ->
        SmsImportPreviewDialog(plan.report,
            "از ${PersianDateFormatter.dateTimeLabel(plan.since)} تا ${PersianDateFormatter.dateTimeLabel(plan.until)}",
            onConfirm = { confirmImport(plan) }, onDismiss = { importPlan = null },
            onReviewUnknown = { smsLabReport = plan.report; importPlan = null; showSmsLab = true })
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
            onBack = { showSmsLab = false; smsLabReport = null },
            daysBack = smsLabReport?.daysBack ?: importDays,
            initialReport = smsLabReport
        )
        return
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        when (section) {
            SettingsSection.SMS -> {
                item { SettingsSubHeader("پیامک و اعلان‌ها", "دسترسی‌ها و وارد کردن پیامک‌های قبلی") { section = null } }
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
                    subtitle = "تاریخچه مالی را از صندوق پیامک گوشی بساز"
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 30, 90, 365).forEach { days ->
                            FilterChip(selected = importDays == days, enabled = !importing,
                                onClick = { importDays = days; importPlan = null },
                                label = { Text("${MoneyFormatter.toPersianDigits(days.toString())} روز") })
                        }
                    }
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
                            Text(if (preparingImport) "در حال آماده‌کردن پیش‌نمایش…" else "در حال پردازش پیامک‌ها…")
                        } else {
                            Text("پیش‌نمایش پیامک‌های ${MoneyFormatter.toPersianDigits(importDays.toString())} روز اخیر")
                        }
                    }
                    if (importing) {
                        importProgress?.let { progress ->
                            Text("${MoneyFormatter.toPersianDigits(progress.scanned.toString())} از ${MoneyFormatter.toPersianDigits(progress.total.toString())} پیامک پردازش شد",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { importJob?.cancel() }) { Text(if (preparingImport) "لغو بررسی" else "توقف پردازش") }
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

            }
            SettingsSection.SYNC -> {
                item { SettingsSubHeader("همگام‌سازی", "نسخه امن اطلاعات روی سرور شخصی؛ داده اصلی روی گوشی می‌ماند") { section = null } }
            item {
                FinanceSettingCard(
                    title = "سرور شخصی",
                    subtitle = "نسخه امن اطلاعات روی سرور شخصی؛ داده اصلی روی گوشی می‌ماند"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            enabled = !serverSaving,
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
                            enabled = !serverSaving,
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
                                enabled = serverInputValid && !serverSaving,
                                onClick = {
                                    serverSaving = true
                                    vm.saveServer(url.trim(), apiKey) { ok, message ->
                                        if (ok) apiKey = ""
                                        serverStatus = message
                                        serverStatusIsError = !ok
                                        serverSaving = false
                                    }
                                }
                            ) { Text("ذخیره") }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                enabled = serverInputValid && !serverSaving,
                                onClick = {
                                    serverSaving = true
                                    vm.saveServer(url.trim(), apiKey) { saved, saveMessage ->
                                        if (!saved) {
                                            serverStatus = saveMessage
                                            serverStatusIsError = true
                                            serverSaving = false
                                        } else {
                                            apiKey = ""
                                            vm.testServer { ok, message ->
                                                serverStatus = message
                                                serverStatusIsError = !ok
                                                serverSaving = false
                                            }
                                        }
                                    }
                                }
                            ) { Text("تست اتصال") }
                        }
                        FilledTonalButton(
                            onClick = vm::syncNow,
                            enabled = httpsValid && hasSavedKey && !serverSaving,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" همگام‌سازی اکنون")
                        }
                        OutlinedButton(
                            onClick = {
                                context.startActivity(android.content.Intent(context,
                                    com.personal.financemanager.sync.SyncConflictsActivity::class.java))
                            },
                            enabled = httpsValid && hasSavedKey && !serverSaving,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("بررسی تعارض‌ها و انتخاب نسخه") }
                        if (hasSavedKey || initialUrl.isNotBlank()) {
                            TextButton(
                                onClick = { showClearServerConfirm = true },
                                enabled = !serverSaving,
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
            SettingsSection.BACKUP -> {
                item { SettingsSubHeader("پشتیبان و خروجی", "فایل پشتیبان رمزگذاری‌شده و خروجی اکسل") { section = null } }
                item { DataPortabilitySettingsEntry() }
            }
            null -> {
                item { FinanceHeader("تنظیمات", "") }
                item {
                    SettingsOverviewCard(
                        hasSmsPermission = hasSmsPermission,
                        hasNotificationPermission = hasNotificationPermission,
                        lastSyncAt = lastSyncAt,
                        lastError = lastError,
                        pendingSync = pendingSync
                    )
                    Spacer(Modifier.height(14.dp))
                }
                item {
                    SettingsGroupTitle("پیامک‌های بانکی")
                    SettingsNavRow(
                        icon = Icons.Rounded.Sms,
                        title = "پیامک و اعلان‌ها",
                        subtitle = if (hasSmsPermission) "ثبت خودکار فعال · وارد کردن پیامک‌های قبلی" else "دسترسی پیامک را فعال کن",
                        onClick = { section = SettingsSection.SMS }
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "مرکز پیامک و آموزش",
                        subtitle = "پیام‌های ناشناخته، الگوها و قانون‌های دسته‌بندی",
                        onClick = { showSmsLab = true }
                    )
                }
                item {
                    SettingsGroupTitle("داده‌ها و امنیت")
                    PrivacySecuritySettingsEntry()
                    Spacer(Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Rounded.CloudDone,
                        title = "همگام‌سازی",
                        subtitle = when {
                            lastError != null -> "نیازمند بررسی"
                            lastSyncAt > 0L -> "آخرین موفق: ${formatSyncTimestamp(lastSyncAt)}"
                            else -> "تنظیم نشده · اختیاری"
                        },
                        onClick = { section = SettingsSection.SYNC }
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.Save,
                        title = "پشتیبان و خروجی",
                        subtitle = "فایل پشتیبان و خروجی CSV",
                        onClick = { section = SettingsSection.BACKUP }
                    )
                }
            }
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
                        serverSaving = true
                        vm.clearServer { ok, message ->
                            if (ok) { url = ""; apiKey = "" }
                            serverStatus = message
                            serverStatusIsError = !ok
                            serverSaving = false
                        }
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
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("وضعیت برنامه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(10.dp))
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
            Spacer(Modifier.height(8.dp))
            SettingStatusPill(
                label = when {
                    lastError != null -> "همگام‌سازی نیازمند بررسی"
                    syncHealthy && pendingSync > 0 -> "همگام‌سازی فعال · ${MoneyFormatter.toPersianDigits(pendingSync.toString())} در صف"
                    syncHealthy -> "همگام‌سازی سالم"
                    else -> "همگام‌سازی تنظیم نشده"
                },
                active = syncHealthy,
                modifier = Modifier.fillMaxWidth()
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
        title.contains("سرور") -> Icons.Rounded.CloudDone
        title.contains("یادگیری") -> Icons.Rounded.AutoAwesome
        title.contains("الگو") -> Icons.Rounded.Add
        title.contains("پیامک") -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.Sync
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.elevatedCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** Settings open as a short list; each entry has its own page instead of one long scroll. */
internal enum class SettingsSection { SMS, SYNC, BACKUP }

@Composable
private fun SettingsSubHeader(title: String, subtitle: String, onBack: () -> Unit) {
    FinanceHeader(
        title = title,
        subtitle = subtitle,
        actionIcon = Icons.AutoMirrored.Rounded.ArrowBack,
        actionContentDescription = "بازگشت",
        onAction = onBack
    )
}

@Composable
private fun SettingsGroupTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingsNavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(icon = icon, contentDescription = null)
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
    Spacer(Modifier.height(8.dp))
}

private fun formatSyncTimestamp(timestamp: Long): String {
    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(timestamp).atZone(zone)
    return "${PersianDateFormatter.format(zoned.toLocalDate())}، ${PersianDateFormatter.timeLabel(timestamp, zone)}"
}
