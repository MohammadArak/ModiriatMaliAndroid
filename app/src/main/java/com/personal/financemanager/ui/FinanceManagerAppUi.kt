package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.security.rememberPersistentAmountVisibility
import com.personal.financemanager.ui.theme.FinanceSizes
import kotlinx.coroutines.launch

private enum class AppTab(val title: String) {
    HOME("خانه"),
    TRANSACTIONS("تراکنش‌ها"),
    ANALYTICS("گزارش‌ها"),
    WEALTH("دارایی"),
    SETTINGS("تنظیمات")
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
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val patterns by vm.patterns.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val learningRules by vm.learningRules.collectAsStateWithLifecycle()
    val wealthItems by vm.wealthItems.collectAsStateWithLifecycle()
    val goalPortfolio by vm.goalPortfolio.collectAsStateWithLifecycle()
    val goalMovements by vm.goalMovements.collectAsStateWithLifecycle()
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var reviewOnly by rememberSaveable { mutableStateOf(false) }
    var importSmsRequested by rememberSaveable { mutableStateOf(false) }
    var amountsVisible by rememberPersistentAmountVisibility()
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun showDeleteUndo(transaction: TransactionEntity) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "تراکنش حذف شد",
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                vm.restoreTransaction(transaction)
            }
        }
    }

    fun showEditUndo(
        transaction: TransactionEntity,
        type: String,
        category: String,
        reason: String?,
        message: String
    ) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                vm.restoreTransaction(transaction)
            } else {
                val shouldLearn = transaction.status == "PENDING" ||
                    transaction.type != type ||
                    transaction.category != category
                if (shouldLearn) {
                    vm.learnFromTransactionEdit(transaction, type, category, reason)
                }
            }
        }
    }

    fun deleteWithUndo(transaction: TransactionEntity, afterDelete: () -> Unit = {}) {
        vm.deleteTransaction(transaction) {
            afterDelete()
            showDeleteUndo(transaction)
        }
    }

    fun quickConfirmWithUndo(transaction: TransactionEntity) {
        val category = transaction.suggestedCategory ?: return
        vm.acceptSuggestion(
            transaction = transaction,
            amountUnit = transaction.amountUnit,
            onComplete = {
                showEditUndo(
                    transaction = transaction,
                    type = transaction.type,
                    category = category,
                    reason = transaction.suggestedReason,
                    message = "تراکنش تأیید شد"
                )
            }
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                if (selected == null && tab != AppTab.WEALTH) {
                    SnackbarHost(hostState = snackbarHostState)
                }
            },
            bottomBar = {
                if (!useRail) {
                    FinanceBottomBar(
                        current = tab,
                        pendingCount = pending.size,
                        onSelect = {
                            tab = it
                            if (it == AppTab.TRANSACTIONS) reviewOnly = false
                        }
                    )
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                if (useRail) {
                    FinanceNavigationRail(
                        current = tab,
                        pendingCount = pending.size,
                        onSelect = {
                            tab = it
                            if (it == AppTab.TRANSACTIONS) reviewOnly = false
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = FinanceSizes.maxContentWidth)
                    ) {
                        when (tab) {
                            AppTab.HOME -> FinanceHomeScreen(
                                snapshot = snapshot,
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
                                onSaveItem = { id, kind, title, category, amount, note, include, done ->
                                    vm.saveWealthItem(
                                        id = id,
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
                                onRestoreGoalMovement = vm::restoreGoalMovement
                            )

                            AppTab.TRANSACTIONS -> FinanceTransactionListScreen(
                                rows = transactions,
                                reviewOnly = reviewOnly,
                                onReviewModeChange = { reviewOnly = it },
                                amountsVisible = amountsVisible,
                                onAmountsVisibilityChange = { amountsVisible = it },
                                onClick = { selected = it },
                                onQuickConfirm = ::quickConfirmWithUndo,
                                onDelete = { transaction -> deleteWithUndo(transaction) }
                            )

                            AppTab.ANALYTICS -> FinanceAnalyticsScreen(
                                snapshot = snapshot,
                                transactions = transactions,
                                budgets = budgets,
                                amountsVisible = amountsVisible,
                                onAmountsVisibilityChange = { amountsVisible = it },
                                snackbarHostState = snackbarHostState,
                                onOpenTransaction = { transaction ->
                                    reviewOnly = transaction.status == "PENDING"
                                    selected = transaction
                                },
                                onSetBudget = { category, limit, done ->
                                    vm.setBudget(category, limit, done)
                                },
                                onToggleBudget = { category, enabled, done ->
                                    vm.toggleBudget(category, enabled, done)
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
        }
    }

    selected?.let { tx ->
        FinanceReviewSheet(
            transaction = tx,
            amountsVisible = amountsVisible,
            snackbarHostState = snackbarHostState,
            onDismiss = { selected = null },
            onAcceptSuggestion = { amountUnit ->
                tx.suggestedCategory?.let { category ->
                    val next = pending.firstOrNull { it.id != tx.id }
                    vm.acceptSuggestion(
                        transaction = tx,
                        amountUnit = amountUnit,
                        onComplete = {
                            selected = if (reviewOnly && tx.status == "PENDING") next else null
                            showEditUndo(
                                transaction = tx,
                                type = tx.type,
                                category = category,
                                reason = tx.suggestedReason,
                                message = "تراکنش تأیید شد"
                            )
                        }
                    )
                }
            },
            onSave = { type, category, reason, amountUnit ->
                val next = pending.firstOrNull { it.id != tx.id }
                vm.updateTransaction(
                    transaction = tx,
                    type = type,
                    category = category,
                    reason = reason,
                    amountUnit = amountUnit,
                    onComplete = {
                        selected = if (reviewOnly && tx.status == "PENDING") next else null
                        showEditUndo(
                            transaction = tx,
                            type = type,
                            category = category,
                            reason = reason,
                            message = if (tx.status == "PENDING") "تراکنش تأیید شد" else "تغییرات ذخیره شد"
                        )
                    }
                )
            },
            onDelete = {
                deleteWithUndo(tx) { selected = null }
            }
        )
    }
}

@Composable
private fun FinanceNavigationRail(
    current: AppTab,
    pendingCount: Int,
    onSelect: (AppTab) -> Unit
) {
    NavigationRail(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        AppTab.entries.forEach { item ->
            NavigationRailItem(
                selected = current == item,
                onClick = { onSelect(item) },
                icon = {
                    NavigationIcon(item = item, pendingCount = pendingCount)
                },
                label = { Text(item.title, style = MaterialTheme.typography.labelMedium) }
            )
        }
    }
}

@Composable
private fun NavigationIcon(item: AppTab, pendingCount: Int) {
    Box {
        val icon = when (item) {
            AppTab.HOME -> Icons.Rounded.Home
            AppTab.WEALTH -> Icons.Rounded.AccountBalanceWallet
            AppTab.TRANSACTIONS -> Icons.AutoMirrored.Rounded.ReceiptLong
            AppTab.ANALYTICS -> Icons.Rounded.BarChart
            AppTab.SETTINGS -> Icons.Rounded.Settings
        }
        Icon(icon, contentDescription = item.title)
        if (item == AppTab.TRANSACTIONS && pendingCount > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(17.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.error
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        MoneyFormatter.toPersianDigits(pendingCount.coerceAtMost(9).toString()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onError
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceBottomBar(
    current: AppTab,
    pendingCount: Int,
    onSelect: (AppTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            AppTab.entries.forEach { item ->
                NavigationBarItem(
                    selected = current == item,
                    onClick = { onSelect(item) },
                    icon = { NavigationIcon(item = item, pendingCount = pendingCount) },
                    label = { Text(item.title, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
