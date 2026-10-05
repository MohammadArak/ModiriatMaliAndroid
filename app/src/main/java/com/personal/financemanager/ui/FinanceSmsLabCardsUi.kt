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
internal fun SmsLabHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("مرکز پیامک و آموزش", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text(
                "تشخیص، علت رد و ساخت الگو از روی نمونه واقعی",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FinanceIconTile(Icons.Rounded.Science, contentDescription = null, tone = FinanceTone.INFO)
    }
}

@Composable
internal fun SmsLabOverviewCard(
    report: SmsInboxReport?,
    patternCount: Int,
    ruleCount: Int,
    hasReadSmsPermission: Boolean,
    scanning: Boolean,
    onScan: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.Sms, contentDescription = null, tone = FinanceTone.PRIMARY)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("وضعیت تشخیص پیامک", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    if (report == null) "برای دیدن کیفیت تشخیص، صندوق پیامک را بدون ذخیره متن جدید بررسی کن."
                    else "گزارش ${MoneyFormatter.toPersianDigits(report.daysBack.toString())} روز اخیر آماده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            }
            FilledTonalButton(onClick = onScan, enabled = !scanning) {
                if (scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(if (scanning) " بررسی…" else " بررسی")
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmsMetricBox(
                label = "الگوی فعال",
                value = patternCount,
                tone = FinanceTone.INFO,
                modifier = Modifier.weight(1f)
            )
            SmsMetricBox(
                label = "یادگیری فعال",
                value = ruleCount,
                tone = FinanceTone.SUCCESS,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmsMetricBox(
                label = "شناخته‌شده",
                value = report?.recognizedTransactions ?: 0,
                tone = FinanceTone.SUCCESS,
                modifier = Modifier.weight(1f)
            )
            SmsMetricBox(
                label = "ناشناخته",
                value = report?.unrecognizedMessages ?: 0,
                tone = if ((report?.unrecognizedMessages ?: 0) > 0) FinanceTone.WARNING else FinanceTone.NEUTRAL,
                modifier = Modifier.weight(1f)
            )
        }
        if (!hasReadSmsPermission) {
            Spacer(Modifier.height(10.dp))
            FinanceStatusPill(
                text = "مجوز خواندن صندوق پیامک لازم است",
                icon = Icons.Rounded.Lock,
                tone = FinanceTone.WARNING,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun SmsMetricBox(label: String, value: Int, tone: FinanceTone, modifier: Modifier = Modifier) {
    val colors = FinanceThemeTokens.colors
    val container = when (tone) {
        FinanceTone.SUCCESS -> colors.successContainer
        FinanceTone.WARNING -> colors.warningContainer
        FinanceTone.INFO -> colors.infoContainer
        FinanceTone.ERROR -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.64f)
    }
    Surface(modifier = modifier, shape = RoundedCornerShape(15.dp), color = container) {
        Column(Modifier.padding(10.dp)) {
            Text(
                MoneyFormatter.toPersianDigits(value.toString()),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SmsLabTabs(selected: SmsLabTab, onSelect: (SmsLabTab) -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        SmsLabTab.entries.forEach { tab ->
            FilterChip(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                label = { Text(tab.label) },
                leadingIcon = {
                    Icon(
                        when (tab) {
                            SmsLabTab.REPORT -> Icons.Rounded.Inbox
                            SmsLabTab.SAVED -> Icons.Rounded.Sms
                            SmsLabTab.PATTERNS -> Icons.Rounded.Rule
                            SmsLabTab.LEARNING -> Icons.Rounded.AutoAwesome
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}

@Composable
internal fun SmsInboxScanIntro(
    hasPermission: Boolean,
    scanning: Boolean,
    report: SmsInboxReport?,
    error: String?,
    onScan: () -> Unit
) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("گزارش تشخیص", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
        Text(
            "فقط پیام‌های محتملِ مالی تحلیل می‌شوند. متن نمونه‌ها در حافظه موقت می‌ماند و برای این گزارش در جدول جدیدی ذخیره نمی‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        if (scanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("در حال بررسی پیامک‌های بازهٔ انتخاب‌شده…", style = MaterialTheme.typography.bodySmall)
        } else {
            Button(
                onClick = onScan,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(if (hasPermission) Icons.Rounded.Refresh else Icons.Rounded.Lock, contentDescription = null)
                Text(if (hasPermission) " بررسی دوباره صندوق پیامک" else " دادن مجوز خواندن صندوق پیامک")
            }
        }
        report?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                "${MoneyFormatter.toPersianDigits(it.scanned.toString())} پیام بررسی شد؛ " +
                    "${MoneyFormatter.toPersianDigits(it.financialCandidates.toString())} پیام مالی محتمل بود.",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold
            )
            if (it.truncated) {
                Text(
                    "به سقف بررسی رسیدیم؛ تازه‌ترین پیام‌ها در گزارش هستند.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun SmsReasonBreakdownCard(report: SmsInboxReport) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.WarningAmber, contentDescription = null, tone = FinanceTone.WARNING)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("علت پیام‌های ناشناخته", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    "ابتدا پرتکرارترین علت را اصلاح کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        report.reasonCounts.entries.forEachIndexed { index, (reason, count) ->
            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(smsReasonTitle(reason), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(
                        smsReasonGuidance(reason),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FinanceStatusPill(
                    text = MoneyFormatter.toPersianDigits(count.toString()),
                    icon = Icons.Rounded.ErrorOutline,
                    tone = FinanceTone.WARNING
                )
            }
        }
    }
}

@Composable
internal fun SmsSampleFilters(
    selected: SmsLabSampleFilter,
    report: SmsInboxReport,
    onSelect: (SmsLabSampleFilter) -> Unit
) {
    val counts = mapOf(
        SmsLabSampleFilter.UNRECOGNIZED to report.unrecognizedMessages,
        SmsLabSampleFilter.RECOGNIZED to report.recognizedTransactions + report.contextMessages,
        SmsLabSampleFilter.IGNORED to report.ignoredMessages,
        SmsLabSampleFilter.ALL to report.financialCandidates
    )
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SmsLabSampleFilter.entries.forEach { filter ->
            val label = when (filter) {
                SmsLabSampleFilter.UNRECOGNIZED -> "ناشناخته"
                SmsLabSampleFilter.RECOGNIZED -> "شناسایی‌شده"
                SmsLabSampleFilter.IGNORED -> "نادیده‌گرفته‌شده"
                SmsLabSampleFilter.ALL -> "همه"
            }
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = {
                    Text("$label ${MoneyFormatter.toPersianDigits((counts[filter] ?: 0).toString())}")
                }
            )
        }
    }
}

@Composable
internal fun SmsInboxSampleCard(sample: SmsInboxSample, onCreatePattern: () -> Unit) {
    var revealed by rememberSaveable(sample.timestamp, sample.sender, sample.body.hashCode()) { mutableStateOf(false) }
    val inspection = sample.inspection
    val tone = when (inspection.outcome) {
        SmsProcessingOutcome.TRANSACTION -> FinanceTone.SUCCESS
        SmsProcessingOutcome.CONTEXT -> FinanceTone.INFO
        SmsProcessingOutcome.IGNORED -> FinanceTone.NEUTRAL
        SmsProcessingOutcome.UNRECOGNIZED -> FinanceTone.WARNING
        SmsProcessingOutcome.NOT_FINANCIAL -> FinanceTone.NEUTRAL
    }
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = when (inspection.outcome) {
                    SmsProcessingOutcome.TRANSACTION -> Icons.Rounded.CheckCircle
                    SmsProcessingOutcome.CONTEXT -> Icons.Rounded.AutoAwesome
                    SmsProcessingOutcome.IGNORED -> Icons.Rounded.Lock
                    SmsProcessingOutcome.UNRECOGNIZED -> Icons.Rounded.WarningAmber
                    SmsProcessingOutcome.NOT_FINANCIAL -> Icons.Rounded.Sms
                },
                contentDescription = null,
                tone = tone
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    maskSensitiveSms(sample.sender).ifBlank { "فرستنده نامشخص" },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    PersianDateFormatter.dateTimeLabel(sample.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FinanceStatusPill(
                text = smsOutcomeLabel(inspection.outcome),
                icon = if (inspection.outcome == SmsProcessingOutcome.UNRECOGNIZED) Icons.Rounded.WarningAmber else Icons.Rounded.Sms,
                tone = tone
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.66f)
        ) {
            Text(
                if (revealed) sample.body else maskSensitiveSms(sample.body),
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (revealed) 10 else 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(9.dp))
        Text(smsReasonTitle(inspection.reason), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(
            smsReasonGuidance(inspection.reason),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        inspection.parsedTransaction?.let { parsed ->
            Spacer(Modifier.height(7.dp))
            Text(
                "${parsed.bankName ?: "بانک نامشخص"} · ${smsPatternActionLabel(parsed.type)} · " +
                    if (revealed) MoneyFormatter.display(parsed.amount, parsed.amountUnit) else "مبلغ مخفی",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        if (sample.alreadyImported) {
            Spacer(Modifier.height(7.dp))
            FinanceStatusPill(
                text = "قبلاً ثبت شده",
                icon = Icons.Rounded.CheckCircle,
                tone = FinanceTone.NEUTRAL
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(onClick = { revealed = !revealed }) {
                Icon(if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                Text(if (revealed) " پنهان کردن متن" else " نمایش متن")
            }
            if (inspection.outcome == SmsProcessingOutcome.UNRECOGNIZED ||
                inspection.reason == com.personal.financemanager.parser.SmsProcessingReason.SECURITY_CODE
            ) {
                FilledTonalButton(onClick = onCreatePattern) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" ساخت الگو")
                }
            }
        }
    }
}

@Composable
internal fun SmsPatternListHeader(activeCount: Int, totalCount: Int, onAdd: () -> Unit) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.Rule, contentDescription = null, tone = FinanceTone.INFO)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("الگوهای تشخیص", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    "${MoneyFormatter.toPersianDigits(activeCount.toString())} فعال از ${MoneyFormatter.toPersianDigits(totalCount.toString())} الگو",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Text(" جدید")
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "هر الگو را با نمونه واقعی آزمایش کن. ترتیب اجرا بر اساس اولویت و زمان ساخت است.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun SmsPatternCard(
    pattern: SmsPatternEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    busy: Boolean = false
) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = if (pattern.enabled) Icons.Rounded.CheckCircle else Icons.Rounded.Rule,
                contentDescription = null,
                tone = if (pattern.enabled) FinanceTone.SUCCESS else FinanceTone.NEUTRAL
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(maskSensitiveSms(pattern.name), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Black)
                Text(
                    "${maskSensitiveSms(pattern.bankName)} · ${smsPatternActionLabel(pattern.action)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(enabled = !busy, checked = pattern.enabled, onCheckedChange = onToggle)
        }
        Spacer(Modifier.height(10.dp))
        pattern.senderContains?.let {
            Text("فرستنده شامل: ${maskSensitiveSms(it)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        if (pattern.requiredTerms.isNotBlank()) {
            Text(
                "عبارت‌های ضروری: ${pattern.requiredTerms}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (pattern.action != "IGNORE") {
            Text(
                "مبلغ بعد از «${pattern.amountMarker.orEmpty()}» · ${if (pattern.amountUnit == "TOMAN") "تومان" else "ریال"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = onEdit, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Edit, contentDescription = null)
                Text(" ویرایش و تست")
            }
            IconButton(enabled = !busy, onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الگو", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
internal fun SmsLearningIntroCard(rules: List<LearningRuleEntity>) {
    val strong = rules.count { it.confidence >= 0.9 }
    val corrected = rules.count { it.corrections > 0 }
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.AutoAwesome, contentDescription = null, tone = FinanceTone.SUCCESS)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("یادگیری دسته‌بندی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    "از تأیید و اصلاح پذیرنده‌ها و مقصدهای انتقال ساخته می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmsMetricBox("قاعده قوی", strong, FinanceTone.SUCCESS, Modifier.weight(1f))
            SmsMetricBox("اصلاح‌شده", corrected, FinanceTone.INFO, Modifier.weight(1f))
        }
        Spacer(Modifier.height(9.dp))
        Text(
            "الگوی پیامک مشخص می‌کند یک پیام چگونه به تراکنش تبدیل شود؛ یادگیری شخصی فقط دسته پیشنهادی آن تراکنش را بهتر می‌کند.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun SmsLearningRuleCard(rule: LearningRuleEntity, onForget: () -> Unit, onEdit: (() -> Unit)? = null) {
    val tone = when {
        rule.confidence >= 0.9 -> FinanceTone.SUCCESS
        rule.confidence >= 0.8 -> FinanceTone.INFO
        else -> FinanceTone.WARNING
    }
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.AutoAwesome, contentDescription = null, tone = tone)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    maskSensitiveSms(rule.displayValue.ifBlank { rule.matchValue }),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when (rule.matchType) {
                        "MERCHANT" -> "پذیرنده ← ${rule.category}"
                        com.personal.financemanager.data.UserCategoryRule.MATCH_TYPE -> "قانون دستی"
                        else -> "مقصد انتقال ← ${rule.category}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "ویرایش قانون")
                }
            }
            IconButton(onClick = onForget) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "فراموش کردن قاعده")
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FinanceStatusPill(
                text = "اطمینان ${MoneyFormatter.percent(rule.confidence * 100)}",
                icon = Icons.Rounded.CheckCircle,
                tone = tone,
                modifier = Modifier.weight(1f)
            )
            FinanceStatusPill(
                text = "${MoneyFormatter.toPersianDigits(rule.confirmations.toString())} تأیید",
                icon = Icons.Rounded.AutoAwesome,
                tone = FinanceTone.NEUTRAL,
                modifier = Modifier.weight(1f)
            )
        }
        rule.reason?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(8.dp))
            Text(maskSensitiveSms(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (rule.corrections > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "${MoneyFormatter.toPersianDigits(rule.corrections.toString())} بار با اصلاح کاربر بازآموزی شده",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
internal fun SmsLabEmptyCard(title: String, subtitle: String) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.Inbox, contentDescription = null, tone = FinanceTone.NEUTRAL)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Black)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
