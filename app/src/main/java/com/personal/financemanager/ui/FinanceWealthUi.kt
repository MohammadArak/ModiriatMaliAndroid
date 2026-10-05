package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.GoalUndoReceipt
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.data.WealthUndoReceipt
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

internal enum class WealthScreenSection(val label: String) {
    OVERVIEW("نمای کلی"),
    ITEMS("دارایی و بدهی"),
    INSTALLMENTS("اقساط"),
    GOALS("هدف‌ها")
}

@Composable
internal fun FinanceWealthScreen(
    snapshot: FinanceSnapshot,
    wealthItems: List<WealthItemEntity>,
    goalPortfolio: GoalPortfolio,
    goalMovements: List<GoalMovementEntity>,
    amountsVisible: Boolean,
    onAmountsVisibilityChange: (Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    onSaveItem: (
        WealthItemEntity?, String, String, String, Long, String?, Boolean,
        (WealthUndoReceipt?) -> Unit
    ) -> Unit,
    onDeleteItem: (WealthItemEntity, (WealthUndoReceipt?) -> Unit) -> Unit,
    onRestoreItem: (WealthUndoReceipt, (Boolean) -> Unit) -> Unit,
    onSaveGoal: (
        FinancialGoalEntity?, String, String, Long, Long?, String,
        (GoalUndoReceipt?) -> Unit
    ) -> Unit,
    onDeleteGoal: (FinancialGoalEntity, (GoalUndoReceipt?) -> Unit) -> Unit,
    onRestoreGoal: (GoalUndoReceipt, (Boolean) -> Unit) -> Unit,
    onSetGoalStatus: (FinancialGoalEntity, String, (GoalUndoReceipt?) -> Unit) -> Unit,
    onGoalMovement: (FinancialGoalEntity, Long, String?, (GoalUndoReceipt?) -> Unit) -> Unit,
    onDeleteGoalMovement: (GoalMovementEntity, (GoalUndoReceipt?) -> Unit) -> Unit,
    installments: List<InstallmentSeries> = emptyList(),
    installmentPayments: List<com.personal.financemanager.data.TransactionEntity> = emptyList(),
    legacyInstallmentTotals: Map<String, Int> = emptyMap(),
    onAssignLegacyInstallmentTotal: (String, String, Int?, String, (Boolean) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onMoveInstallmentPayments: (String, Set<String>, String?, Int?, (Boolean) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onSetInstallmentTotal: (String, Int?, (Boolean) -> Unit) -> Unit = { _, _, _ -> },
    installmentRemindersEnabled: Boolean = true,
    onInstallmentRemindersChange: (Boolean) -> Unit = {},
    requestedSection: WealthScreenSection? = null,
    onSectionRequestHandled: () -> Unit = {}
) {
    var section by rememberSaveable { mutableStateOf(WealthScreenSection.OVERVIEW) }
    LaunchedEffect(requestedSection) {
        requestedSection?.let {
            section = it
            onSectionRequestHandled()
        }
    }
    var totalDialogSeriesId by rememberSaveable { mutableStateOf<String?>(null) }
    var itemFilter by rememberSaveable { mutableStateOf(WealthItemFilter.ALL) }
    var goalFilter by rememberSaveable { mutableStateOf(GoalListFilter.ACTIVE) }

    var itemEditorOpen by rememberSaveable { mutableStateOf(false) }
    var itemEditorKind by rememberSaveable { mutableStateOf("ASSET") }
    var editingItem by remember { mutableStateOf<WealthItemEntity?>(null) }
    var itemSaveError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<WealthItemEntity?>(null) }

    var goalEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    var goalSaveError by remember { mutableStateOf<String?>(null) }
    var movementSaveError by remember { mutableStateOf<String?>(null) }
    var movementGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var withdrawing by rememberSaveable { mutableStateOf(false) }
    var selectedGoalId by rememberSaveable { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val selectedGoal = selectedGoalId?.let { id ->
        goalPortfolio.goals.firstOrNull { it.goal.id == id }
    }

    fun showUndo(message: String, undo: () -> Unit) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun restoreItem(receipt: WealthUndoReceipt) {
        onRestoreItem(receipt) { restored ->
            if (!restored) scope.launch {
                snackbarHostState.showSnackbar("مورد مالی تغییر کرده؛ بازگردانی انجام نشد.")
            }
        }
    }

    fun openNewItem(kind: String) {
        itemSaveError = null
        itemEditorKind = kind
        editingItem = null
        itemEditorOpen = true
    }

    fun restoreGoal(receipt: GoalUndoReceipt) {
        onRestoreGoal(receipt) { restored ->
            if (!restored) scope.launch {
                snackbarHostState.showSnackbar("هدف یا گردش‌های آن تغییر کرده؛ بازگردانی انجام نشد.")
            }
        }
    }

    fun openGoalEditor(goal: FinancialGoalEntity? = null) {
        goalSaveError = null
        selectedGoalId = null
        editingGoal = goal
        goalEditorOpen = true
    }

    fun openMovement(goalId: String, isWithdrawal: Boolean) {
        movementSaveError = null
        selectedGoalId = null
        movementGoalId = goalId
        withdrawing = isWithdrawal
    }

    installments.firstOrNull { it.id == totalDialogSeriesId }?.let { series ->
        InstallmentTotalDialog(
            series = series,
            payments = installmentPayments.filter { it.id in series.transactionIds }.sortedBy { it.transactionAt },
            destinations = installments.filter { it.id != series.id },
            legacyTotals = legacyInstallmentTotals,
            onLegacySave = { old, total, done -> onAssignLegacyInstallmentTotal(series.id, old, total, series.title, done) },
            onMove = { ids, destination, total, done -> onMoveInstallmentPayments(series.id, ids, destination, total, done) },
            onDismiss = { totalDialogSeriesId = null },
            onSave = { total, done ->
                onSetInstallmentTotal(series.id, total, done)
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("wealth-list"),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            item {
                FinanceHeader(
                    title = "دارایی و هدف‌ها",
                    subtitle = "ارزش خالص، بدهی‌ها و برنامه‌های مالی در یک نگاه",
                    actionIcon = if (amountsVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    actionContentDescription = if (amountsVisible) "مخفی کردن مبلغ‌ها" else "نمایش مبلغ‌ها",
                    onAction = { onAmountsVisibilityChange(!amountsVisible) }
                )
            }
            item {
                WealthSectionSelector(
                    selected = section,
                    wealthItems = wealthItems,
                    goalPortfolio = goalPortfolio,
                    activeInstallments = installments.count { !it.finished },
                    onSelected = { section = it }
                )
                Spacer(Modifier.height(FinanceSpacing.sm))
            }

            when (section) {
                WealthScreenSection.OVERVIEW -> {
                    item {
                        NetWorthHero(snapshot.wealth, amountsVisible)
                        Spacer(Modifier.height(FinanceSpacing.sm))
                    }
                    item {
                        WealthHealthCard(snapshot.wealth, amountsVisible)
                        Spacer(Modifier.height(FinanceSpacing.sm))
                    }
                    item {
                        WealthMetrics(snapshot.wealth, amountsVisible)
                        Spacer(Modifier.height(FinanceSpacing.lg))
                    }

                    goalPortfolio.nextGoal?.let { goal ->
                        item {
                            FinanceSection("هدف بعدی", "نزدیک‌ترین برنامه فعال برای ادامه")
                            FinanceGoalMiniCard(
                                goal = goal,
                                amountsVisible = amountsVisible,
                                onOpen = {
                                    section = WealthScreenSection.GOALS
                                    selectedGoalId = goal.goal.id
                                }
                            )
                            Spacer(Modifier.height(FinanceSpacing.lg))
                        }
                    }

                    if (snapshot.accounts.isNotEmpty()) {
                        item {
                            FinanceSection(
                                "حساب‌های بانکی",
                                "موجودی استخراج‌شده از آخرین پیامک دارای مانده"
                            )
                        }
                        items(snapshot.accounts, key = { it.key }) { account ->
                            WealthAccountCard(account, amountsVisible)
                        }
                        item { Spacer(Modifier.height(FinanceSpacing.lg)) }
                    }

                    if (snapshot.wealth.breakdown.isNotEmpty()) {
                        item {
                            FinanceSection("ترکیب ارزش خالص", "سهم دارایی، طلب و بدهی")
                            FinanceCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = FinanceSpacing.pageHorizontal)
                            ) {
                                WealthBreakdownChart(snapshot.wealth, amountsVisible)
                            }
                            Spacer(Modifier.height(FinanceSpacing.lg))
                        }
                    }

                    if (snapshot.internalTransfers.isNotEmpty()) {
                        item {
                            FinanceSection(
                                "انتقال‌های داخلی اخیر",
                                "برای جلوگیری از دوباره‌شماری از درآمد و هزینه حذف شده‌اند"
                            )
                        }
                        items(snapshot.internalTransfers.take(5), key = { it.id }) { transfer ->
                            WealthTransferCard(transfer, amountsVisible)
                        }
                    }

                    if (
                        snapshot.accounts.isEmpty() &&
                        wealthItems.isEmpty() &&
                        goalPortfolio.goals.isEmpty()
                    ) {
                        item {
                            WealthOverviewEmptyState(
                                onAddItem = { openNewItem("ASSET") },
                                onAddGoal = { openGoalEditor() }
                            )
                        }
                    }
                }

                WealthScreenSection.ITEMS -> {
                    item {
                        WealthItemSummary(
                            items = wealthItems,
                            amountsVisible = amountsVisible
                        )
                        Spacer(Modifier.height(FinanceSpacing.sm))
                    }
                    item {
                        WealthAddActions(
                            onAddAsset = { openNewItem("ASSET") },
                            onAddReceivable = { openNewItem("RECEIVABLE") },
                            onAddLiability = { openNewItem("LIABILITY") }
                        )
                        Spacer(Modifier.height(FinanceSpacing.sm))
                    }
                    item {
                        WealthItemFilterRow(
                            selected = itemFilter,
                            items = wealthItems,
                            onSelected = { itemFilter = it }
                        )
                        Spacer(Modifier.height(FinanceSpacing.xs))
                    }

                    val filteredItems = filterWealthItems(wealthItems, itemFilter)
                    if (filteredItems.isEmpty()) {
                        item {
                            WealthItemsEmptyState(
                                filter = itemFilter,
                                onAdd = {
                                    openNewItem(
                                        when (itemFilter) {
                                            WealthItemFilter.LIABILITY -> "LIABILITY"
                                            WealthItemFilter.RECEIVABLE -> "RECEIVABLE"
                                            else -> "ASSET"
                                        }
                                    )
                                }
                            )
                        }
                    } else {
                        item {
                            FilteredItemsTotal(
                                filter = itemFilter,
                                items = filteredItems,
                                amountsVisible = amountsVisible
                            )
                        }
                        items(filteredItems, key = { it.id }) { item ->
                            WealthItemCard(
                                item = item,
                                amountsVisible = amountsVisible,
                                onEdit = {
                                    itemSaveError = null
                                    editingItem = item
                                    itemEditorKind = item.kind
                                    itemEditorOpen = true
                                },
                                onDelete = { pendingDeleteItem = item }
                            )
                        }
                    }
                }

                WealthScreenSection.INSTALLMENTS -> {
                    val now = System.currentTimeMillis()
                    if (installments.isEmpty()) {
                        item {
                            FinanceEmptyState(
                                title = "هنوز قسطی شناسایی نشده",
                                description = "پرداخت‌هایی که دسته «اقساط و بدهی» بگیرند، مثل اسنپ‌پی یا قسط وام بانکی، اینجا به‌صورت برنامه قسطی جمع می‌شوند.",
                                icon = Icons.Rounded.Payments
                            )
                        }
                    } else {
                        item {
                            InstallmentSummaryCard(
                                series = installments,
                                amountsVisible = amountsVisible,
                                remindersEnabled = installmentRemindersEnabled,
                                onRemindersChange = onInstallmentRemindersChange
                            )
                            Spacer(Modifier.height(FinanceSpacing.lg))
                            if (legacyInstallmentTotals.isNotEmpty()) {
                                Text("تعداد اقساط برخی برنامه‌های قبلی نیازمند بررسی است؛ روی برنامه مربوط بزنید و تعداد قبلی را انتخاب کنید.",
                                    modifier = Modifier.padding(horizontal = FinanceSpacing.pageHorizontal),
                                    color = MaterialTheme.colorScheme.error)
                            }
                            FinanceSection("برنامه‌های قسطی", "روی هر مورد بزنید تا تعداد کل اقساط را وارد کنید")
                        }
                        items(installments, key = { it.id }) { series ->
                            InstallmentCard(
                                series = series,
                                amountsVisible = amountsVisible,
                                nowMillis = now,
                                onSetTotal = { totalDialogSeriesId = series.id }
                            )
                            Spacer(Modifier.height(FinanceSpacing.sm))
                        }
                    }
                }

                WealthScreenSection.GOALS -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = FinanceSpacing.pageHorizontal),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "هدف‌های مالی",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    "هر هدف را با گردش، موعد و سرعت پیشرفت مدیریت کن",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(onClick = { openGoalEditor() }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" هدف جدید")
                            }
                        }
                        Spacer(Modifier.height(FinanceSpacing.sm))
                    }

                    if (goalPortfolio.goals.isNotEmpty()) {
                        item {
                            GoalPortfolioSummary(goalPortfolio, amountsVisible)
                            Spacer(Modifier.height(FinanceSpacing.sm))
                            GoalFilterRow(
                                selected = goalFilter,
                                portfolio = goalPortfolio,
                                onSelected = { goalFilter = it }
                            )
                            Spacer(Modifier.height(FinanceSpacing.xs))
                        }
                    }

                    val filteredGoals = filterGoals(goalPortfolio.goals, goalFilter)
                    if (filteredGoals.isEmpty()) {
                        item {
                            GoalEmptyState(
                                filter = goalFilter,
                                onAddGoal = { openGoalEditor() }
                            )
                        }
                    } else {
                        items(filteredGoals, key = { it.goal.id }) { progress ->
                            GoalCard(
                                progress = progress,
                                amountsVisible = amountsVisible,
                                onOpen = { selectedGoalId = progress.goal.id },
                                onAddMoney = { openMovement(progress.goal.id, false) }
                            )
                        }
                    }

                    if (goalPortfolio.insights.isNotEmpty() && amountsVisible) {
                        item {
                            Spacer(Modifier.height(FinanceSpacing.sm))
                            FinanceInsights(goalPortfolio.insights)
                        }
                    }
                }
            }
        }

        if (selectedGoal == null) {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(FinanceSpacing.sm)
            )
        }
    }

    if (itemEditorOpen) {
        WealthEditorSheet(
            initialKind = itemEditorKind,
            existing = editingItem,
            errorMessage = itemSaveError,
            onDismiss = {
                itemEditorOpen = false
                editingItem = null
            },
            onSave = { _, kind, title, category, amount, note, include ->
                val previous = editingItem
                itemSaveError = null
                onSaveItem(previous, kind, title, category, amount, note, include) { receipt ->
                    if (receipt != null) {
                        itemEditorOpen = false
                        editingItem = null
                        showUndo(if (receipt.before == null) "مورد مالی ثبت شد" else "تغییرات ذخیره شد") {
                            restoreItem(receipt)
                        }
                    } else {
                        itemSaveError = "ذخیره انجام نشد؛ اطلاعات یا آخرین تغییر این مورد را بررسی کن."
                    }
                }
            }
        )
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("حذف «${item.title}»؟") },
            text = {
                Text("این مورد از ارزش خالص حذف می‌شود و تا پایان فرصت بازگردانی قابل بازیابی است.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteItem = null
                        onDeleteItem(item) { receipt ->
                            if (receipt != null) {
                                showUndo("مورد مالی حذف شد") { restoreItem(receipt) }
                            } else scope.launch {
                                snackbarHostState.showSnackbar("مورد مالی تغییر کرده؛ حذف انجام نشد.")
                            }
                        }
                    }
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) { Text("انصراف") }
            }
        )
    }

    if (goalEditorOpen) {
        val existingProgress = editingGoal?.id?.let { id -> goalPortfolio.goals.firstOrNull { it.goal.id == id } }
        GoalEditorSheet(
            existing = editingGoal,
            savedToman = existingProgress?.savedToman ?: 0L,
            errorMessage = goalSaveError,
            onDismiss = { goalEditorOpen = false; editingGoal = null },
            onSave = { _, title, category, target, targetDate, priority ->
                goalSaveError = null
                onSaveGoal(editingGoal, title, category, target, targetDate, priority) { receipt ->
                    if (receipt != null) {
                        goalEditorOpen = false
                        editingGoal = null
                        showUndo(if (receipt.before == null) "هدف ساخته شد" else "هدف به‌روزرسانی شد") { restoreGoal(receipt) }
                    } else goalSaveError = "ذخیره انجام نشد؛ اطلاعات یا آخرین تغییر هدف را بررسی کن."
                }
            }
        )
    }

    movementGoalId?.let { goalId ->
        goalPortfolio.goals.firstOrNull { it.goal.id == goalId }?.let { progress ->
            GoalMovementSheet(
                goal = progress, withdrawing = withdrawing, errorMessage = movementSaveError,
                onDismiss = { movementGoalId = null },
                onSave = { amount, note ->
                    movementSaveError = null
                    onGoalMovement(progress.goal, amount, note) { receipt ->
                        if (receipt != null) {
                            movementGoalId = null
                            showUndo(if (amount > 0L) "واریز ثبت شد" else "برداشت ثبت شد") { restoreGoal(receipt) }
                        } else movementSaveError = "ثبت انجام نشد؛ مانده یا آخرین تغییر هدف را بررسی کن."
                    }
                }
            )
        }
    }

    selectedGoal?.let { progress ->
        val movements = goalMovements.filter { it.goalId == progress.goal.id && it.deletedAt == null }
        GoalDetailsSheet(
            progress = progress, movements = movements, amountsVisible = amountsVisible,
            snackbarHostState = snackbarHostState, onDismiss = { selectedGoalId = null },
            onAddMoney = { openMovement(progress.goal.id, false) },
            onWithdrawMoney = { openMovement(progress.goal.id, true) },
            onEdit = { openGoalEditor(progress.goal) },
            onTogglePause = {
                val nextStatus = if (progress.goal.status == "PAUSED") "ACTIVE" else "PAUSED"
                onSetGoalStatus(progress.goal, nextStatus) { receipt ->
                    if (receipt != null) showUndo(
                        when (receipt.after.status) {
                            "PAUSED" -> "هدف متوقف شد"
                            "COMPLETED" -> "هدف تکمیل شده است"
                            else -> "هدف دوباره فعال شد"
                        }
                    ) { restoreGoal(receipt) }
                    else scope.launch { snackbarHostState.showSnackbar("هدف تغییر کرده؛ تغییر وضعیت انجام نشد.") }
                }
            },
            onDeleteGoal = {
                onDeleteGoal(progress.goal) { receipt ->
                    if (receipt != null) {
                        selectedGoalId = null
                        showUndo("هدف و گردش‌های آن حذف شد") { restoreGoal(receipt) }
                    } else scope.launch { snackbarHostState.showSnackbar("هدف تغییر کرده؛ حذف انجام نشد.") }
                }
            },
            onDeleteMovement = { movement ->
                onDeleteGoalMovement(movement) { receipt ->
                    if (receipt != null) showUndo("گردش هدف حذف شد") { restoreGoal(receipt) }
                    else scope.launch { snackbarHostState.showSnackbar("حذف گردش انجام نشد؛ مانده یا آخرین تغییر را بررسی کن.") }
                }
            }
        )
    }
}

@Composable
internal fun WealthSectionSelector(
    selected: WealthScreenSection,
    wealthItems: List<WealthItemEntity>,
    goalPortfolio: GoalPortfolio,
    activeInstallments: Int,
    onSelected: (WealthScreenSection) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        items(WealthScreenSection.entries) { section ->
            val count = when (section) {
                WealthScreenSection.OVERVIEW -> null
                WealthScreenSection.ITEMS -> wealthItems.count { it.deletedAt == null }
                WealthScreenSection.INSTALLMENTS -> activeInstallments
                WealthScreenSection.GOALS -> goalPortfolio.goals.size
            }
            FilterChip(
                selected = selected == section,
                onClick = { onSelected(section) },
                label = {
                    Text(
                        if (count == null) section.label
                        else "${section.label} ${MoneyFormatter.toPersianDigits(count.toString())}"
                    )
                }
            )
        }
    }
}
