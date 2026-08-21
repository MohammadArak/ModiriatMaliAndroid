package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.financemanager.data.TransactionEntity

private enum class AppTab(val title: String) {
    HOME("خانه"),
    TRANSACTIONS("تراکنش‌ها"),
    ANALYTICS("گزارش‌ها"),
    WEALTH("اهداف"),
    SETTINGS("تنظیمات")
}

@Composable
fun FinanceManagerAppUi(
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
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var reviewOnly by rememberSaveable { mutableStateOf(false) }
    var importSmsRequested by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }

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
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (tab) {
                AppTab.HOME -> FinanceHomeScreenV09(
                    snapshot = snapshot,
                    transactions = transactions,
                    pendingCount = pending.size,
                    onReview = {
                        reviewOnly = true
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
                    goalPortfolio = goalPortfolio
                )

                AppTab.WEALTH -> FinanceWealthScreen(
                    snapshot = snapshot,
                    wealthItems = wealthItems,
                    goalPortfolio = goalPortfolio,
                    onSaveItem = vm::saveWealthItem,
                    onDeleteItem = vm::deleteWealthItem,
                    onSaveGoal = vm::saveGoal,
                    onDeleteGoal = vm::deleteGoal,
                    onGoalMovement = vm::addGoalMovement
                )

                AppTab.TRANSACTIONS -> FinanceTransactionListScreen(
                    rows = transactions,
                    pendingRows = pending,
                    reviewOnly = reviewOnly,
                    onReviewModeChange = { reviewOnly = it },
                    onClick = { selected = it }
                )

                AppTab.ANALYTICS -> FinanceAnalyticsScreen(
                    snapshot = snapshot,
                    budgets = budgets,
                    onSetBudget = vm::setBudget,
                    onToggleBudget = vm::toggleBudget,
                    onDeleteBudget = vm::deleteBudget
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

    selected?.let { tx ->
        FinanceReviewSheet(
            transaction = tx,
            onDismiss = { selected = null },
            onAcceptSuggestion = { amountUnit ->
                vm.acceptSuggestion(tx, amountUnit)
                selected = null
            },
            onSave = { category, reason, amountUnit ->
                vm.confirm(tx, category, reason, amountUnit)
                selected = null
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
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp
    ) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            AppTab.entries.forEach { item ->
                NavigationBarItem(
                    selected = current == item,
                    onClick = { onSelect(item) },
                    icon = {
                        Box {
                            val icon = when (item) {
                                AppTab.HOME -> Icons.Rounded.Home
                                AppTab.WEALTH -> Icons.Rounded.AccountBalanceWallet
                                AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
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
                                            MoneyFormatter.toPersianDigits(
                                                pendingCount.coerceAtMost(9).toString()
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onError
                                        )
                                    }
                                }
                            }
                        }
                    },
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
