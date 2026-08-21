package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Savings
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.financemanager.data.TransactionEntity

private enum class AppTab(val title: String) {
    HOME("خانه"),
    WEALTH("دارایی"),
    TRANSACTIONS("تراکنش‌ها"),
    ANALYTICS("تحلیل"),
    SETTINGS("تنظیمات")
}

@Composable
fun FinanceManagerAppUi(vm: FinanceViewModel = viewModel()) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FinanceManagerContent(vm)
    }
}

@Composable
private fun FinanceManagerContent(vm: FinanceViewModel) {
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
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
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
                    onOpenWealth = { tab = AppTab.WEALTH },
                    onOpenAnalytics = { tab = AppTab.ANALYTICS },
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
                    initialKey = serverState.apiKey,
                    lastError = serverState.lastError,
                    pendingSync = pendingSync
                )
            }
        }
    }

    selected?.let { tx ->
        FinanceReviewSheet(
            transaction = tx,
            onDismiss = { selected = null },
            onAcceptSuggestion = {
                vm.acceptSuggestion(tx)
                selected = null
            },
            onSave = { category, reason ->
                vm.confirm(tx, category, reason)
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
        modifier = Modifier.navigationBarsPadding(),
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
                                AppTab.WEALTH -> Icons.Rounded.Savings
                                AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
                                AppTab.ANALYTICS -> Icons.Rounded.Analytics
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
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onError
                                        )
                                    }
                                }
                            }
                        }
                    },
                    label = { Text(item.title, fontSize = 10.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
