package com.personal.financemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import kotlinx.coroutines.launch

private enum class AnalyticsSection(
    val label: String,
    val icon: ImageVector
) {
    OVERVIEW("خلاصه", Icons.Rounded.BarChart),
    BUDGETS("بودجه", Icons.Rounded.Savings),
    SMART("هوشمند", Icons.Rounded.AutoAwesome)
}

@Composable
internal fun FinanceAnalyticsScreen(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    budgets: List<BudgetEntity>,
    amountsVisible: Boolean,
    onAmountsVisibilityChange: (Boolean) -> Unit,
    snackbarHostState: SnackbarHostState,
    onOpenTransaction: (TransactionEntity) -> Unit,
    onSetBudget: (String, Long, (BudgetEntity?) -> Unit) -> Unit,
    onToggleBudget: (String, Boolean, (BudgetEntity?) -> Unit) -> Unit,
    onDeleteBudget: (BudgetEntity, () -> Unit) -> Unit,
    onRestoreBudget: (BudgetEntity) -> Unit
) {
    var sectionName by rememberSaveable { mutableStateOf(AnalyticsSection.OVERVIEW.name) }
    val section = AnalyticsSection.entries.firstOrNull { it.name == sectionName }
        ?: AnalyticsSection.OVERVIEW
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var suggestedCategory by remember { mutableStateOf<String?>(null) }
    var suggestedAmount by remember { mutableStateOf<Long?>(null) }
    var pendingDelete by remember { mutableStateOf<BudgetEntity?>(null) }
    var selectedCategory by remember { mutableStateOf<CategorySlice?>(null) }
    val scope = rememberCoroutineScope()

    fun showBudgetUndo(
        message: String,
        previous: BudgetEntity?,
        saved: BudgetEntity
    ) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "بازگردانی",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                if (previous != null) {
                    onRestoreBudget(previous)
                } else {
                    onDeleteBudget(saved) {}
                }
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            FinanceHeader(
                title = "گزارش‌ها",
                subtitle = "مقایسه ${snapshot.comparison.current.label} با ${snapshot.comparison.previous.label}",
                actionIcon = if (amountsVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                actionContentDescription = if (amountsVisible) "مخفی کردن مبلغ‌ها" else "نمایش مبلغ‌ها",
                onAction = { onAmountsVisibilityChange(!amountsVisible) }
            )
        }

        item {
            AnalyticsSectionSelector(
                selected = section,
                onSelect = { sectionName = it.name }
            )
            Spacer(Modifier.height(12.dp))
        }

        when (section) {
            AnalyticsSection.OVERVIEW -> {
                item {
                    FinanceMonthComparisonHero(
                        comparison = snapshot.comparison,
                        amountsVisible = amountsVisible
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (snapshot.comparison.current.pendingCount > 0) {
                    item {
                        FinanceReportAccuracyBanner(snapshot.comparison.current.pendingCount)
                        Spacer(Modifier.height(14.dp))
                    }
                }

                item {
                    FinanceSection(
                        title = "مقایسه با ماه قبل",
                        subtitle = "درآمد، هزینه و خالص جریان مالی"
                    )
                    FinanceMetricComparisonGrid(
                        comparison = snapshot.comparison,
                        amountsVisible = amountsVisible
                    )
                    Spacer(Modifier.height(16.dp))
                }

                item {
                    FinanceSection(
                        title = "روند شش‌ماهه",
                        subtitle = "نمای کلی درآمد و هزینه در ماه‌های اخیر"
                    )
                    FinancePanel {
                        FinanceMonthlyTrendChart(
                            points = snapshot.monthlyTrend,
                            amountsVisible = amountsVisible
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                item {
                    FinanceSection(
                        title = "هزینه به تفکیک دسته",
                        subtitle = "برای جزئیات هر دسته روی آن بزن"
                    )
                    FinanceCategoryPerformanceList(
                        categories = snapshot.categories,
                        amountsVisible = amountsVisible,
                        onCategoryClick = { selectedCategory = it }
                    )
                    Spacer(Modifier.height(16.dp))
                }

                item {
                    FinanceSection(
                        title = "هفت روز اخیر",
                        subtitle = "ریتم کوتاه‌مدت درآمد و هزینه"
                    )
                    FinancePanel { FinanceSevenDayChart(snapshot.days, amountsVisible) }
                }
            }

            AnalyticsSection.BUDGETS -> {
                item {
                    FinanceBudgetOverviewCard(
                        overview = snapshot.budgetOverview,
                        amountsVisible = amountsVisible,
                        onAddBudget = {
                            editingBudget = null
                            suggestedCategory = null
                            suggestedAmount = null
                            editorOpen = true
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                }

                if (snapshot.budgetSuggestions.isNotEmpty()) {
                    item {
                        FinanceSection(
                            title = "پیشنهاد بودجه",
                            subtitle = "بر اساس روند این ماه و سه ماه گذشته"
                        )
                        FinanceBudgetSuggestions(
                            suggestions = snapshot.budgetSuggestions,
                            amountsVisible = amountsVisible,
                            onApply = { suggestion ->
                                suggestedCategory = suggestion.category
                                suggestedAmount = suggestion.recommendedLimitToman
                                editingBudget = null
                                editorOpen = true
                            }
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }

                item {
                    FinanceSection(
                        title = "بودجه‌های ماهانه",
                        subtitle = if (budgets.isEmpty()) {
                            "برای دسته‌های مهم سقف هزینه مشخص کن"
                        } else {
                            "پیش‌بینی پایان ماه کنار مصرف واقعی نمایش داده می‌شود"
                        },
                        actionLabel = "افزودن",
                        onAction = {
                            editingBudget = null
                            suggestedCategory = null
                            suggestedAmount = null
                            editorOpen = true
                        }
                    )
                }

                if (budgets.isEmpty()) {
                    item {
                        FinanceBudgetEmptyState(
                            onAddBudget = {
                                editingBudget = null
                                suggestedCategory = null
                                suggestedAmount = null
                                editorOpen = true
                            }
                        )
                    }
                } else {
                    items(budgets, key = { it.category }) { budget ->
                        val progress = snapshot.budgets.firstOrNull { it.category == budget.category }
                            ?: BudgetProgress(
                                category = budget.category,
                                spentToman = 0L,
                                limitToman = budget.monthlyLimitToman,
                                ratio = 0.0,
                                remainingToman = budget.monthlyLimitToman,
                                projectedToman = 0L,
                                projectedRatio = 0.0,
                                health = BudgetHealth.ON_TRACK,
                                recommendedLimitToman = budget.monthlyLimitToman
                            )
                        FinanceBudgetManagerCard(
                            budget = budget,
                            progress = progress,
                            amountsVisible = amountsVisible,
                            onToggle = { enabled ->
                                val previous = budget
                                onToggleBudget(budget.category, enabled) { saved ->
                                    saved?.let {
                                        showBudgetUndo(
                                            message = if (enabled) "هشدار بودجه فعال شد" else "هشدار بودجه خاموش شد",
                                            previous = previous,
                                            saved = it
                                        )
                                    }
                                }
                            },
                            onEdit = {
                                editingBudget = budget
                                suggestedCategory = null
                                suggestedAmount = null
                                editorOpen = true
                            },
                            onDelete = { pendingDelete = budget }
                        )
                    }
                }
            }

            AnalyticsSection.SMART -> {
                item {
                    FinanceForecastCard(
                        forecast = snapshot.forecast,
                        amountsVisible = amountsVisible
                    )
                    Spacer(Modifier.height(18.dp))
                }

                item {
                    FinanceSection(
                        title = "پرداخت‌های تکرارشونده",
                        subtitle = "اشتراک، قبض و پرداخت‌های منظم"
                    )
                    FinanceRecurringOverview(
                        items = snapshot.recurringExpenses,
                        amountsVisible = amountsVisible
                    )
                    Spacer(Modifier.height(16.dp))
                }

                item {
                    FinanceSection(
                        title = "خرج‌های غیرعادی",
                        subtitle = "مبالغی که با رفتار معمولت فرق دارند"
                    )
                    FinanceAnomalyOverview(
                        items = snapshot.anomalies,
                        amountsVisible = amountsVisible,
                        onClick = { anomaly ->
                            transactions.firstOrNull { it.id == anomaly.transactionId }?.let(onOpenTransaction)
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                }

                item {
                    FinanceSection(
                        title = "بینش‌ها",
                        subtitle = "نکات و هشدارهای قابل اقدام"
                    )
                    FinanceInsights(snapshot.insights, amountsVisible)
                }
            }
        }
    }

    if (editorOpen) {
        FinanceBudgetEditorSheet(
            existing = editingBudget,
            initialCategory = suggestedCategory,
            initialAmountToman = suggestedAmount,
            onDismiss = { editorOpen = false },
            onSave = { category, limit ->
                val previous = editingBudget
                onSetBudget(category, limit) { saved ->
                    editorOpen = false
                    saved?.let {
                        showBudgetUndo(
                            message = if (previous == null) "بودجه $category ساخته شد" else "بودجه $category به‌روزرسانی شد",
                            previous = previous,
                            saved = it
                        )
                    }
                }
            }
        )
    }

    pendingDelete?.let { budget ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف بودجه ${budget.category}؟") },
            text = { Text("تراکنش‌ها حذف نمی‌شوند؛ فقط سقف ماهانه این دسته پاک می‌شود.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteBudget(budget) {
                            scope.launch {
                                val result = snackbarHostState.showSnackbar(
                                    message = "بودجه ${budget.category} حذف شد",
                                    actionLabel = "بازگردانی",
                                    duration = SnackbarDuration.Long
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    onRestoreBudget(budget)
                                }
                            }
                        }
                    }
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }

    selectedCategory?.let { category ->
        FinanceCategoryDetailSheet(
            category = category,
            transactions = transactions,
            comparison = snapshot.comparison,
            budget = snapshot.budgets.firstOrNull { it.category == category.name },
            amountsVisible = amountsVisible,
            onDismiss = { selectedCategory = null },
            onOpenTransaction = { transaction ->
                selectedCategory = null
                onOpenTransaction(transaction)
            }
        )
    }
}

@Composable
private fun AnalyticsSectionSelector(
    selected: AnalyticsSection,
    onSelect: (AnalyticsSection) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnalyticsSection.entries.forEach { item ->
                val active = item == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(item) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (active) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                    tonalElevation = if (active) 1.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceReportAccuracyBanner(pendingCount: Int) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        containerColor = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.infoContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.PieChart,
                contentDescription = null,
                tint = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.onInfoContainer
            )
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "دقت گزارش قابل بهترشدن است",
                    fontWeight = FontWeight.ExtraBold,
                    color = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.onInfoContainer
                )
                Text(
                    "${MoneyFormatter.toPersianDigits(pendingCount.toString())} تراکنش این ماه هنوز تأیید نشده و ممکن است دسته‌بندی‌ها تغییر کنند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.onInfoContainer
                )
            }
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.onInfoContainer
            )
        }
    }
}
