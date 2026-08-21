package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.sms.SmsImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FinanceSettingsScreen(
    vm: FinanceViewModel,
    patterns: List<SmsPatternEntity>,
    learningRules: List<LearningRuleEntity>,
    initialUrl: String,
    initialKey: String,
    lastError: String?,
    pendingSync: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var apiKey by remember(initialKey) { mutableStateOf(initialKey) }
    var status by remember { mutableStateOf<String?>(null) }
    var showPatternDialog by remember { mutableStateOf(false) }
    var ruleToForget by remember { mutableStateOf<LearningRuleEntity?>(null) }

    val permissions = buildList {
        add(Manifest.permission.READ_SMS)
        add(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }
    val hasSmsPermission =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item { FinanceHeader("تنظیمات", "SMS، یادگیری شخصی و پشتیبان سرور") }

        item {
            FinanceSettingCard(
                title = "دسترسی پیامک",
                subtitle = "برای ثبت خودکار تراکنش‌های بانکی"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasSmsPermission) "دسترسی فعال است" else "برای خواندن SMS باید دسترسی بدهی",
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = if (hasSmsPermission) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hasSmsPermission) {
                        Button(onClick = { permissionLauncher.launch(permissions) }) {
                            Text("فعال‌سازی")
                        }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            FinanceSettingCard(
                title = "وارد کردن پیامک‌های قبلی",
                subtitle = "تاریخچه مالی را از Inbox گوشی بساز"
            ) {
                OutlinedButton(
                    onClick = {
                        if (!hasSmsPermission) {
                            permissionLauncher.launch(permissions)
                        } else {
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    SmsImporter.importInbox(context)
                                }
                                status = "${MoneyFormatter.toPersianDigits(result.imported.toString())} تراکنش جدید وارد شد"
                            }
                        }
                    }
                ) { Text("Import SMS (30 روز اخیر)") }
                status?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(top = 7.dp),
                        fontSize = 10.sp,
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
                            "هنوز Rule شخصی نداریم. وقتی دسته یک پذیرنده یا مقصد را تأیید/اصلاح کنی، اینجا ظاهر می‌شود.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        "${MoneyFormatter.toPersianDigits(learningRules.size.toString())} قاعده فعال",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    learningRules.take(8).forEach { rule ->
                        HorizontalDivider(modifier = Modifier.padding(vertical = 9.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    rule.displayValue.ifBlank { rule.matchValue },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${rule.category} · ${MoneyFormatter.toPersianDigits(rule.confirmations.toString())} بار · اطمینان ${MoneyFormatter.percent(rule.confidence * 100)}",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                rule.reason?.let {
                                    Text(
                                        it,
                                        fontSize = 9.sp,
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
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            FinanceSettingCard(
                title = "پشتیبان سرور",
                subtitle = "FastAPI + SQLite؛ اطلاعات اول روی گوشی می‌مانند"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("HTTPS Server URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                vm.saveServer(url, apiKey)
                                status = "تنظیمات سرور ذخیره شد"
                            }
                        ) { Text("ذخیره") }
                        OutlinedButton(
                            onClick = {
                                vm.saveServer(url, apiKey)
                                vm.testServer { _, message -> status = message }
                            }
                        ) { Text("تست") }
                        IconButton(onClick = vm::syncNow) {
                            Icon(Icons.Rounded.Sync, contentDescription = "همگام‌سازی")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (lastError == null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${MoneyFormatter.toPersianDigits(pendingSync.toString())} تراکنش منتظر Sync",
                            fontSize = 10.sp
                        )
                    }
                    lastError?.let {
                        Text(it, fontSize = 9.sp, color = MaterialTheme.colorScheme.error)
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
                patterns.take(8).forEach { pattern ->
                    HorizontalDivider(modifier = Modifier.padding(vertical = 7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pattern.name, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${pattern.bankName} · ${financePatternActionLabel(pattern.action)}",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pattern.enabled,
                            onCheckedChange = { vm.togglePattern(pattern, it) }
                        )
                    }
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
private fun FinanceSettingCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            Text(
                subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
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
                        fontSize = 10.sp,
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
                    Text("نوع پیام", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(
                            listOf(
                                "EXPENSE" to "برداشت",
                                "INCOME" to "واریز",
                                "IGNORE" to "نادیده‌گرفتن"
                            )
                        ) { (value, label) ->
                            AssistChip(
                                onClick = { action = value },
                                label = { Text(if (action == value) "✓ $label" else label) }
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
                        Text("واحد مبلغ", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(
                                onClick = { unit = "RIAL" },
                                label = { Text(if (unit == "RIAL") "✓ ریال" else "ریال") }
                            )
                            AssistChip(
                                onClick = { unit = "TOMAN" },
                                label = { Text(if (unit == "TOMAN") "✓ تومان" else "تومان") }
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

private fun financePatternActionLabel(action: String): String = when (action) {
    "EXPENSE" -> "برداشت"
    "INCOME" -> "واریز"
    "IGNORE" -> "نادیده‌گرفتن"
    else -> action
}
