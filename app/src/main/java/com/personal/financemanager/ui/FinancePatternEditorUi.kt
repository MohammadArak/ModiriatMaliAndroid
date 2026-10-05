@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.SmsPatternDraft
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternValidation
import com.personal.financemanager.data.toDraft
import com.personal.financemanager.parser.CustomSmsPatternParser
import com.personal.financemanager.parser.PatternTestResult
import com.personal.financemanager.parser.SmsPatternSuggester
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.sms.SmsInboxAnalyzer
import com.personal.financemanager.sms.SmsInboxReport
import com.personal.financemanager.sms.SmsInboxSample
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FinancePatternEditorSheet(
    request: PatternEditorRequest,
    onDismiss: () -> Unit,
    onSave: (SmsPatternDraft) -> Unit,
    saving: Boolean = false,
    errorMessage: String? = null
) {
    var name by remember(request) { mutableStateOf(request.draft.name) }
    var bank by remember(request) { mutableStateOf(request.draft.bankName) }
    var action by remember(request) { mutableStateOf(request.draft.action) }
    var sender by remember(request) { mutableStateOf(request.draft.senderContains.orEmpty()) }
    var terms by remember(request) { mutableStateOf(request.draft.requiredTerms) }
    var amountMarker by remember(request) { mutableStateOf(request.draft.amountMarker.orEmpty()) }
    var balanceMarker by remember(request) { mutableStateOf(request.draft.balanceMarker.orEmpty()) }
    var accountMarker by remember(request) { mutableStateOf(request.draft.accountMarker.orEmpty()) }
    var unit by remember(request) { mutableStateOf(request.draft.amountUnit) }
    var sampleSender by remember(request) { mutableStateOf(request.sampleSender) }
    var sampleBody by remember(request) { mutableStateOf(request.sampleBody) }
    var touched by remember(request) { mutableStateOf(false) }

    val draft = SmsPatternDraft(
        id = request.draft.id,
        name = name,
        bankName = bank,
        enabled = request.draft.enabled,
        priority = request.draft.priority,
        action = action,
        senderContains = sender.trim().takeIf { it.isNotBlank() },
        requiredTerms = terms,
        amountMarker = amountMarker.trim().takeIf { action != "IGNORE" && it.isNotBlank() },
        balanceMarker = balanceMarker.trim().takeIf { action != "IGNORE" && it.isNotBlank() },
        accountMarker = accountMarker.trim().takeIf { action != "IGNORE" && it.isNotBlank() },
        amountUnit = unit,
        createdAt = request.draft.createdAt
    )
    val validationError = SmsPatternValidation.error(draft)
    val previewEntity = SmsPatternEntity(
        id = draft.id ?: "PREVIEW",
        name = draft.name,
        bankName = draft.bankName,
        enabled = true,
        priority = draft.priority,
        action = draft.action,
        senderContains = draft.senderContains,
        requiredTerms = draft.requiredTerms,
        amountMarker = draft.amountMarker,
        balanceMarker = draft.balanceMarker,
        accountMarker = draft.accountMarker,
        amountUnit = draft.amountUnit,
        createdAt = draft.createdAt ?: 0L,
        updatedAt = 0L
    )
    val preview = if (sampleBody.isNotBlank()) {
        CustomSmsPatternParser.testPattern(sampleSender, sampleBody, previewEntity)
    } else null
    val sampleMatches = preview != null && preview !is PatternTestResult.NoMatch
    val canSave = validationError == null && sampleMatches

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                if (request.draft.id == null) "ساخت و آزمایش الگو" else "ویرایش و آزمایش الگو",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                "ذخیره فقط زمانی فعال می‌شود که فرم معتبر باشد و نمونه واردشده با الگو تطبیق داشته باشد.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (request.suggestionNotes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = FinanceThemeTokens.colors.infoContainer
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("پیشنهاد اولیه از روی نمونه", fontWeight = FontWeight.Black)
                        request.suggestionNotes.forEach { note ->
                            Text("• $note", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(enabled = !saving,
                value = name,
                onValueChange = { name = it; touched = true },
                label = { Text("نام الگو") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(enabled = !saving,
                value = bank,
                onValueChange = { bank = it; touched = true },
                label = { Text("نام بانک") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            Text("نوع پیام", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("EXPENSE", "INCOME", "IGNORE").forEach { value ->
                    FilterChip(enabled = !saving,
                        selected = action == value,
                        onClick = { action = value; touched = true },
                        label = { Text(smsPatternActionLabel(value)) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(enabled = !saving,
                value = sender,
                onValueChange = { sender = it; touched = true },
                label = { Text("فرستنده شامل") },
                supportingText = { Text("مثلاً BankMellat؛ خالی باشد باید عبارت ضروری داشته باشی") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(enabled = !saving,
                value = terms,
                onValueChange = { terms = it; touched = true },
                label = { Text("عبارت‌های ضروری") },
                supportingText = { Text("با | جدا کن؛ همه عبارت‌ها باید در پیام باشند") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            if (action != "IGNORE") {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(enabled = !saving,
                    value = amountMarker,
                    onValueChange = { amountMarker = it; touched = true },
                    label = { Text("کلمه دقیق قبل مبلغ") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(enabled = !saving,
                        value = balanceMarker,
                        onValueChange = { balanceMarker = it; touched = true },
                        label = { Text("قبل مانده") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(enabled = !saving,
                        value = accountMarker,
                        onValueChange = { accountMarker = it; touched = true },
                        label = { Text("قبل حساب") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(9.dp))
                Text("واحد مبلغ", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(enabled = !saving,selected = unit == "RIAL", onClick = { unit = "RIAL"; touched = true }, label = { Text("ریال") })
                    FilterChip(enabled = !saving,selected = unit == "TOMAN", onClick = { unit = "TOMAN"; touched = true }, label = { Text("تومان") })
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FinanceIconTile(Icons.Rounded.Science, contentDescription = null, tone = FinanceTone.INFO)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("نمونه آزمایش", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                    Text("می‌توانی نمونه پیشنهادی را ویرایش یا یک پیام دیگر جایگزین کنی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(9.dp))
            OutlinedTextField(enabled = !saving,
                value = sampleSender,
                onValueChange = { sampleSender = it },
                label = { Text("فرستنده نمونه") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(enabled = !saving,
                value = sampleBody,
                onValueChange = { sampleBody = it },
                label = { Text("متن نمونه") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 8
            )
            Spacer(Modifier.height(10.dp))
            PatternPreviewCard(preview = preview, validationError = validationError)

            if (validationError != null && touched) {
                Spacer(Modifier.height(8.dp))
                Text(validationError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))
            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { if (!saving) onSave(draft) },
                enabled = canSave && !saving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Text(if (request.draft.id == null) " ذخیره الگو" else " ذخیره تغییرات")
            }
            TextButton(enabled = !saving, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("انصراف") }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun PatternPreviewCard(preview: PatternTestResult?, validationError: String?) {
    val tone = when {
        validationError != null -> FinanceTone.ERROR
        preview == null -> FinanceTone.NEUTRAL
        preview is PatternTestResult.NoMatch -> FinanceTone.WARNING
        else -> FinanceTone.SUCCESS
    }
    val icon = when (tone) {
        FinanceTone.SUCCESS -> Icons.Rounded.CheckCircle
        FinanceTone.ERROR -> Icons.Rounded.ErrorOutline
        FinanceTone.WARNING -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Science
    }
    FinanceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = when (tone) {
            FinanceTone.SUCCESS -> FinanceThemeTokens.colors.successContainer
            FinanceTone.WARNING -> FinanceThemeTokens.colors.warningContainer
            FinanceTone.ERROR -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                when {
                    validationError != null -> {
                        Text("فرم الگو کامل نیست", fontWeight = FontWeight.Black)
                        Text(validationError, style = MaterialTheme.typography.bodySmall)
                    }
                    preview == null -> {
                        Text("نمونه‌ای برای آزمایش وارد نشده", fontWeight = FontWeight.Black)
                        Text("برای فعال‌شدن ذخیره، یک پیام واقعی وارد کن و نتیجه تطبیق را ببین.", style = MaterialTheme.typography.bodySmall)
                    }
                    preview is PatternTestResult.Transaction -> {
                        Text("الگو با نمونه تطبیق دارد", fontWeight = FontWeight.Black)
                        Text(
                            "${smsPatternActionLabel(preview.parsed.type)} · ${MoneyFormatter.display(preview.parsed.amount, preview.parsed.amountUnit)} · ${preview.parsed.bankName.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    preview is PatternTestResult.Ignore -> {
                        Text("پیام به‌درستی نادیده گرفته می‌شود", fontWeight = FontWeight.Black)
                        Text("از این نمونه تراکنشی ساخته نخواهد شد.", style = MaterialTheme.typography.bodySmall)
                    }
                    preview is PatternTestResult.NoMatch -> {
                        Text(patternTestReasonTitle(preview.reason), fontWeight = FontWeight.Black)
                        preview.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}
