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

private enum class SmsLabTab(val label: String) {
    REPORT("گزارش"),
    PATTERNS("الگوها"),
    LEARNING("یادگیری")
}

private data class PatternEditorRequest(
    val draft: SmsPatternDraft,
    val sampleSender: String = "",
    val sampleBody: String = "",
    val suggestionNotes: List<String> = emptyList()
)

@Composable
internal fun FinanceSmsLabScreen(
    vm: FinanceViewModel,
    patterns: List<SmsPatternEntity>,
    learningRules: List<LearningRuleEntity>,
    hasReadSmsPermission: Boolean,
    onRequestReadPermission: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTabName by rememberSaveable { mutableStateOf(SmsLabTab.REPORT.name) }
    val selectedTab = SmsLabTab.valueOf(selectedTabName)
    var report by remember { mutableStateOf<SmsInboxReport?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var scanAfterPermission by rememberSaveable { mutableStateOf(false) }
    var scanError by rememberSaveable { mutableStateOf<String?>(null) }
    var sampleFilterName by rememberSaveable { mutableStateOf(SmsLabSampleFilter.UNRECOGNIZED.name) }
    val sampleFilter = SmsLabSampleFilter.valueOf(sampleFilterName)
    var editorRequest by remember { mutableStateOf<PatternEditorRequest?>(null) }
    var patternToDelete by remember { mutableStateOf<SmsPatternEntity?>(null) }
    var ruleToForget by remember { mutableStateOf<LearningRuleEntity?>(null) }
    var userRuleDialogOpen by rememberSaveable { mutableStateOf(false) }
    var ruleToEdit by remember { mutableStateOf<LearningRuleEntity?>(null) }

    fun scanInbox() {
        if (scanning) return
        if (!hasReadSmsPermission) {
            scanAfterPermission = true
            onRequestReadPermission()
            return
        }
        scope.launch {
            scanning = true
            scanError = null
            try {
                report = withContext(Dispatchers.IO) {
                    SmsInboxAnalyzer.analyze(context, patterns)
                }
                val currentReport = report
                sampleFilterName = if ((currentReport?.unrecognizedMessages ?: 0) > 0) {
                    SmsLabSampleFilter.UNRECOGNIZED.name
                } else {
                    SmsLabSampleFilter.ALL.name
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                scanError = error.message ?: "بررسی صندوق پیامک انجام نشد"
            } finally {
                scanning = false
            }
        }
    }

    LaunchedEffect(hasReadSmsPermission, scanAfterPermission) {
        if (hasReadSmsPermission && scanAfterPermission && !scanning) {
            scanAfterPermission = false
            scanInbox()
        }
    }

    fun openEditorFromSample(sample: SmsInboxSample) {
        val suggestion = SmsPatternSuggester.fromSample(
            sender = sample.sender,
            originalBody = sample.body,
            inspection = sample.inspection
        )
        editorRequest = PatternEditorRequest(
            draft = suggestion.draft,
            sampleSender = sample.sender,
            sampleBody = sample.body,
            suggestionNotes = suggestion.notes
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SmsLabHeader(onBack = onBack)
            }
            item {
                SmsLabOverviewCard(
                    report = report,
                    patternCount = patterns.count { it.enabled },
                    ruleCount = learningRules.size,
                    hasReadSmsPermission = hasReadSmsPermission,
                    scanning = scanning,
                    onScan = ::scanInbox
                )
            }
            item {
                SmsLabTabs(
                    selected = selectedTab,
                    onSelect = { selectedTabName = it.name }
                )
            }

            when (selectedTab) {
                SmsLabTab.REPORT -> {
                    item {
                        SmsInboxScanIntro(
                            hasPermission = hasReadSmsPermission,
                            scanning = scanning,
                            report = report,
                            error = scanError,
                            onScan = ::scanInbox
                        )
                    }
                    report?.let { current ->
                        if (current.reasonCounts.isNotEmpty()) {
                            item { SmsReasonBreakdownCard(current) }
                        }
                        item {
                            SmsSampleFilters(
                                selected = sampleFilter,
                                report = current,
                                onSelect = { sampleFilterName = it.name }
                            )
                        }
                        val visibleSamples = current.samples.filter {
                            sampleMatchesFilter(it.inspection.outcome, sampleFilter)
                        }
                        if (visibleSamples.isEmpty()) {
                            item {
                                SmsLabEmptyCard(
                                    title = when (sampleFilter) {
                                        SmsLabSampleFilter.UNRECOGNIZED -> "پیام مالی ناشناخته‌ای پیدا نشد"
                                        SmsLabSampleFilter.RECOGNIZED -> "نمونه شناسایی‌شده‌ای در گزارش نیست"
                                        SmsLabSampleFilter.IGNORED -> "پیام نادیده‌گرفته‌شده‌ای در گزارش نیست"
                                        SmsLabSampleFilter.ALL -> "نمونه مالی برای نمایش پیدا نشد"
                                    },
                                    subtitle = "فیلتر دیگری را انتخاب کن یا صندوق پیامک را دوباره بررسی کن."
                                )
                            }
                        } else {
                            items(
                                items = visibleSamples,
                                key = { "${it.timestamp}|${it.sender}|${it.body.hashCode()}" }
                            ) { sample ->
                                SmsInboxSampleCard(
                                    sample = sample,
                                    onCreatePattern = { openEditorFromSample(sample) }
                                )
                            }
                        }
                    }
                }

                SmsLabTab.PATTERNS -> {
                    item {
                        SmsPatternListHeader(
                            activeCount = patterns.count { it.enabled },
                            totalCount = patterns.size,
                            onAdd = { editorRequest = PatternEditorRequest(SmsPatternDraft()) }
                        )
                    }
                    if (patterns.isEmpty()) {
                        item {
                            SmsLabEmptyCard(
                                title = "هنوز الگوی شخصی نداری",
                                subtitle = "از یک پیام واقعی الگو بساز یا یک الگوی خالی را مرحله‌به‌مرحله آزمایش کن."
                            )
                        }
                    } else {
                        items(patterns, key = { it.id }) { pattern ->
                            SmsPatternCard(
                                pattern = pattern,
                                onToggle = { vm.togglePattern(pattern, it) },
                                onEdit = {
                                    editorRequest = PatternEditorRequest(draft = pattern.toDraft())
                                },
                                onDelete = { patternToDelete = pattern }
                            )
                        }
                    }
                }

                SmsLabTab.LEARNING -> {
                    item {
                        UserRuleIntroCard(onAdd = { userRuleDialogOpen = true })
                        Spacer(Modifier.height(8.dp))
                    }
                    item { SmsLearningIntroCard(learningRules) }
                    if (learningRules.isEmpty()) {
                        item {
                            SmsLabEmptyCard(
                                title = "هنوز قاعده شخصی ساخته نشده",
                                subtitle = "پس از تأیید یا اصلاح دسته یک پذیرنده یا مقصد انتقال، برنامه به‌تدریج آن را یاد می‌گیرد."
                            )
                        }
                    } else {
                        items(learningRules, key = { it.id }) { rule ->
                            SmsLearningRuleCard(
                                rule = rule,
                                onForget = { ruleToForget = rule },
                                onEdit = if (rule.matchType == com.personal.financemanager.data.UserCategoryRule.MATCH_TYPE) {
                                    { ruleToEdit = rule }
                                } else null
                            )
                        }
                    }
                }
            }
        }

        ruleToEdit?.let { entity ->
            val parsed = com.personal.financemanager.data.UserCategoryRule.from(entity)
            UserRuleDialog(
                onDismiss = { ruleToEdit = null },
                onSave = { merchant, min, max, category ->
                    ruleToEdit = null
                    vm.saveUserRule(merchant, min, max, category, replacingRuleId = entity.id) { saved ->
                        scope.launch {
                            snackbarHostState.showSnackbar(if (saved) "قانون به‌روز شد" else "نام پذیرنده خالی است")
                        }
                    }
                },
                initialMerchant = parsed?.merchantContains.orEmpty(),
                initialMinToman = parsed?.minToman,
                initialMaxToman = parsed?.maxToman,
                initialCategory = entity.category,
                editing = true
            )
        }

        if (userRuleDialogOpen) {
            UserRuleDialog(
                onDismiss = { userRuleDialogOpen = false },
                onSave = { merchant, min, max, category ->
                    userRuleDialogOpen = false
                    vm.saveUserRule(merchant, min, max, category) { saved ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (saved) "قانون ذخیره شد و پیشنهادهای منتظر تأیید به‌روز شدند" else "نام پذیرنده خالی است"
                            )
                        }
                    }
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }

    editorRequest?.let { request ->
        FinancePatternEditorSheet(
            request = request,
            onDismiss = { editorRequest = null },
            onSave = { draft ->
                vm.savePattern(draft) { saved ->
                    if (saved != null) {
                        editorRequest = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (draft.id == null) "الگو ذخیره شد" else "تغییرات الگو ذخیره شد"
                            )
                        }
                    }
                }
            }
        )
    }

    patternToDelete?.let { pattern ->
        AlertDialog(
            onDismissRequest = { patternToDelete = null },
            title = { Text("حذف الگوی «${maskSensitiveSms(pattern.name)}»؟") },
            text = { Text("تراکنش‌های قبلی باقی می‌مانند. پس از حذف، چند ثانیه فرصت بازگردانی داری.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        patternToDelete = null
                        vm.deletePattern(pattern) {
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "الگو حذف شد",
                                    actionLabel = "بازگردانی",
                                    duration = SnackbarDuration.Long
                                )
                                if (result == SnackbarResult.ActionPerformed) vm.restorePattern(pattern)
                            }
                        }
                    }
                ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { patternToDelete = null }) { Text("انصراف") } }
        )
    }

    ruleToForget?.let { rule ->
        AlertDialog(
            onDismissRequest = { ruleToForget = null },
            title = { Text("این یادگیری فراموش شود؟") },
            text = { Text("قاعده «${maskSensitiveSms(rule.displayValue)} ← ${rule.category}» حذف می‌شود و تراکنش‌های قبلی تغییر نمی‌کنند.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        ruleToForget = null
                        vm.deleteLearningRule(rule) {
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "قاعده شخصی فراموش شد",
                                    actionLabel = "بازگردانی",
                                    duration = SnackbarDuration.Long
                                )
                                if (result == SnackbarResult.ActionPerformed) vm.restoreLearningRule(rule)
                            }
                        }
                    }
                ) { Text("فراموش کن", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { ruleToForget = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun SmsLabHeader(onBack: () -> Unit) {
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
private fun SmsLabOverviewCard(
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
private fun SmsMetricBox(label: String, value: Int, tone: FinanceTone, modifier: Modifier = Modifier) {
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
private fun SmsLabTabs(selected: SmsLabTab, onSelect: (SmsLabTab) -> Unit) {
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
private fun SmsInboxScanIntro(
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
            Text("در حال بررسی پیامک‌های ۳۰ روز اخیر…", style = MaterialTheme.typography.bodySmall)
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
private fun SmsReasonBreakdownCard(report: SmsInboxReport) {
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
private fun SmsSampleFilters(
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
private fun SmsInboxSampleCard(sample: SmsInboxSample, onCreatePattern: () -> Unit) {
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
private fun SmsPatternListHeader(activeCount: Int, totalCount: Int, onAdd: () -> Unit) {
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
private fun SmsPatternCard(
    pattern: SmsPatternEntity,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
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
            Switch(checked = pattern.enabled, onCheckedChange = onToggle)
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
            OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Edit, contentDescription = null)
                Text(" ویرایش و تست")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف الگو", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SmsLearningIntroCard(rules: List<LearningRuleEntity>) {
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
private fun SmsLearningRuleCard(rule: LearningRuleEntity, onForget: () -> Unit, onEdit: (() -> Unit)? = null) {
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
private fun SmsLabEmptyCard(title: String, subtitle: String) {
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

@Composable
private fun FinancePatternEditorSheet(
    request: PatternEditorRequest,
    onDismiss: () -> Unit,
    onSave: (SmsPatternDraft) -> Unit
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

    ModalBottomSheet(onDismissRequest = onDismiss) {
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
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; touched = true },
                label = { Text("نام الگو") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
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
                    FilterChip(
                        selected = action == value,
                        onClick = { action = value; touched = true },
                        label = { Text(smsPatternActionLabel(value)) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it; touched = true },
                label = { Text("فرستنده شامل") },
                supportingText = { Text("مثلاً BankMellat؛ خالی باشد باید عبارت ضروری داشته باشی") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = terms,
                onValueChange = { terms = it; touched = true },
                label = { Text("عبارت‌های ضروری") },
                supportingText = { Text("با | جدا کن؛ همه عبارت‌ها باید در پیام باشند") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            if (action != "IGNORE") {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountMarker,
                    onValueChange = { amountMarker = it; touched = true },
                    label = { Text("کلمه دقیق قبل مبلغ") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = balanceMarker,
                        onValueChange = { balanceMarker = it; touched = true },
                        label = { Text("قبل مانده") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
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
                    FilterChip(selected = unit == "RIAL", onClick = { unit = "RIAL"; touched = true }, label = { Text("ریال") })
                    FilterChip(selected = unit == "TOMAN", onClick = { unit = "TOMAN"; touched = true }, label = { Text("تومان") })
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
            OutlinedTextField(
                value = sampleSender,
                onValueChange = { sampleSender = it },
                label = { Text("فرستنده نمونه") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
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
            Button(
                onClick = { onSave(draft) },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Text(if (request.draft.id == null) " ذخیره الگو" else " ذخیره تغییرات")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("انصراف") }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PatternPreviewCard(preview: PatternTestResult?, validationError: String?) {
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
