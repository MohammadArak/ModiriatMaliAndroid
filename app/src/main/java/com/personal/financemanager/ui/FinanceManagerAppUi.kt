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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
    TRANSACTIONS("تراکنش‌ها"),
    REVIEW("بررسی"),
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
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding(),
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            Box {
                                val icon = when (item) {
                                    AppTab.HOME -> Icons.Rounded.Home
                                    AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
                                    AppTab.REVIEW -> Icons.Rounded.NotificationsActive
                                    AppTab.ANALYTICS -> Icons.Rounded.Analytics
                                    AppTab.SETTINGS -> Icons.Rounded.Settings
                                }
                                Icon(icon, contentDescription = item.title)
                                if (item == AppTab.REVIEW && pending.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .size(16.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                MoneyFormatter.toPersianDigits(
                                                    pending.size.coerceAtMost(9).toString()
                                                ),
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onError
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        label = { Text(item.title, fontSize = 10.sp) }
                    )
                }
            }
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
                    onReview = { tab = AppTab.REVIEW },
                    onOpenAnalytics = { tab = AppTab.ANALYTICS }
                )

                AppTab.TRANSACTIONS -> FinanceTransactionListScreen(
                    rows = transactions,
                    onClick = { selected = it }
                )

                AppTab.REVIEW -> FinanceReviewListScreen(
                    rows = pending,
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
