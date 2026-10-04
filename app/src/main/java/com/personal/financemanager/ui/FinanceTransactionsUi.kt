package com.personal.financemanager.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceTransactionListScreen(
    rows: List<TransactionEntity>,
    reviewOnly: Boolean,
    onReviewModeChange: (Boolean) -> Unit,
    amountsVisible: Boolean,
    onAmountsVisibilityChange: (Boolean) -> Unit,
    onClick: (TransactionEntity) -> Unit,
    onQuickConfirm: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    requestedQuery: String? = null,
    onQueryRequestHandled: () -> Unit = {},
    duplicateNotice: com.personal.financemanager.sms.DuplicateMergeNotice? = null,
    onDismissDuplicateNotice: () -> Unit = {},
    duplicateCandidateCount: Int = 0,
    onOpenDuplicateReview: (() -> Unit)? = null,
    compact: Boolean = false,
    onCompactChange: (Boolean) -> Unit = {},
    deletionUndoAvailable: Boolean = false,
    deletionBusy: Boolean = false,
    onUndoDeletion: () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(requestedQuery) {
        requestedQuery?.let {
            query = it
            onQueryRequestHandled()
        }
    }
    var typeName by rememberSaveable { mutableStateOf(TransactionTypeFilter.ALL.name) }
    var statusName by rememberSaveable { mutableStateOf(TransactionStatusFilter.ALL.name) }
    var dateName by rememberSaveable { mutableStateOf(TransactionDateFilter.ALL.name) }
    var sortName by rememberSaveable { mutableStateOf(TransactionSort.NEWEST.name) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var bank by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    // A deletion request belongs to this screen session; never restore a destructive prompt.
    var pendingDelete by remember { mutableStateOf<TransactionEntity?>(null) }
    val currentDelete = pendingDelete?.let { requested ->
        rows.firstOrNull { it.id == requested.id && it.deletedAt == null }
    }
    LaunchedEffect(pendingDelete?.id, currentDelete) {
        if (pendingDelete != null && currentDelete == null) pendingDelete = null
    }

    val pendingCount = remember(rows) { rows.count { it.deletedAt == null && it.status == "PENDING" } }
    val categories = remember(rows) { transactionCategories(rows) }
    val banks = remember(rows) { transactionBanks(rows) }

    LaunchedEffect(reviewOnly) {
        if (reviewOnly) {
            statusName = TransactionStatusFilter.PENDING.name
        } else if (statusName == TransactionStatusFilter.PENDING.name) {
            statusName = TransactionStatusFilter.ALL.name
        }
    }

    val filterState = remember(query, typeName, statusName, dateName, sortName, category, bank) {
        TransactionFilterState(
            query = query,
            type = enumValueOrDefault(typeName, TransactionTypeFilter.ALL),
            status = enumValueOrDefault(statusName, TransactionStatusFilter.ALL),
            date = enumValueOrDefault(dateName, TransactionDateFilter.ALL),
            category = category,
            bank = bank,
            sort = enumValueOrDefault(sortName, TransactionSort.NEWEST)
        )
    }
    val result = remember(rows, filterState) { filterTransactions(rows, filterState) }
    val groupedRows = remember(result.rows, filterState.sort) {
        if (filterState.sort == TransactionSort.NEWEST || filterState.sort == TransactionSort.OLDEST) {
            result.rows.groupBy { transactionLocalDate(it.transactionAt) }
        } else {
            emptyMap()
        }
    }

    fun applyFilterState(next: TransactionFilterState) {
        typeName = next.type.name
        statusName = next.status.name
        dateName = next.date.name
        sortName = next.sort.name
        category = next.category
        bank = next.bank
        onReviewModeChange(next.status == TransactionStatusFilter.PENDING)
    }

    fun clearFilters(keepQuery: Boolean = true) {
        if (!keepQuery) query = ""
        applyFilterState(TransactionFilterState(query = if (keepQuery) query else ""))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("transaction-list"),
        contentPadding = PaddingValues(bottom = FinanceSpacing.xl)
    ) {
        // Header, search, filters and summary scroll with the list so the transactions
        // get the whole screen instead of a thin strip below a fixed header.
        item(key = "header") {
            Column {
                FinanceHeader(
                    title = if (filterState.status == TransactionStatusFilter.PENDING) "بررسی تراکنش‌ها" else "تراکنش‌ها",
                    subtitle = "",
                    actionIcon = if (amountsVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    actionContentDescription = if (amountsVisible) "مخفی‌کردن مبلغ‌ها" else "نمایش مبلغ‌ها",
                    onAction = { onAmountsVisibilityChange(!amountsVisible) }
                )

                if (deletionUndoAvailable) {
                    TransactionDeletionUndoBanner(deletionBusy, onUndoDeletion)
                }

                TransactionSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    activeFilterCount = filterState.activeFilterCount,
                    onOpenFilters = { showFilters = true }
                )

                if (pendingCount > 0 && filterState.status != TransactionStatusFilter.PENDING) {
                    TransactionReviewBanner(
                        pendingCount = pendingCount,
                        active = filterState.status == TransactionStatusFilter.PENDING,
                        onClick = {
                            query = ""
                            applyFilterState(
                                TransactionFilterState(status = TransactionStatusFilter.PENDING)
                            )
                        }
                    )
                }

                duplicateNotice?.let { notice ->
                    DuplicateMergeBanner(notice = notice, onDismiss = onDismissDuplicateNotice)
                }

                onOpenDuplicateReview?.let { open ->
                    TextButton(onClick = open, modifier = Modifier.fillMaxWidth()) {
                        Text(if (duplicateCandidateCount > 0)
                            "بررسی ${MoneyFormatter.toPersianDigits(duplicateCandidateCount.toString())} مورد احتمال تکرار"
                            else "بررسی تکراری‌های قدیمی")
                    }
                }

                TransactionDensityControl(compact, onCompactChange)
                TransactionQuickFilters(
                    state = filterState,
                    pendingCount = pendingCount,
                    onStateChange = ::applyFilterState,
                    onClear = { clearFilters(keepQuery = true) }
                )

                TransactionSummaryCard(
                    result = result,
                    amountsVisible = amountsVisible
                )

                TransactionListToolbar(
                    visibleCount = result.rows.size,
                    totalCount = rows.count { it.deletedAt == null },
                    sort = filterState.sort,
                    hasFilters = query.isNotBlank() || filterState.activeFilterCount > 0,
                    onOpenFilters = { showFilters = true },
                    onClear = { clearFilters(keepQuery = false) }
                )
            }
        }
        if (result.rows.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinanceSpacing.xl),
                    contentAlignment = Alignment.Center
                ) {
                    FinanceEmptyState(
                        title = when {
                            filterState.status == TransactionStatusFilter.PENDING && pendingCount == 0 -> "همه تراکنش‌ها بررسی شده‌اند"
                            query.isNotBlank() || filterState.activeFilterCount > 0 -> "تراکنشی با این فیلتر پیدا نشد"
                            deletionUndoAvailable -> "تراکنشی برای نمایش نیست"
                            else -> "هنوز تراکنشی ثبت نشده"
                        },
                        description = when {
                            filterState.status == TransactionStatusFilter.PENDING && pendingCount == 0 ->
                                "صف بررسی خالی است و همه موارد موجود تأیید شده‌اند."
                            query.isNotBlank() || filterState.activeFilterCount > 0 ->
                                "عبارت جست‌وجو یا یکی از فیلترها را تغییر بده."
                            deletionUndoAvailable -> "می‌توانی آخرین حذف را بازگردانی کنی یا تراکنش تازه‌ای ثبت کنی."
                            else -> "پس از ورود پیامک بانکی، تراکنش‌ها اینجا نمایش داده می‌شوند."
                        },
                        icon = if (filterState.status == TransactionStatusFilter.PENDING) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.ReceiptLong
                        },
                        actionLabel = if (query.isNotBlank() || filterState.activeFilterCount > 0) "پاک‌کردن فیلترها" else null,
                        onAction = if (query.isNotBlank() || filterState.activeFilterCount > 0) {
                            { clearFilters(keepQuery = false) }
                        } else {
                            null
                        }
                    )
                }
            }
        } else {
            if (groupedRows.isNotEmpty()) {
                groupedRows.forEach { (day, dayRows) ->
                    stickyHeader {
                        TransactionDayHeader(
                            summary = transactionDaySummary(day, dayRows),
                            amountsVisible = amountsVisible
                        )
                    }
                    items(dayRows, key = { it.id }) { transaction ->
                        SwipeableTransactionCard(
                            transaction = transaction,
                            amountsVisible = amountsVisible,
                            compact = compact,
                            onClick = { onClick(transaction) },
                            onQuickConfirm = { onQuickConfirm(transaction) },
                            onDelete = { pendingDelete = transaction }
                        )
                    }
                }
            } else {
                item(key = "amount-sort-info") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.xs),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(FinanceSpacing.xs))
                            Text(
                                "فهرست بر اساس ${filterState.sort.label} مرتب شده است",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(result.rows, key = { it.id }) { transaction ->
                    SwipeableTransactionCard(
                        transaction = transaction,
                        amountsVisible = amountsVisible,
                        compact = compact,
                        onClick = { onClick(transaction) },
                        onQuickConfirm = { onQuickConfirm(transaction) },
                        onDelete = { pendingDelete = transaction }
                    )
                }
            }
        }
    }

    if (currentDelete != null) {
        val changed = currentDelete != pendingDelete
        TransactionDeleteConfirmation(
            transaction = currentDelete,
            amountsVisible = amountsVisible,
            changed = changed,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                if (pendingDelete?.id == currentDelete.id) {
                    if (changed) pendingDelete = currentDelete
                    else {
                        pendingDelete = null
                        onDelete(currentDelete)
                    }
                }
            }
        )
    }

    if (showFilters) {
        TransactionFilterSheet(
            current = filterState,
            categories = categories,
            banks = banks,
            onDismiss = { showFilters = false },
            onApply = {
                applyFilterState(it.copy(query = query))
                showFilters = false
            },
            onReset = {
                clearFilters(keepQuery = true)
                showFilters = false
            }
        )
    }
}

@Composable
private fun TransactionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilterCount: Int,
    onOpenFilters: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (query.isNotBlank()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "پاک‌کردن جست‌وجو")
                    }
                }
            } else {
                null
            },
            placeholder = { Text("فروشگاه، دسته، بانک یا مبلغ") },
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedBorderColor = Color.Transparent
            )
        )
        FilledTonalIconButton(
            modifier = Modifier.size(52.dp),
            onClick = onOpenFilters
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.FilterAlt, contentDescription = "فیلترهای پیشرفته")
                if (activeFilterCount > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(18.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                MoneyFormatter.toPersianDigits(activeFilterCount.coerceAtMost(9).toString()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onError,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionReviewBanner(
    pendingCount: Int,
    active: Boolean,
    onClick: () -> Unit
) {
    val container = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        FinanceThemeTokens.colors.warningContainer
    }
    val content = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        FinanceThemeTokens.colors.onWarningContainer
    }
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.xs),
        containerColor = container,
        borderColor = content.copy(alpha = 0.12f),
        contentPadding = PaddingValues(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.xxs),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(FinanceSpacing.xs))
            Text(
                "${MoneyFormatter.toPersianDigits(pendingCount.toString())} تراکنش منتظر بررسی",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 2
            )
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text("بررسی", color = content) }
        }
    }
}

@Composable
private fun TransactionQuickFilters(
    state: TransactionFilterState,
    pendingCount: Int,
    onStateChange: (TransactionFilterState) -> Unit,
    onClear: () -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = FinanceSpacing.sectionHorizontal),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        item {
            FilterChip(
                selected = state.activeFilterCount == 0,
                onClick = onClear,
                label = { Text("همه") }
            )
        }
        item {
            FilterChip(
                selected = state.status == TransactionStatusFilter.PENDING,
                onClick = {
                    onStateChange(
                        state.copy(
                            status = if (state.status == TransactionStatusFilter.PENDING) {
                                TransactionStatusFilter.ALL
                            } else {
                                TransactionStatusFilter.PENDING
                            }
                        )
                    )
                },
                label = {
                    Text("بررسی · ${MoneyFormatter.toPersianDigits(pendingCount.toString())}")
                },
                leadingIcon = if (state.status == TransactionStatusFilter.PENDING) {
                    { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else {
                    null
                }
            )
        }
        item {
            TypeQuickChip(TransactionTypeFilter.EXPENSE, state, onStateChange)
        }
        item {
            TypeQuickChip(TransactionTypeFilter.INCOME, state, onStateChange)
        }
        item {
            TypeQuickChip(TransactionTypeFilter.TRANSFER, state, onStateChange)
        }
        item {
            FilterChip(
                selected = state.date == TransactionDateFilter.CURRENT_PERSIAN_MONTH,
                onClick = {
                    onStateChange(
                        state.copy(
                            date = if (state.date == TransactionDateFilter.CURRENT_PERSIAN_MONTH) {
                                TransactionDateFilter.ALL
                            } else {
                                TransactionDateFilter.CURRENT_PERSIAN_MONTH
                            }
                        )
                    )
                },
                label = { Text("ماه جاری") },
                leadingIcon = {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )
        }
    }
}

@Composable
private fun TypeQuickChip(
    type: TransactionTypeFilter,
    state: TransactionFilterState,
    onStateChange: (TransactionFilterState) -> Unit
) {
    FilterChip(
        selected = state.type == type,
        onClick = {
            onStateChange(
                state.copy(type = if (state.type == type) TransactionTypeFilter.ALL else type)
            )
        },
        label = { Text(type.label) }
    )
}

@Composable
private fun TransactionSummaryCard(
    result: TransactionFilterResult,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.xs),
        contentPadding = PaddingValues(FinanceSpacing.sm)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 280.dp || LocalDensity.current.fontScale > 1.2f) {
                Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    TransactionSummaryMetrics(result, amountsVisible, Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    TransactionSummaryMetrics(result, amountsVisible, Modifier.weight(1f))
                }
            }
        }
        if (result.transferToman > 0L || result.unknownUnitCount > 0) {
            Spacer(Modifier.height(FinanceSpacing.xs))
            HorizontalDivider()
            Spacer(Modifier.height(FinanceSpacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (result.transferToman > 0L) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = FinanceThemeTokens.colors.transfer
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "انتقال‌ها: ${if (amountsVisible) "${MoneyFormatter.compactToman(result.transferToman)} تومان" else MoneyFormatter.maskedToman()}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (result.unknownUnitCount > 0) {
                    Text(
                        "${MoneyFormatter.toPersianDigits(result.unknownUnitCount.toString())} مبلغ با واحد نامشخص",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionSummaryMetrics(result: TransactionFilterResult, amountsVisible: Boolean, modifier: Modifier) {
    TransactionSummaryMetric(
        label = "ورودی · تومان",
        valueToman = result.incomeToman,
        amountsVisible = amountsVisible,
        tone = FinanceTone.SUCCESS,
        modifier = modifier
    )
    TransactionSummaryMetric(
        label = "خروجی · تومان",
        valueToman = result.expenseToman,
        amountsVisible = amountsVisible,
        tone = FinanceTone.ERROR,
        modifier = modifier
    )
    TransactionSummaryMetric(
        label = "خالص · تومان",
        valueToman = result.netToman,
        amountsVisible = amountsVisible,
        tone = if (result.netToman >= 0) FinanceTone.PRIMARY else FinanceTone.WARNING,
        modifier = modifier
    )
}

@Composable
private fun TransactionSummaryMetric(
    label: String,
    valueToman: Long,
    amountsVisible: Boolean,
    tone: FinanceTone,
    modifier: Modifier = Modifier
) {
    val semantic = FinanceThemeTokens.colors
    val color = when (tone) {
        FinanceTone.SUCCESS -> semantic.income
        FinanceTone.ERROR -> semantic.expense
        FinanceTone.WARNING -> semantic.onWarningContainer
        FinanceTone.INFO -> semantic.onInfoContainer
        FinanceTone.PRIMARY -> MaterialTheme.colorScheme.primary
        FinanceTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier.heightIn(min = 60.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.xs),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                label,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (amountsVisible) MoneyFormatter.compactToman(valueToman) else "••••",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransactionListToolbar(
    visibleCount: Int,
    totalCount: Int,
    sort: TransactionSort,
    hasFilters: Boolean,
    onOpenFilters: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${MoneyFormatter.toPersianDigits(visibleCount.toString())} از ${MoneyFormatter.toPersianDigits(totalCount.toString())} مورد",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "مرتب‌سازی: ${sort.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasFilters) {
            TextButton(onClick = onClear) { Text("پاک‌کردن") }
        }
        IconButton(onClick = onOpenFilters) {
            Icon(Icons.Rounded.Sort, contentDescription = "مرتب‌سازی و فیلتر")
        }
    }
}

@Composable
private fun TransactionDayHeader(
    summary: TransactionDaySummary,
    amountsVisible: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = FinanceSpacing.sectionHorizontal,
                vertical = FinanceSpacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    PersianDateFormatter.dayLabel(summary.date),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "${MoneyFormatter.toPersianDigits(summary.count.toString())} تراکنش",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val compact = buildList {
                if (summary.incomeToman > 0L) {
                    add(MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, if (amountsVisible) MoneyFormatter.compactToman(summary.incomeToman) else "••••"))
                }
                if (summary.expenseToman > 0L) {
                    add(MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, if (amountsVisible) MoneyFormatter.compactToman(summary.expenseToman) else "••••"))
                }
                if (summary.transferToman > 0L) {
                    add("انتقال ${if (amountsVisible) MoneyFormatter.compactToman(summary.transferToman) else "••••"}")
                }
            }.joinToString(" · ")
            if (compact.isNotBlank()) {
                Text(
                    compact,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeableTransactionCard(
    transaction: TransactionEntity,
    amountsVisible: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onQuickConfirm: () -> Unit,
    onDelete: () -> Unit
) {
    val quickConfirm = canQuickConfirm(transaction)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (quickConfirm) onQuickConfirm() else onClick()
                    false
                }

                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    // The confirmation dialog owns deletion. Keep this row visible on cancellation.
                    false
                }

                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )
    val shape = MaterialTheme.shapes.large
    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = 4.dp)
            .clip(shape),
        backgroundContent = {
            val deleting = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val actionColor = if (deleting) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                FinanceThemeTokens.colors.successContainer
            }
            val actionContent = if (deleting) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                FinanceThemeTokens.colors.onSuccessContainer
            }
            val alignment = if (deleting) Alignment.CenterEnd else Alignment.CenterStart
            Row(
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .fillMaxSize()
                    .background(actionColor)
                    .wrapContentSize(alignment)
                    .padding(horizontal = FinanceSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
            ) {
                Icon(
                    imageVector = if (deleting) Icons.Rounded.Delete else if (quickConfirm) Icons.Rounded.Check else Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = actionContent
                )
                Text(
                    if (deleting) "حذف" else if (quickConfirm) "تأیید" else "ویرایش",
                    color = actionContent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    ) {
        FinanceCard(
            modifier = Modifier.fillMaxWidth().testTag("transaction-card-${transaction.id}")
                .semantics {
                    customActions = buildList {
                        add(CustomAccessibilityAction("جزئیات و ویرایش تراکنش") { onClick(); true })
                        if (quickConfirm) add(CustomAccessibilityAction("تأیید پیشنهاد تراکنش") { onQuickConfirm(); true })
                        add(CustomAccessibilityAction("درخواست حذف تراکنش") { onDelete(); true })
                    }
                },
            contentPadding = PaddingValues(0.dp),
            onClick = onClick
        ) {
            if (compact) CompactTransactionRow(transaction, amountsVisible)
            else FinanceTransactionRow(
                tx = transaction,
                amountsVisible = amountsVisible,
                embedded = true
            )
            TransactionActionsMenu(transaction.id, onClick, onDelete)
            if (transaction.status == "PENDING") {
                HorizontalDivider(modifier = Modifier.padding(horizontal = FinanceSpacing.sm))
                Row(
                    modifier = Modifier.padding(
                        horizontal = FinanceSpacing.sm,
                        vertical = FinanceSpacing.xs
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = FinanceThemeTokens.colors.warningContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = FinanceThemeTokens.colors.onWarningContainer
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                transaction.suggestedCategory?.let { suggestion ->
                                    val confidence = transaction.suggestionConfidence
                                        ?.let { " · ${MoneyFormatter.percent(it * 100)}" }.orEmpty()
                                    "پیشنهاد: $suggestion$confidence"
                                } ?: "نیازمند دسته‌بندی",
                                style = MaterialTheme.typography.labelMedium,
                                color = FinanceThemeTokens.colors.onWarningContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(FinanceSpacing.xs))
                    if (quickConfirm) {
                        Button(
                            onClick = onQuickConfirm,
                            contentPadding = PaddingValues(horizontal = FinanceSpacing.md),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-confirm-${transaction.id}")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تأیید", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        TextButton(onClick = onClick) { Text("بررسی") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFilterSheet(
    current: TransactionFilterState,
    categories: List<String>,
    banks: List<String>,
    onDismiss: () -> Unit,
    onApply: (TransactionFilterState) -> Unit,
    onReset: () -> Unit
) {
    var typeName by remember(current) { mutableStateOf(current.type.name) }
    var statusName by remember(current) { mutableStateOf(current.status.name) }
    var dateName by remember(current) { mutableStateOf(current.date.name) }
    var sortName by remember(current) { mutableStateOf(current.sort.name) }
    var category by remember(current) { mutableStateOf(current.category) }
    var bank by remember(current) { mutableStateOf(current.bank) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = FinanceSpacing.lg)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.padding(horizontal = FinanceSpacing.sectionHorizontal),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "فیلتر و مرتب‌سازی",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "نتیجه را بر اساس نوع، وضعیت، تاریخ، بانک یا دسته محدود کن.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onReset) { Text("بازنشانی") }
            }

            FilterSheetSection("نوع تراکنش") {
                items(TransactionTypeFilter.entries) { item ->
                    FilterChip(
                        selected = typeName == item.name,
                        onClick = { typeName = item.name },
                        label = { Text(item.label) }
                    )
                }
            }
            FilterSheetSection("وضعیت") {
                items(TransactionStatusFilter.entries) { item ->
                    FilterChip(
                        selected = statusName == item.name,
                        onClick = { statusName = item.name },
                        label = { Text(item.label) }
                    )
                }
            }
            FilterSheetSection("بازه زمانی") {
                items(TransactionDateFilter.entries) { item ->
                    FilterChip(
                        selected = dateName == item.name,
                        onClick = { dateName = item.name },
                        label = { Text(item.label) }
                    )
                }
            }
            FilterSheetSection("مرتب‌سازی") {
                items(TransactionSort.entries) { item ->
                    FilterChip(
                        selected = sortName == item.name,
                        onClick = { sortName = item.name },
                        label = { Text(item.label) }
                    )
                }
            }
            if (categories.isNotEmpty()) {
                FilterSheetSection("دسته‌بندی") {
                    item {
                        FilterChip(
                            selected = category == null,
                            onClick = { category = null },
                            label = { Text("همه دسته‌ها") }
                        )
                    }
                    items(categories) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = if (category == item) null else item },
                            label = { Text(item) }
                        )
                    }
                }
            }
            if (banks.isNotEmpty()) {
                FilterSheetSection("بانک") {
                    item {
                        FilterChip(
                            selected = bank == null,
                            onClick = { bank = null },
                            label = { Text("همه بانک‌ها") }
                        )
                    }
                    items(banks) { item ->
                        FilterChip(
                            selected = bank == item,
                            onClick = { bank = if (bank == item) null else item },
                            label = { Text(item) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onApply(
                        current.copy(
                            type = enumValueOrDefault(typeName, TransactionTypeFilter.ALL),
                            status = enumValueOrDefault(statusName, TransactionStatusFilter.ALL),
                            date = enumValueOrDefault(dateName, TransactionDateFilter.ALL),
                            category = category,
                            bank = bank,
                            sort = enumValueOrDefault(sortName, TransactionSort.NEWEST)
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FinanceSpacing.sectionHorizontal)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("اعمال فیلترها", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FilterSheetSection(
    title: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    Spacer(Modifier.height(FinanceSpacing.sm))
    Text(
        title,
        modifier = Modifier.padding(horizontal = FinanceSpacing.sectionHorizontal),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = FinanceSpacing.sectionHorizontal),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        content = content
    )
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(
    name: String,
    default: T
): T = enumValues<T>().firstOrNull { it.name == name } ?: default

/** After an inbox import: how many messages were already recorded and were merged, not re-added. */
@Composable
private fun DuplicateMergeBanner(
    notice: com.personal.financemanager.sms.DuplicateMergeNotice,
    onDismiss: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.CheckCircle, contentDescription = null, tone = FinanceTone.SUCCESS)
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("جلوگیری از ثبت دوباره", style = MaterialTheme.typography.titleSmall)
                Text(
                    buildString {
                        append("${MoneyFormatter.toPersianDigits(notice.duplicates.toString())} پیامک قبلاً ثبت شده بود و دوباره اضافه نشد")
                        if (notice.imported > 0) append("؛ ${MoneyFormatter.toPersianDigits(notice.imported.toString())} تراکنش جدید اضافه شد")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "بستن")
            }
        }
    }
}
