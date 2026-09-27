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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

private val assetCategories = listOf(
    "پول نقد",
    "سرمایه‌گذاری",
    "طلا و ارز",
    "کریپتو",
    "خودرو",
    "ملک",
    "سایر"
)
private val liabilityCategories = listOf("قرض", "وام", "قسط", "بدهی کارت", "سایر")
private val receivableCategories = listOf("طلب شخصی", "طلب کاری", "قرض داده‌شده", "سایر")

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
        String?, String, String, String, Long, String?, Boolean,
        (WealthItemEntity?) -> Unit
    ) -> Unit,
    onDeleteItem: (WealthItemEntity, () -> Unit) -> Unit,
    onRestoreItem: (WealthItemEntity) -> Unit,
    onSaveGoal: (
        String?, String, String, Long, Long?, String,
        (FinancialGoalEntity?) -> Unit
    ) -> Unit,
    onDeleteGoal: (FinancialGoalEntity, () -> Unit) -> Unit,
    onRestoreDeletedGoal: (FinancialGoalEntity, List<GoalMovementEntity>) -> Unit,
    onRestoreGoalSnapshot: (FinancialGoalEntity) -> Unit,
    onSetGoalStatus: (
        FinancialGoalEntity, String,
        (FinancialGoalEntity?) -> Unit
    ) -> Unit,
    onGoalMovement: (
        String, Long, String?,
        (GoalMovementEntity?) -> Unit
    ) -> Unit,
    onDeleteGoalMovement: (GoalMovementEntity, () -> Unit) -> Unit,
    onRestoreGoalMovement: (GoalMovementEntity) -> Unit,
    installments: List<InstallmentSeries> = emptyList(),
    onSetInstallmentTotal: (String, Int?) -> Unit = { _, _ -> },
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
    var pendingDeleteItem by remember { mutableStateOf<WealthItemEntity?>(null) }

    var goalEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<FinancialGoalEntity?>(null) }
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

    fun openNewItem(kind: String) {
        itemEditorKind = kind
        editingItem = null
        itemEditorOpen = true
    }

    fun openGoalEditor(goal: FinancialGoalEntity? = null) {
        selectedGoalId = null
        editingGoal = goal
        goalEditorOpen = true
    }

    fun openMovement(goalId: String, isWithdrawal: Boolean) {
        selectedGoalId = null
        movementGoalId = goalId
        withdrawing = isWithdrawal
    }

    installments.firstOrNull { it.id == totalDialogSeriesId }?.let { series ->
        InstallmentTotalDialog(
            series = series,
            onDismiss = { totalDialogSeriesId = null },
            onSave = { total ->
                onSetInstallmentTotal(series.id, total)
                totalDialogSeriesId = null
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
            onDismiss = {
                itemEditorOpen = false
                editingItem = null
            },
            onSave = { id, kind, title, category, amount, note, include ->
                val previous = editingItem
                onSaveItem(id, kind, title, category, amount, note, include) { saved ->
                    if (saved != null) {
                        itemEditorOpen = false
                        editingItem = null
                        showUndo(
                            message = if (previous == null) "مورد مالی ثبت شد" else "تغییرات ذخیره شد"
                        ) {
                            if (previous != null) {
                                onRestoreItem(previous)
                            } else {
                                onDeleteItem(saved) {}
                            }
                        }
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
                        onDeleteItem(item) {
                            showUndo("مورد مالی حذف شد") { onRestoreItem(item) }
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
        val existingProgress = editingGoal?.id?.let { id ->
            goalPortfolio.goals.firstOrNull { it.goal.id == id }
        }
        GoalEditorSheet(
            existing = editingGoal,
            savedToman = existingProgress?.savedToman ?: 0L,
            onDismiss = {
                goalEditorOpen = false
                editingGoal = null
            },
            onSave = { id, title, category, target, targetDate, priority ->
                val previous = editingGoal
                onSaveGoal(id, title, category, target, targetDate, priority) { saved ->
                    if (saved != null) {
                        goalEditorOpen = false
                        editingGoal = null
                        showUndo(
                            message = if (previous == null) "هدف ساخته شد" else "هدف به‌روزرسانی شد"
                        ) {
                            if (previous != null) {
                                onRestoreGoalSnapshot(previous)
                            } else {
                                onDeleteGoal(saved) {}
                            }
                        }
                    }
                }
            }
        )
    }

    movementGoalId?.let { goalId ->
        goalPortfolio.goals.firstOrNull { it.goal.id == goalId }?.let { progress ->
            GoalMovementSheet(
                goal = progress,
                withdrawing = withdrawing,
                onDismiss = { movementGoalId = null },
                onSave = { amount, note ->
                    onGoalMovement(goalId, amount, note) { movement ->
                        if (movement != null) {
                            movementGoalId = null
                            showUndo(
                                if (movement.amountToman > 0L) "واریز ثبت شد" else "برداشت ثبت شد"
                            ) {
                                onDeleteGoalMovement(movement) {}
                            }
                        }
                    }
                }
            )
        }
    }

    selectedGoal?.let { progress ->
        val movements = goalMovements.filter { it.goalId == progress.goal.id && it.deletedAt == null }
        GoalDetailsSheet(
            progress = progress,
            movements = movements,
            amountsVisible = amountsVisible,
            snackbarHostState = snackbarHostState,
            onDismiss = { selectedGoalId = null },
            onAddMoney = { openMovement(progress.goal.id, false) },
            onWithdrawMoney = { openMovement(progress.goal.id, true) },
            onEdit = { openGoalEditor(progress.goal) },
            onTogglePause = {
                val previous = progress.goal
                val nextStatus = if (previous.status == "PAUSED") "ACTIVE" else "PAUSED"
                onSetGoalStatus(previous, nextStatus) { updated ->
                    if (updated != null) {
                        showUndo(
                            if (nextStatus == "PAUSED") "هدف متوقف شد" else "هدف دوباره فعال شد"
                        ) {
                            onRestoreGoalSnapshot(previous)
                        }
                    }
                }
            },
            onDeleteGoal = {
                val goalSnapshot = progress.goal
                val movementSnapshots = movements
                selectedGoalId = null
                onDeleteGoal(goalSnapshot) {
                    showUndo("هدف و گردش‌های آن حذف شد") {
                        onRestoreDeletedGoal(goalSnapshot, movementSnapshots)
                    }
                }
            },
            onDeleteMovement = { movement ->
                onDeleteGoalMovement(movement) {
                    showUndo("گردش هدف حذف شد") {
                        onRestoreGoalMovement(movement)
                    }
                }
            }
        )
    }
}

@Composable
private fun WealthSectionSelector(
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

@Composable
private fun NetWorthHero(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    val semantic = FinanceThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        shape = RoundedCornerShape(28.dp),
        color = semantic.hero
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(0.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = androidx.compose.ui.graphics.Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinanceSpacing.xl)
                ) {
                    Text(
                        "ارزش خالص فعلی",
                        color = semantic.onHeroMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        privateSignedToman(wealth.netWorthToman, amountsVisible),
                        color = semantic.onHero,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    Text(
                        "دارایی و طلب ${privateCompactToman(wealth.grossAssetsToman, amountsVisible)} · بدهی ${privateCompactToman(wealth.liabilitiesToman, amountsVisible)}",
                        color = semantic.onHeroMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    val health = WealthAnalytics.healthLevel(wealth)
                    FinanceStatusPill(
                        text = when (health) {
                            WealthHealthLevel.HEALTHY -> "ساختار مالی متعادل"
                            WealthHealthLevel.WATCH -> "بدهی نیازمند توجه"
                            WealthHealthLevel.HIGH_RISK -> "ریسک بدهی بالا"
                        },
                        icon = when (health) {
                            WealthHealthLevel.HEALTHY -> Icons.Rounded.CheckCircle
                            WealthHealthLevel.WATCH -> Icons.Rounded.Info
                            WealthHealthLevel.HIGH_RISK -> Icons.Rounded.WarningAmber
                        },
                        tone = when (health) {
                            WealthHealthLevel.HEALTHY -> FinanceTone.SUCCESS
                            WealthHealthLevel.WATCH -> FinanceTone.WARNING
                            WealthHealthLevel.HIGH_RISK -> FinanceTone.ERROR
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WealthHealthCard(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    val level = WealthAnalytics.healthLevel(wealth)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = when (level) {
                    WealthHealthLevel.HEALTHY -> Icons.Rounded.TrendingUp
                    WealthHealthLevel.WATCH -> Icons.Rounded.Info
                    WealthHealthLevel.HIGH_RISK -> Icons.Rounded.WarningAmber
                },
                contentDescription = null,
                tone = when (level) {
                    WealthHealthLevel.HEALTHY -> FinanceTone.SUCCESS
                    WealthHealthLevel.WATCH -> FinanceTone.WARNING
                    WealthHealthLevel.HIGH_RISK -> FinanceTone.ERROR
                }
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("سلامت ارزش خالص", fontWeight = FontWeight.Black)
                Text(
                    text = when (level) {
                        WealthHealthLevel.HEALTHY -> "بدهی ثبت‌شده نسبت به دارایی‌ها در محدوده کم‌ریسک است."
                        WealthHealthLevel.WATCH -> "حدود یک‌چهارم یا بیشتر از دارایی‌ها معادل بدهی است؛ روند را ماهانه بررسی کن."
                        WealthHealthLevel.HIGH_RISK -> "بدهی نسبت به دارایی بالاست یا ارزش خالص منفی شده؛ کاهش تعهدات را در اولویت قرار بده."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        HorizontalDivider()
        Spacer(Modifier.height(FinanceSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
            HealthMetric(
                label = "نسبت بدهی به دارایی",
                value = MoneyFormatter.percent(wealth.debtToAssetsRatio * 100),
                modifier = Modifier.weight(1f)
            )
            HealthMetric(
                label = "پوشش بدهی با بانک",
                value = wealth.bankDebtCoverageRatio?.let { ratio ->
                    MoneyFormatter.percent(ratio * 100)
                } ?: "بدون بدهی",
                modifier = Modifier.weight(1f)
            )
        }
        if (wealth.excludedItemCount > 0) {
            Spacer(Modifier.height(FinanceSpacing.sm))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = FinanceThemeTokens.colors.softCard
            ) {
                Text(
                    text = "${MoneyFormatter.toPersianDigits(wealth.excludedItemCount.toString())} مورد به ارزش ${privateFullToman(wealth.excludedAmountToman, amountsVisible)} خارج از محاسبه است.",
                    modifier = Modifier.padding(FinanceSpacing.sm),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HealthMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WealthMetrics(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        val narrow = maxWidth < 340.dp
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                WealthMetric("موجودی بانک‌ها", wealth.bankLiquidityToman, amountsVisible)
                WealthMetric("دارایی دستی", wealth.manualAssetsToman, amountsVisible)
                WealthMetric("طلب‌ها", wealth.receivablesToman, amountsVisible)
                WealthMetric(
                    "بدهی‌ها",
                    wealth.liabilitiesToman,
                    amountsVisible,
                    danger = wealth.liabilitiesToman > 0L
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    WealthMetric(
                        "موجودی بانک‌ها",
                        wealth.bankLiquidityToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                    WealthMetric(
                        "دارایی دستی",
                        wealth.manualAssetsToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    WealthMetric(
                        "طلب‌ها",
                        wealth.receivablesToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                    WealthMetric(
                        "بدهی‌ها",
                        wealth.liabilitiesToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f),
                        danger = wealth.liabilitiesToman > 0L
                    )
                }
            }
        }
    }
}

@Composable
private fun WealthMetric(
    label: String,
    amount: Long,
    amountsVisible: Boolean,
    modifier: Modifier = Modifier,
    danger: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = FinanceThemeTokens.colors.softCard
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.sm)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                privateCompactToman(amount, amountsVisible),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WealthAccountCard(
    account: AccountSummary,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.bankName, fontWeight = FontWeight.Black)
                Text(
                    "${account.maskedAccount} · به‌روزرسانی ${PersianDateFormatter.dayLabel(
                        Instant.ofEpochMilli(account.balanceUpdatedAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    )}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                privateSignedToman(account.balanceToman, amountsVisible),
                modifier = Modifier.widthIn(max = 150.dp),
                fontWeight = FontWeight.Black,
                color = if (account.balanceToman < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        Text(
            "این ماه ورودی ${privateCompactToman(account.monthIncomeToman, amountsVisible)} · خروجی ${privateCompactToman(account.monthExpenseToman, amountsVisible)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WealthBreakdownChart(
    wealth: WealthSummary,
    amountsVisible: Boolean = true
) {
    val maxValue = (wealth.breakdown.maxOfOrNull { it.amountToman } ?: 1L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
        wealth.breakdown.take(10).forEach { item ->
            val liability = item.kind == "LIABILITY"
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        privateFullToman(item.amountToman, amountsVisible),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(FinanceSpacing.xxs))
                LinearProgressIndicator(
                    progress = {
                        (item.amountToman.toDouble() / maxValue.toDouble())
                            .coerceIn(0.0, 1.0)
                            .toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinanceSizes.progressHeight),
                    color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WealthTransferCard(
    transfer: InternalTransferMatch,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tone = FinanceTone.INFO
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("${transfer.fromBank} ← ${transfer.toBank}", fontWeight = FontWeight.Black)
                Text(
                    "انتقال داخلی · اطمینان ${MoneyFormatter.percent(transfer.confidence * 100)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    privateFullToman(transfer.amountToman, amountsVisible),
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (transfer.feeToman > 0L) {
                    Text(
                        "کارمزد ${privateFullToman(transfer.feeToman, amountsVisible)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WealthOverviewEmptyState(
    onAddItem: () -> Unit,
    onAddGoal: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FinanceIconTile(
                icon = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text("تصویر مالی هنوز کامل نیست", fontWeight = FontWeight.Black)
            Text(
                "یک دارایی یا هدف اضافه کن؛ حساب‌های بانکی با پیامک دارای مانده به‌صورت خودکار ظاهر می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                Button(onClick = onAddItem, modifier = Modifier.weight(1f)) {
                    Text("ثبت دارایی")
                }
                OutlinedButton(onClick = onAddGoal, modifier = Modifier.weight(1f)) {
                    Text("ساخت هدف")
                }
            }
        }
    }
}

@Composable
private fun WealthItemSummary(
    items: List<WealthItemEntity>,
    amountsVisible: Boolean
) {
    val included = items.filter { it.deletedAt == null && it.includeInNetWorth }
    val net = wealthItemsNetTotal(included)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.ReceiptLong,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "خالص موارد دستی",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Text(
                    privateSignedToman(net, amountsVisible),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "${MoneyFormatter.toPersianDigits(included.size.toString())} مورد فعال",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun WealthAddActions(
    onAddAsset: () -> Unit,
    onAddReceivable: () -> Unit,
    onAddLiability: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        Button(onClick = onAddAsset, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" افزودن دارایی")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            FilledTonalButton(onClick = onAddReceivable, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AttachMoney, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" ثبت طلب")
            }
            FilledTonalButton(onClick = onAddLiability, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" ثبت بدهی")
            }
        }
    }
}

@Composable
private fun WealthItemFilterRow(
    selected: WealthItemFilter,
    items: List<WealthItemEntity>,
    onSelected: (WealthItemFilter) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        items(WealthItemFilter.entries) { filter ->
            val count = filterWealthItems(items, filter).size
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = { Text("${filter.label} ${MoneyFormatter.toPersianDigits(count.toString())}") }
            )
        }
    }
}

@Composable
private fun FilteredItemsTotal(
    filter: WealthItemFilter,
    items: List<WealthItemEntity>,
    amountsVisible: Boolean
) {
    val total = when (filter) {
        WealthItemFilter.ALL -> wealthItemsNetTotal(items)
        WealthItemFilter.EXCLUDED -> wealthItemsNetTotal(items, includeExcluded = true)
        else -> items.sumOf { it.amountToman }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${MoneyFormatter.toPersianDigits(items.size.toString())} مورد",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (filter == WealthItemFilter.ALL || filter == WealthItemFilter.EXCLUDED) {
                val prefix = if (filter == WealthItemFilter.EXCLUDED) "خالص خارج از محاسبه" else "خالص"
                "$prefix ${privateSignedToman(total, amountsVisible)}"
            } else {
                "جمع ${privateFullToman(total, amountsVisible)}"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WealthItemsEmptyState(
    filter: WealthItemFilter,
    onAdd: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FinanceIconTile(
                icon = when (filter) {
                    WealthItemFilter.LIABILITY -> Icons.Rounded.CreditCard
                    WealthItemFilter.RECEIVABLE -> Icons.Rounded.AttachMoney
                    WealthItemFilter.EXCLUDED -> Icons.Rounded.VisibilityOff
                    else -> Icons.Rounded.AccountBalanceWallet
                },
                contentDescription = null,
                tone = FinanceTone.NEUTRAL
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text(
                when (filter) {
                    WealthItemFilter.ASSET -> "دارایی دستی ثبت نشده"
                    WealthItemFilter.RECEIVABLE -> "طلبی ثبت نشده"
                    WealthItemFilter.LIABILITY -> "بدهی ثبت‌شده‌ای نداری"
                    WealthItemFilter.EXCLUDED -> "مورد خارج از محاسبه‌ای نیست"
                    WealthItemFilter.ALL -> "هنوز مورد مالی ثبت نشده"
                },
                fontWeight = FontWeight.Black
            )
            Text(
                if (filter == WealthItemFilter.EXCLUDED) {
                    "مواردی که در فرم از ارزش خالص خارج شوند اینجا دیده می‌شوند."
                } else {
                    "ارزش فعلی را ثبت کن تا تصویر ارزش خالص دقیق‌تر شود."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (filter != WealthItemFilter.EXCLUDED) {
                Spacer(Modifier.height(FinanceSpacing.sm))
                OutlinedButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" ثبت مورد")
                }
            }
        }
    }
}

@Composable
private fun WealthItemCard(
    item: WealthItemEntity,
    amountsVisible: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val presentation = wealthKindPresentation(item.kind)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs),
        onClick = onEdit
    ) {
        Row(verticalAlignment = Alignment.Top) {
            FinanceIconTile(
                icon = presentation.icon,
                contentDescription = null,
                tone = presentation.tone
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.title,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${presentation.label} · ${item.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.note?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(FinanceSpacing.xs))
                FinanceStatusPill(
                    text = if (item.includeInNetWorth) "داخل ارزش خالص" else "خارج از محاسبه",
                    icon = if (item.includeInNetWorth) Icons.Rounded.CheckCircle else Icons.Rounded.VisibilityOff,
                    tone = if (item.includeInNetWorth) FinanceTone.SUCCESS else FinanceTone.NEUTRAL
                )
            }
            Spacer(Modifier.width(FinanceSpacing.xs))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    privateFullToman(item.amountToman, amountsVisible),
                    modifier = Modifier.widthIn(max = 145.dp),
                    fontWeight = FontWeight.Black,
                    color = if (item.kind == "LIABILITY") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(FinanceSizes.minTouchTarget)
                            .semantics { contentDescription = "ویرایش ${item.title}" }
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(FinanceSizes.minTouchTarget)
                            .semantics { contentDescription = "حذف ${item.title}" }
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WealthEditorSheet(
    initialKind: String,
    existing: WealthItemEntity?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, Long, String?, Boolean) -> Unit
) {
    var kind by rememberSaveable(existing?.id) { mutableStateOf(existing?.kind ?: initialKind) }
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var category by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.category ?: categoriesForKind(kind).first())
    }
    var amount by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.amountToman?.toString().orEmpty())
    }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var include by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.includeInNetWorth ?: true)
    }
    val categories = categoriesForKind(kind)
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val presentation = wealthKindPresentation(kind)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = FinanceSpacing.sectionHorizontal),
            verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
        ) {
            Text(
                if (existing == null) "ثبت مورد مالی" else "ویرایش مورد مالی",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                "ارزش فعلی یا مانده واقعی را وارد کن؛ حساب بانکی را دوباره به‌عنوان دارایی ثبت نکن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("نوع مورد", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                listOf(
                    "ASSET" to "دارایی",
                    "RECEIVABLE" to "طلب",
                    "LIABILITY" to "بدهی"
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = kind == value,
                        onClick = {
                            if (kind != value) {
                                kind = value
                                category = categoriesForKind(value).first()
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(
                        when (kind) {
                            "LIABILITY" -> "عنوان بدهی"
                            "RECEIVABLE" -> "عنوان طلب"
                            else -> "عنوان دارایی"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("دسته‌بندی", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                items(categories) { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    )
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = {
                    Text(
                        when (kind) {
                            "LIABILITY" -> "مانده بدهی (تومان)"
                            "RECEIVABLE" -> "مبلغ قابل وصول (تومان)"
                            else -> "ارزش فعلی (تومان)"
                        }
                    )
                },
                supportingText = {
                    parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("یادداشت (اختیاری)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = FinanceThemeTokens.colors.softCard
            ) {
                Row(
                    modifier = Modifier.padding(FinanceSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FinanceIconTile(
                        icon = presentation.icon,
                        contentDescription = null,
                        tone = presentation.tone
                    )
                    Spacer(Modifier.width(FinanceSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("محاسبه ارزش خالص", fontWeight = FontWeight.Black)
                        Text(
                            if (include) {
                                "این مبلغ در دارایی یا بدهی کل محاسبه می‌شود."
                            } else {
                                "مورد نگهداری می‌شود اما روی ارزش خالص اثر ندارد."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = include, onCheckedChange = { include = it })
                }
            }

            Button(
                enabled = title.isNotBlank() && parsedAmount != null,
                onClick = {
                    parsedAmount?.let { value ->
                        onSave(
                            existing?.id,
                            kind,
                            title,
                            category,
                            value,
                            note.trim().takeIf { it.isNotEmpty() },
                            include
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (existing == null) "ثبت مورد" else "ذخیره تغییرات")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("انصراف")
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
    }
}

@Composable
internal fun FinanceNetWorthMiniCard(
    wealth: WealthSummary,
    onOpen: () -> Unit,
    amountsVisible: Boolean = true
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = onOpen
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.Savings,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "ارزش خالص",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    privateSignedToman(wealth.netWorthToman, amountsVisible),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "دارایی ${privateCompactToman(wealth.grossAssetsToman, amountsVisible)}",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "بدهی ${privateCompactToman(wealth.liabilitiesToman, amountsVisible)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (wealth.liabilitiesToman > 0L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

private data class WealthKindPresentation(
    val label: String,
    val icon: ImageVector,
    val tone: FinanceTone
)

private fun wealthKindPresentation(kind: String): WealthKindPresentation = when (kind) {
    "LIABILITY" -> WealthKindPresentation("بدهی", Icons.Rounded.CreditCard, FinanceTone.ERROR)
    "RECEIVABLE" -> WealthKindPresentation("طلب", Icons.Rounded.AttachMoney, FinanceTone.INFO)
    else -> WealthKindPresentation("دارایی", Icons.Rounded.AccountBalanceWallet, FinanceTone.SUCCESS)
}

private fun categoriesForKind(kind: String): List<String> = when (kind) {
    "LIABILITY" -> liabilityCategories
    "RECEIVABLE" -> receivableCategories
    else -> assetCategories
}
