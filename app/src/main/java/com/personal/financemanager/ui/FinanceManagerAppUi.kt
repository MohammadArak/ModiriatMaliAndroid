package com.personal.financemanager.ui

import androidx.compose.ui.platform.LocalContext
import com.personal.financemanager.security.PrivacyPreferences
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.personal.financemanager.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.financemanager.data.PersonalCategoryModel
import com.personal.financemanager.data.TransactionEntity
import kotlinx.coroutines.launch

private enum class AppTab(
    val title: String,
    @DrawableRes val selectedIcon: Int,
    @DrawableRes val unselectedIcon: Int
) {
    HOME("خانه", R.drawable.nav_home_filled, R.drawable.nav_home_outline),
    TRANSACTIONS("تراکنش‌ها", R.drawable.nav_transactions_filled, R.drawable.nav_transactions_outline),
    ANALYTICS("گزارش‌ها", R.drawable.nav_reports_filled, R.drawable.nav_reports_outline),
    WEALTH("دارایی", R.drawable.nav_wealth_filled, R.drawable.nav_wealth_outline),
    SETTINGS("تنظیمات", R.drawable.nav_settings_filled, R.drawable.nav_settings_outline)
}

@Composable
internal fun FinanceManagerAppUi(
    vm: FinanceViewModel = viewModel(),
    requestedTransactionId: String? = null,
    onTransactionRequestHandled: () -> Unit = {}
) {
    FinanceManagerContent(vm, requestedTransactionId, onTransactionRequestHandled)
}

@Composable
private fun FinanceManagerContent(
    vm: FinanceViewModel,
    requestedTransactionId: String?,
    onTransactionRequestHandled: () -> Unit
) {
    val displaySettings by vm.displaySettings.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val duplicateReport by vm.duplicateReport.collectAsStateWithLifecycle()
    val duplicateBusy by vm.duplicateBusy.collectAsStateWithLifecycle()
    val lastDeletion by vm.lastDeletion.collectAsStateWithLifecycle()
    var showDuplicateReview by rememberSaveable { mutableStateOf(false) }
    val installments by vm.installments.collectAsStateWithLifecycle()
    val legacyInstallmentTotals by vm.legacyInstallmentTotals.collectAsStateWithLifecycle()
    val installmentReminders by vm.installmentReminders.collectAsStateWithLifecycle()
    var wealthSectionRequest by remember { mutableStateOf<WealthScreenSection?>(null) }
    var ruleDraft by remember { mutableStateOf<Pair<String, String>?>(null) }
    var transactionQueryRequest by remember { mutableStateOf<String?>(null) }
    val appContext = LocalContext.current.applicationContext
    val importStats = remember { com.personal.financemanager.sms.ImportStatsStore.get(appContext) }
    val duplicateNotice by importStats.notice.collectAsStateWithLifecycle()
    // Tags used before, most frequent first, offered as one-tap suggestions.
    val knownTags = remember(transactions) {
        transactions.flatMap { com.personal.financemanager.data.TransactionTags.parse(it.tags) }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    }
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val reportSnapshot by vm.reportSnapshot.collectAsStateWithLifecycle()
    val patterns by vm.patterns.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val learningRules by vm.learningRules.collectAsStateWithLifecycle()
    val wealthItems by vm.wealthItems.collectAsStateWithLifecycle()
    val goalPortfolio by vm.goalPortfolio.collectAsStateWithLifecycle()
    val goalMovements by vm.goalMovements.collectAsStateWithLifecycle()
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()
    val syncSchedulingRetryNeeded by vm.syncSchedulingRetryNeeded.collectAsStateWithLifecycle()
    val syncSchedulingBusy by vm.syncSchedulingBusy.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var reviewOnly by rememberSaveable { mutableStateOf(false) }
    var importSmsRequested by rememberSaveable { mutableStateOf(false) }
    // "Hide amounts" in privacy settings decides how the app opens; the eye button then
    // reveals or hides amounts for the current session only.
    val context = LocalContext.current
    var amountsVisible by rememberSaveable {
        mutableStateOf(!PrivacyPreferences.get(context).hideAmounts)
    }
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // One message at a time: a new confirmation replaces the previous snackbar instead of
    // queueing behind it (queued long snackbars kept announcing saves after the sheet closed).
    suspend fun showSingleSnackbar(message: String): SnackbarResult {
        snackbarHostState.currentSnackbarData?.dismiss()
        return snackbarHostState.showSnackbar(
            message = message,
            actionLabel = "بازگردانی",
            duration = SnackbarDuration.Short
        )
    }

    fun showDeleteUndo(receipt: com.personal.financemanager.data.DuplicateDeleteReceipt) {
        scope.launch {
            val result = showSingleSnackbar("تراکنش حذف شد؛ بازگردانی در صفحهٔ تراکنش‌ها هم در دسترس است")
            if (result == SnackbarResult.ActionPerformed) {
                vm.undoDeletion(receipt) { restored ->
                    if (!restored) scope.launch {
                        snackbarHostState.showSnackbar("بازگردانی انجام نشد؛ رکورد تغییر کرده یا حذف تازه‌ای انجام شده است")
                    }
                }
            }
        }
    }

    fun showEditUndo(receipt: com.personal.financemanager.data.TransactionEditReceipt, message: String) {
        scope.launch {
            val result = showSingleSnackbar(message)
            if (result == SnackbarResult.ActionPerformed) {
                vm.undoTransactionEdit(receipt) { restored ->
                    if (!restored) scope.launch {
                        snackbarHostState.showSnackbar("بازگردانی ویرایش انجام نشد؛ رکورد تغییر کرده یا حذف شده است")
                    }
                }
            } else if (receipt.shouldLearn) {
                vm.learnFromTransactionEdit(receipt)
            }
        }
    }

    fun handleEditResult(transaction: TransactionEntity,
        result: com.personal.financemanager.data.TransactionEditResult?, message: String,
        afterSave: () -> Unit = {}) {
        if (result is com.personal.financemanager.data.TransactionEditResult.Saved) {
            afterSave()
            showEditUndo(result.receipt, message)
        } else {
            if (result == com.personal.financemanager.data.TransactionEditResult.Changed && selected?.id == transaction.id) selected = null
            scope.launch { snackbarHostState.showSnackbar(when (result) {
                com.personal.financemanager.data.TransactionEditResult.Changed -> "تراکنش تغییر کرده یا حذف شده است؛ جزئیات را دوباره باز کن و اطلاعات تازه را بررسی کن"
                com.personal.financemanager.data.TransactionEditResult.Invalid -> "ذخیره انجام نشد؛ دسته‌بندی و اطلاعات ورودی را بررسی کن"
                else -> "ذخیره انجام نشد؛ دوباره تلاش کن"
            }) }
        }
    }

    fun deleteWithUndo(transaction: TransactionEntity, afterDelete: () -> Unit = {}) {
        vm.deleteTransaction(transaction) { result ->
            when (result) {
                is com.personal.financemanager.data.TransactionDeleteResult.Deleted -> {
                    afterDelete()
                    showDeleteUndo(result.receipt)
                }
                else -> {
                    if (result != null && selected?.id == transaction.id) selected = null
                    scope.launch {
                        snackbarHostState.showSnackbar(if (result == null) "حذف انجام نشد؛ دوباره تلاش کن"
                            else "تراکنش تغییر کرده یا حذف شده است؛ جزئیات را دوباره باز کن و اطلاعات تازه را تأیید کن")
                    }
                }
            }
        }
    }

    fun quickConfirmWithUndo(transaction: TransactionEntity) {
        val category = transaction.suggestedCategory ?: return
        vm.acceptSuggestion(
            transaction = transaction,
            amountUnit = transaction.amountUnit,
            onComplete = { result -> handleEditResult(transaction, result, "تراکنش تأیید شد") }
        )
    }

    LaunchedEffect(requestedTransactionId, transactions) {
        val requestedId = requestedTransactionId ?: return@LaunchedEffect
        val transaction = transactions.firstOrNull { it.id == requestedId } ?: return@LaunchedEffect
        tab = AppTab.TRANSACTIONS
        reviewOnly = transaction.status == "PENDING"
        selected = transaction
        onTransactionRequestHandled()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            if (selected == null && tab != AppTab.WEALTH) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        bottomBar = {
            FinanceBottomBar(
                current = tab,
                pendingCount = pending.size,
                onSelect = {
                    tab = it
                    if (it == AppTab.TRANSACTIONS) reviewOnly = false
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            FinanceSyncRetryBanner(syncSchedulingRetryNeeded, syncSchedulingBusy, vm::retrySyncScheduling)
            Box(Modifier.weight(1f).fillMaxSize()) {
            when (tab) {
                AppTab.HOME -> FinanceHomeScreen(
                    snapshot = reportSnapshot,
                    onReportScopeChange = vm::setReportScope,
                    displaySettings = displaySettings,
                    onToggleSection = vm::toggleHomeSection,
                    transactions = transactions,
                    pendingCount = pending.size,
                    onReview = {
                        reviewOnly = pending.isNotEmpty()
                        tab = AppTab.TRANSACTIONS
                    },
                    onImportSms = {
                        importSmsRequested = true
                        tab = AppTab.SETTINGS
                    },
                    onOpenWealth = { tab = AppTab.WEALTH },
                    installments = installments,
                    onOpenInstallments = {
                        wealthSectionRequest = WealthScreenSection.INSTALLMENTS
                        tab = AppTab.WEALTH
                    },
                    onOpenAnalytics = { tab = AppTab.ANALYTICS },
                    onOpenTransactions = {
                        reviewOnly = false
                        tab = AppTab.TRANSACTIONS
                    },
                    onOpenTransaction = { transaction ->
                        reviewOnly = transaction.status == "PENDING"
                        tab = AppTab.TRANSACTIONS
                        selected = transaction
                    },
                    goalPortfolio = goalPortfolio,
                    syncConfigured = serverState.configured,
                    lastSyncAt = serverState.lastSyncAt,
                    syncError = serverState.lastError,
                    pendingSyncCount = pendingSync,
                    onOpenSettings = { tab = AppTab.SETTINGS },
                    amountsVisible = amountsVisible,
                    onAmountsVisibilityChange = { amountsVisible = it }
                )

                AppTab.WEALTH -> FinanceWealthScreen(
                    snapshot = snapshot,
                    wealthItems = wealthItems,
                    goalPortfolio = goalPortfolio,
                    goalMovements = goalMovements,
                    amountsVisible = amountsVisible,
                    onAmountsVisibilityChange = { amountsVisible = it },
                    snackbarHostState = snackbarHostState,
                    onSaveItem = { expected, kind, title, category, amount, note, include, done ->
                        vm.saveWealthItem(
                            expected = expected,
                            kind = kind,
                            title = title,
                            category = category,
                            amountToman = amount,
                            note = note,
                            includeInNetWorth = include,
                            onComplete = done
                        )
                    },
                    onDeleteItem = { item, done -> vm.deleteWealthItem(item, done) },
                    onRestoreItem = vm::restoreWealthItem,
                    onSaveGoal = { id, title, category, target, targetDate, priority, done ->
                        vm.saveGoal(
                            id = id,
                            title = title,
                            category = category,
                            targetAmountToman = target,
                            targetDateAt = targetDate,
                            priority = priority,
                            onComplete = done
                        )
                    },
                    onDeleteGoal = { goal, done -> vm.deleteGoal(goal, done) },
                    onRestoreDeletedGoal = vm::restoreDeletedGoal,
                    onRestoreGoalSnapshot = vm::restoreGoalSnapshot,
                    onSetGoalStatus = { goal, status, done ->
                        vm.setGoalStatus(goal, status, done)
                    },
                    onGoalMovement = { goalId, amount, note, done ->
                        vm.addGoalMovement(goalId, amount, note, done)
                    },
                    onDeleteGoalMovement = { movement, done ->
                        vm.deleteGoalMovement(movement, done)
                    },
                    onRestoreGoalMovement = vm::restoreGoalMovement,
                    installments = installments,
                    installmentPayments = transactions,
                    legacyInstallmentTotals = legacyInstallmentTotals,
                    onAssignLegacyInstallmentTotal = vm::assignLegacyInstallmentTotal,
                    onMoveInstallmentPayments = vm::moveInstallmentPayments,
                    onSetInstallmentTotal = { id, total, done ->
                        vm.setInstallmentTotal(id, total, installments.firstOrNull { it.id == id }?.title.orEmpty(), done)
                    },
                    installmentRemindersEnabled = installmentReminders,
                    onInstallmentRemindersChange = vm::setInstallmentReminders,
                    requestedSection = wealthSectionRequest,
                    onSectionRequestHandled = { wealthSectionRequest = null }
                )

                AppTab.TRANSACTIONS -> FinanceTransactionListScreen(
                    rows = transactions,
                    reviewOnly = reviewOnly,
                    onReviewModeChange = { reviewOnly = it },
                    amountsVisible = amountsVisible,
                    onAmountsVisibilityChange = { amountsVisible = it },
                    onClick = { selected = it },
                    onQuickConfirm = ::quickConfirmWithUndo,
                    onDelete = { transaction -> deleteWithUndo(transaction) },
                    requestedQuery = transactionQueryRequest,
                    onQueryRequestHandled = { transactionQueryRequest = null },
                    duplicateNotice = duplicateNotice,
                    onDismissDuplicateNotice = { importStats.dismiss() },
                    duplicateCandidateCount = duplicateReport.candidates.size,
                    onOpenDuplicateReview = { showDuplicateReview = true },
                    compact = displaySettings.compactTransactions,
                    onCompactChange = vm::setCompactTransactions,
                    deletionUndoAvailable = lastDeletion != null,
                    deletionBusy = duplicateBusy,
                    onUndoDeletion = { vm.undoLastDuplicateDeletion { restored -> scope.launch {
                        snackbarHostState.showSnackbar(if (restored) "تراکنش بازگردانده شد"
                            else "بازگردانی انجام نشد؛ اطلاعات تازه را بررسی کن")
                    } } }
                )

                AppTab.ANALYTICS -> FinanceAnalyticsScreen(
                    snapshot = reportSnapshot,
                    onReportScopeChange = vm::setReportScope,
                    transactions = transactions.filter(reportSnapshot.reportScope::includes),
                    budgets = budgets,
                    onOpenTag = { tag ->
                        reviewOnly = false
                        transactionQueryRequest = "#$tag"
                        tab = AppTab.TRANSACTIONS
                    },
                    amountsVisible = amountsVisible,
                    onAmountsVisibilityChange = { amountsVisible = it },
                    snackbarHostState = snackbarHostState,
                    onOpenTransaction = { transaction ->
                        reviewOnly = transaction.status == "PENDING"
                        selected = transaction
                    },
                    onSetBudget = { category, limit, expected, done ->
                        vm.setBudget(category, limit, expected, done)
                    },
                    onToggleBudget = { budget, enabled, done ->
                        vm.toggleBudget(budget, enabled, done)
                    },
                    onDeleteBudget = { budget, done ->
                        vm.deleteBudget(budget, done)
                    },
                    onRestoreBudget = vm::restoreBudget
                )

                AppTab.SETTINGS -> FinanceSettingsScreen(
                    vm = vm,
                    patterns = patterns,
                    learningRules = learningRules,
                    initialUrl = serverState.baseUrl,
                    hasSavedKey = serverState.hasApiKey,
                    lastSyncAt = serverState.lastSyncAt,
                    lastError = serverState.lastError,
                    pendingSync = pendingSync,
                    importRequested = importSmsRequested,
                    onImportRequestHandled = { importSmsRequested = false }
                )
            }
            }
        }
    }

    ruleDraft?.let { (merchant, category) ->
        UserRuleDialog(
            onDismiss = { ruleDraft = null },
            onSave = { name, min, max, chosen ->
                ruleDraft = null
                vm.saveUserRule(name, min, max, chosen) { saved ->
                    if (saved) scope.launch { snackbarHostState.showSnackbar("قانون ذخیره شد؛ از این به بعد خودکار اعمال می‌شود") }
                }
            },
            initialMerchant = merchant,
            initialCategory = category
        )
    }

    if (showDuplicateReview) {
        fun duplicateMessage(message: String) { scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        } }
        FinanceDuplicateReviewSheet(duplicateReport, amountsVisible, duplicateBusy,
            canUndo = lastDeletion != null,
            onUndo = { vm.undoLastDuplicateDeletion { restored ->
                duplicateMessage(if (restored) "تراکنش بازگردانده شد" else "رکورد تغییر کرده است؛ بازگردانی خودکار انجام نشد")
            } },
            onDismiss = { showDuplicateReview = false },
            onKeepBoth = { candidate -> vm.keepBothDuplicates(candidate) { saved ->
                duplicateMessage(if (saved) "هر دو نسخه حفظ شدند" else "ثبت انتخاب انجام نشد؛ دوباره تلاش کن")
            } },
            onRemove = { candidate, id -> vm.removeReviewedDuplicate(candidate, id) { result ->
                duplicateMessage(when (result) {
                    is com.personal.financemanager.data.DuplicateDeleteResult.Deleted -> "نسخهٔ انتخاب‌شده حذف شد؛ بازگردانی در صفحهٔ بررسی در دسترس است"
                    com.personal.financemanager.data.DuplicateDeleteResult.Changed -> "یکی از رکوردها تغییر کرده است؛ نسخه‌های تازه را بررسی کن"
                    com.personal.financemanager.data.DuplicateDeleteResult.Linked -> "این رکورد به اقساط یا پیام تکمیلی متصل است؛ از جزئیات آن بررسی کن"
                    null -> "حذف انجام نشد؛ دوباره تلاش کن"
                })
            } },
            onOpen = { row -> showDuplicateReview = false; selected = row },
            onReset = { vm.resetDuplicateReviews { saved -> if (!saved) duplicateMessage("بازکردن بررسی‌ها انجام نشد") } },
            snackbarHostState = snackbarHostState)
    }

    selected?.let { tx ->
        val alternatives = remember(tx, transactions) {
            if (tx.status == "PENDING") PersonalCategoryModel.rank(tx, transactions) else emptyList()
        }
        FinanceReviewSheet(
            transaction = tx,
            alternatives = alternatives,
            onCreateRule = { merchant, category -> ruleDraft = merchant to category },
            knownTags = knownTags,
            busy = duplicateBusy,
            amountsVisible = amountsVisible,
            snackbarHostState = snackbarHostState,
            onDismiss = { selected = null },
            onAcceptSuggestion = { amountUnit ->
                tx.suggestedCategory?.let { category ->
                    val next = pending.firstOrNull { it.id != tx.id }
                    vm.acceptSuggestion(
                        transaction = tx,
                        amountUnit = amountUnit,
                        onComplete = { result -> handleEditResult(tx, result, "تراکنش تأیید شد") {
                            if (selected?.id == tx.id) selected = if (reviewOnly && tx.status == "PENDING") next else null
                        } }
                    )
                }
            },
            onSave = { type, category, reason, amountUnit, extras ->
                val next = pending.firstOrNull { it.id != tx.id }
                vm.updateTransaction(
                    transaction = tx,
                    type = type,
                    category = category,
                    reason = reason,
                    amountUnit = amountUnit,
                    tags = extras.tags,
                    splits = extras.splits,
                    onComplete = { result -> handleEditResult(tx, result,
                        if (tx.status == "PENDING") "تراکنش تأیید شد" else "تغییرات ذخیره شد") {
                        if (selected?.id == tx.id) selected = if (reviewOnly && tx.status == "PENDING") next else null
                    } }
                )
            },
            onDelete = {
                deleteWithUndo(tx) { selected = null }
            }
        )
    }
}

@Composable
private fun FinanceBottomBar(
    current: AppTab,
    pendingCount: Int,
    onSelect: (AppTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        AppTab.entries.forEach { item ->
            val selected = current == item
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(item) },
                icon = {
                    // Material Symbols: filled when selected, outlined otherwise.
                    val icon = painterResource(if (selected) item.selectedIcon else item.unselectedIcon)
                    if (item == AppTab.TRANSACTIONS && pendingCount > 0) {
                        val badgeText = MoneyFormatter.toPersianDigits(
                            if (pendingCount > 99) "99+" else pendingCount.toString()
                        )
                        BadgedBox(
                            badge = {
                                Badge(
                                    modifier = Modifier.semantics {
                                        contentDescription = "$badgeText تراکنش منتظر بررسی"
                                    }
                                ) { Text(badgeText) }
                            }
                        ) {
                            Icon(icon, contentDescription = null)
                        }
                    } else {
                        Icon(icon, contentDescription = null)
                    }
                },
                label = {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
