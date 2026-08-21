package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.sms.SmsImporter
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
    var showPatternDialog by remember { mutableStateOf(false) }
    var ruleToForget by remember { mutableStateOf<LearningRuleEntity?>(null) }
    var importAfterPermission by remember { mutableStateOf(false) }
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun importInbox() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { SmsImporter.importInbox(context) }
            importStatus = "${MoneyFormatter.toPersianDigits(result.imported.toString())} تراکنش جدید وارد شد"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasSmsPermission = result[Manifest.permission.READ_SMS] == true &&
            result[Manifest.permission.RECEIVE_SMS] == true
        if (hasSmsPermission && importAfterPermission) importInbox()
        importAfterPermission = false
    }
    val smsPermissions = arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotificationPermission = granted }

    LaunchedEffect(importRequested) {
        if (importRequested) {
            if (hasSmsPermission) {
                importInbox()
            } else {
                importAfterPermission = true
                permissionLauncher.launch(smsPermissions)
            }
            onImportRequestHandled()
        }
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item { FinanceHeader("تنظیمات", "همگام‌سازی، دسترسی‌ها و تنظیمات هوشمند") }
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
            FinanceSettingCard(
                title = "دسترسی پیامک",
                subtitle = "برای ثبت خودکار تراکنش‌های بانکی"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasSmsPermission) "دسترسی فعال است" else "برای خواندن SMS باید دسترسی بدهی",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasSmsPermission) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hasSmsPermission) {
                        Button(onClick = { permissionLauncher.launch(smsPermissions) }) {
                            Text("فعال‌سازی")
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
                    onClick = {
                        if (!hasSmsPermission) {
                            importAfterPermission = true
                            permissionLauncher.launch(smsPermissions)
                        } else {
                            importInbox()
                        }
                    }
                ) { Text("وارد کردن پیامک‌های ۳۰ روز اخیر") }
                importStatus?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(top = 7.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            FinanceSettingCard(
                title = "یادگیری شخصی",
                subtitle = "قواعدی که از تأیید و اصلاح تراکنش‌ها یاد گرفته‌ام"
            ) {
                if (learningRules.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "هنوز قاعده شخصی نداریم. وقتی دسته یک پذیرنده یا مقصد را تأیید یا اصلاح کنی، اینجا ظاهر می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        "${MoneyFormatter.toPersianDigits(learningRules.size.toString())} قاعده فعال",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall
                    )
                    learningRules.take(6).forEach { rule ->
                        HorizontalDivider(modifier = Modifier.padding(vertical = 9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    rule.displayValue.ifBlank { rule.matchValue },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${rule.category} · ${MoneyFormatter.toPersianDigits(rule.confirmations.toString())} بار · اطمینان ${MoneyFormatter.percent(rule.confidence * 100)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                rule.reason?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { ruleToForget = rule }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "فراموش کردن")
                            }
                        }
                    }
                    if (learningRules.size > 6) {
                        Text(
                            "+ ${MoneyFormatter.toPersianDigits((learningRules.size - 6).toString())} قاعده دیگر",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val httpsValid = url.trim().startsWith("https://", ignoreCase = true)
                        val serverInputValid = httpsValid && (hasSavedKey || apiKey.isNotBlank())
                        Button(
                            enabled = serverInputValid,
                            onClick = {
                                vm.saveServer(url.trim(), apiKey)
                                apiKey = ""
                                serverStatus = "تنظیمات سرور ذخیره شد"
                                serverStatusIsError = false
                            }
                        ) { Text("ذخیره") }
                        OutlinedButton(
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
                        IconButton(
                            onClick = vm::syncNow,
                            enabled = httpsValid && hasSavedKey
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = "همگام‌سازی اکنون")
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

        item {
            FinanceSettingCard(
                title = "الگوهای تشخیص پیامک",
                subtitle = "فرمت بانک جدید را بدون Regex و کدنویسی اضافه کن"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${MoneyFormatter.toPersianDigits(patterns.size.toString())} الگو",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalButton(onClick = { showPatternDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" جدید")
                    }
                }
                patterns.take(6).forEach { pattern ->
                    HorizontalDivider(modifier = Modifier.padding(vertical = 7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pattern.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${pattern.bankName} · ${financePatternActionLabel(pattern.action)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pattern.enabled,
                            onCheckedChange = { vm.togglePattern(pattern, it) }
                        )
                    }
                }
                if (patterns.size > 6) {
                    Text(
                        "+ ${MoneyFormatter.toPersianDigits((patterns.size - 6).toString())} الگوی دیگر",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showPatternDialog) {
        FinancePatternDialog(
            onDismiss = { showPatternDialog = false },
            onSave = { name, bank, action, sender, terms, amount, balance, account, unit ->
                vm.addPattern(
                    name,
                    bank,
                    action,
                    sender,
                    terms,
                    amount,
                    balance,
                    account,
                    unit
                )
                showPatternDialog = false
            }
        )
    }

    ruleToForget?.let { rule ->
        AlertDialog(
            onDismissRequest = { ruleToForget = null },
            title = { Text("این یادگیری فراموش شود؟") },
            text = {
                Text("قاعده «${rule.displayValue} → ${rule.category}» حذف می‌شود. تراکنش‌های قبلی دست‌نخورده می‌مانند.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteLearningRule(rule.id)
                        ruleToForget = null
                    }
                ) { Text("فراموش کن") }
            },
            dismissButton = {
                TextButton(onClick = { ruleToForget = null }) { Text("انصراف") }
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

@Composable
private fun FinancePatternDialog(
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        String,
        String?,
        String,
        String?,
        String?,
        String?,
        String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("EXPENSE") }
    var sender by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("") }
    var amountMarker by remember { mutableStateOf("مبلغ") }
    var balanceMarker by remember { mutableStateOf("مانده") }
    var accountMarker by remember { mutableStateOf("حساب") }
    var unit by remember { mutableStateOf("RIAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الگوی جدید", fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        "Regex لازم نیست. فقط عبارت‌های ثابت پیام بانک را معرفی کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    OutlinedTextField(
                        name,
                        { name = it },
                        label = { Text("نام الگو") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        bank,
                        { bank = it },
                        label = { Text("نام بانک") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("نوع پیام", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(
                            listOf(
                                "EXPENSE" to "برداشت",
                                "INCOME" to "واریز",
                                "IGNORE" to "نادیده‌گرفتن"
                            )
                        ) { (value, label) ->
                            FilterChip(
                                selected = action == value,
                                onClick = { action = value },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        sender,
                        { sender = it },
                        label = { Text("Sender شامل (اختیاری)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        terms,
                        { terms = it },
                        label = { Text("عبارت‌های ضروری؛ با | جدا کن") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (action != "IGNORE") {
                    item {
                        OutlinedTextField(
                            amountMarker,
                            { amountMarker = it },
                            label = { Text("کلمه قبل مبلغ") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            balanceMarker,
                            { balanceMarker = it },
                            label = { Text("کلمه قبل مانده") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            accountMarker,
                            { accountMarker = it },
                            label = { Text("کلمه قبل حساب") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Text("واحد مبلغ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = unit == "RIAL",
                                onClick = { unit = "RIAL" },
                                label = { Text("ریال") }
                            )
                            FilterChip(
                                selected = unit == "TOMAN",
                                onClick = { unit = "TOMAN" },
                                label = { Text("تومان") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        bank.trim(),
                        action,
                        sender.trim().takeIf { it.isNotEmpty() },
                        terms.trim(),
                        amountMarker.trim().takeIf { action != "IGNORE" && it.isNotEmpty() },
                        balanceMarker.trim().takeIf { action != "IGNORE" && it.isNotEmpty() },
                        accountMarker.trim().takeIf { action != "IGNORE" && it.isNotEmpty() },
                        unit
                    )
                },
                enabled = name.isNotBlank() && bank.isNotBlank() &&
                    (action == "IGNORE" || amountMarker.isNotBlank())
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun formatSyncTimestamp(timestamp: Long): String {
    val zone = ZoneId.systemDefault()
    val zoned = Instant.ofEpochMilli(timestamp).atZone(zone)
    return "${PersianDateFormatter.format(zoned.toLocalDate())}، ${PersianDateFormatter.timeLabel(timestamp, zone)}"
}

private fun financePatternActionLabel(action: String): String = when (action) {
    "EXPENSE" -> "برداشت"
    "INCOME" -> "واریز"
    "IGNORE" -> "نادیده‌گرفتن"
    else -> action
}
