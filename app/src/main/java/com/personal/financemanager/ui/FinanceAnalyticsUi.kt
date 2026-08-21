package com.personal.financemanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.BudgetEntity
import kotlin.math.abs

@Composable
internal fun FinanceAnalyticsScreen(
    snapshot: FinanceSnapshot,
    budgets: List<BudgetEntity>,
    onSetBudget: (String, Long) -> Unit,
    onToggleBudget: (String, Boolean) -> Unit,
    onDeleteBudget: (String) -> Unit
) {
    var editorOpen by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<BudgetEntity?>(null) }

    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            FinanceHeader(
                "گزارش‌ها",
                "تحلیل ${PersianDateFormatter.monthLabel()} و روندهای قابل اقدام"
            )
        }

        item {
            FinanceAnalyticsOverview(snapshot)
            Spacer(Modifier.height(16.dp))
        }

        item {
            FinanceSection("هزینه‌ها به تفکیک دسته", "بیشترین سهم هزینه این ماه کجاست؟")
            FinancePanel { FinanceCategoryChart(snapshot.categories) }
            Spacer(Modifier.height(16.dp))
        }

        item {
            FinanceSection("روند ۷ روز اخیر", "مقایسه درآمد و هزینه روزانه")
            FinancePanel { FinanceSevenDayChart(snapshot.days) }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FinanceMetricCard("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                FinanceMetricCard("هزینه", snapshot.expenseToman, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            FinanceForecastCard(snapshot.forecast)
            Spacer(Modifier.height(18.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("بودجه‌های ماهانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "برای هر دسته سقف مشخص کن و قبل از عبور هشدار بگیر",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        editingBudget = null
                        editorOpen = true
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" بودجه")
                }
            }
        }

        if (budgets.isEmpty()) {
            item {
                FinancePanel {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("هنوز بودجه‌ای تعریف نشده", fontWeight = FontWeight.Bold)
                        Text(
                            "مثلاً برای خوراک یا خرید یک سقف ماهانه بگذار.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(9.dp))
                        OutlinedButton(
                            onClick = {
                                editingBudget = null
                                editorOpen = true
                            }
                        ) { Text("اولین بودجه را بساز") }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        } else {
            items(budgets, key = { it.category }) { budget ->
                val progress = snapshot.budgets.firstOrNull { it.category == budget.category }
                    ?: BudgetProgress(
                        category = budget.category,
                        spentToman = 0L,
                        limitToman = budget.monthlyLimitToman,
                        ratio = 0.0,
                        remainingToman = budget.monthlyLimitToman
                    )
                FinanceBudgetManagerCard(
                    budget = budget,
                    progress = progress,
                    onToggle = { onToggleBudget(budget.category, it) },
                    onEdit = {
                        editingBudget = budget
                        editorOpen = true
                    },
                    onDelete = { pendingDelete = budget }
                )
            }
            item { Spacer(Modifier.height(12.dp)) }
        }

        item {
            FinanceSection("پرداخت‌های تکرارشونده", "اشتراک، قبض و پرداخت‌های منظم")
            FinanceRecurringOverview(snapshot.recurringExpenses)
            Spacer(Modifier.height(16.dp))
        }

        item {
            FinanceSection("خرج‌های غیرعادی", "مبالغی که با رفتار معمولت فرق دارند")
            FinanceAnomalyOverview(snapshot.anomalies)
            Spacer(Modifier.height(16.dp))
        }

        item {
            FinanceSection("بینش‌ها", "نکات و هشدارهای قابل اقدام")
            FinanceInsights(snapshot.insights)
        }
    }

    if (editorOpen) {
        FinanceBudgetDialog(
            existing = editingBudget,
            onDismiss = { editorOpen = false },
            onSave = { category, limit ->
                onSetBudget(category, limit)
                editorOpen = false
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
                        onDeleteBudget(budget.category)
                        pendingDelete = null
                    }
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun FinanceAnalyticsOverview(snapshot: FinanceSnapshot) {
    val semantic = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors
    val positive = snapshot.netToman >= 0L
    val accent = if (positive) semantic.income else semantic.expense
    val activeBudgets = snapshot.budgets.size
    val attentionBudgets = snapshot.budgets.count { it.ratio >= 0.85 }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "خالص ${PersianDateFormatter.monthLabel()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                    )
                    Text(
                        (if (snapshot.netToman < 0L) "− " else "") + MoneyFormatter.fullToman(abs(snapshot.netToman)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = accent
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (positive) semantic.successContainer else MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "نرخ پس‌انداز",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (positive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            MoneyFormatter.percent(snapshot.savingsRate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = if (positive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsStatusPill(
                    text = "${MoneyFormatter.toPersianDigits(snapshot.recurringExpenses.size.toString())} پرداخت تکراری",
                    modifier = Modifier.weight(1f)
                )
                AnalyticsStatusPill(
                    text = if (activeBudgets == 0) "بدون بودجه فعال" else if (attentionBudgets > 0)
                        "${MoneyFormatter.toPersianDigits(attentionBudgets.toString())} بودجه نیازمند توجه"
                    else "${MoneyFormatter.toPersianDigits(activeBudgets.toString())} بودجه تحت کنترل",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AnalyticsStatusPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FinanceMetricCard(title: String, amount: Long, modifier: Modifier) {
    val semantic = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors
    val income = title.contains("درآمد")
    val container = if (income) semantic.successContainer else MaterialTheme.colorScheme.errorContainer
    val foreground = if (income) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.76f))
            Text(
                (if (amount < 0) "− " else "") + MoneyFormatter.compactToman(abs(amount)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = foreground
            )
            Text("تومان", style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.68f))
        }
    }
}

@Composable
private fun FinanceBudgetManagerCard(
    budget: BudgetEntity,
    progress: BudgetProgress,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = com.personal.financemanager.ui.theme.FinanceThemeTokens.colors.elevatedCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(budget.category, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "سقف ${MoneyFormatter.fullToman(budget.monthlyLimitToman)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = budget.enabled, onCheckedChange = onToggle)
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "ویرایش")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                }
            }

            if (budget.enabled) {
                Spacer(Modifier.height(7.dp))
                LinearProgressIndicator(
                    progress = { progress.ratio.coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = if (progress.ratio >= 1.0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(7.dp))
                Row {
                    Text(
                        "مصرف ${MoneyFormatter.fullToman(progress.spentToman)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        when {
                            progress.ratio >= 1.0 -> "سقف رد شده"
                            progress.ratio >= 0.85 -> "نزدیک سقف"
                            else -> "${MoneyFormatter.percent(progress.ratio * 100)} مصرف شده"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (progress.ratio >= 0.85) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Text(
                    "هشدار این بودجه فعلاً خاموش است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FinanceBudgetDialog(
    existing: BudgetEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var category by remember(existing?.category) {
        mutableStateOf(existing?.category ?: FinanceCategories.first())
    }
    var amount by remember(existing?.monthlyLimitToman) {
        mutableStateOf(existing?.monthlyLimitToman?.toString().orEmpty())
    }
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing == null) "بودجه ماهانه جدید" else "ویرایش بودجه ${existing.category}",
                fontWeight = FontWeight.Black
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "سقف هزینه را به تومان وارد کن. وقتی به ۸۵٪ برسی، برنامه هشدار می‌دهد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (existing == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FinanceCategories.filter { it != "انتقال" }) { item ->
                            FilterChip(
                                selected = category == item,
                                onClick = { category = item },
                                label = { Text(item) }
                            )
                        }
                    }
                    Text(
                        "دسته انتخاب‌شده: $category",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("سقف ماهانه (تومان)") },
                    supportingText = {
                        parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    parsedAmount?.let { onSave(category, it) }
                },
                enabled = parsedAmount != null
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
