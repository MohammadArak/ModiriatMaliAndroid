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
import androidx.compose.foundation.lazy.rememberLazyListState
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

internal enum class SmsLabTab(val label: String) {
    REPORT("گزارش"),
    PATTERNS("الگوها"),
    LEARNING("یادگیری")
}

internal data class PatternEditorRequest(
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
    val listStates = SmsLabTab.entries.associateWith { rememberLazyListState() }
    var report by remember { mutableStateOf<SmsInboxReport?>(null) }
    var scanning by remember { mutableStateOf(false) }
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
            state = listStates.getValue(selectedTab),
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
