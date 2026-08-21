package com.personal.financemanager.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            FinanceHeader(
                "تحلیل مالی",
                "پیش‌بینی، الگوهای تکراری، بودجه و هشدارهای هوشمند"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FinanceMetricCard("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                FinanceMetricCard("هزینه", snapshot.expenseToman, Modifier.weight(1f))
            }
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FinanceMetricCard("خالص", snapshot.netToman, Modifier.weight(1f))
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(15.dp)) {
                        Text(
                            "نرخ پس‌انداز",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            MoneyFormatter.percent(snapshot.savingsRate),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "این ماه",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(15.dp))
            FinancePanel {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Ø±ÙˆÙ†Ø¯ Ù‡ÙØª Ú±ÙˆØ² Ø§Ø®ÛŒØ±",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Ù…Ù‚Ø§ÛŒØ³Ù‡ Ø¯Ø±Ø¢Ù…Ø¯ Ùˆ Ù‡Ø²ÛŒÙ†Ù‡",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FinanceSevenDayChart(snapshot.days)
                }
            }
            Spacer(Modifier.height(15.dp))
            FinanceForecastCard(snapshot.forecast)
            Spacer(Modifier.height(18.dp))
        }

        item {
            FinanceSection(
                "پرداخت‌های تکرارشونده",
                "اشتراک، قبض یا پرداخت منظمی که از سابقه تشخیص داده شده"
            )
            FinanceRecurringOverview(snapshot.recurringExpenses)
            Spacer(Modifier.height(18.dp))
        }

        item {
            FinanceSection(
                "خرج‌های غیرعادی",
                "مقایسه مبلغ جدید با سابقه همان پذیرنده یا دسته"
            )
            FinanceAnomalyOverview(snapshot.anomalies)
            Spacer(Modifier.height(18.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("بودجه‌های ماهانه", fontWeight = FontWeight.ExtraBold)
                    Text(
                        "قبل از خرج، سقف هر دسته را مشخص کن",
                        fontSize = 10.sp,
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
                            "مثلاً برای خوراک یا خرید یک سقف ماهانه بگذار تا برنامه قبل از رد شدن سقف هشدار بدهد.",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(9.dp))
                        OutlinedButton(
                            onClick = {
                                editingBudget = null
                                editorOpen = true
                            }
                        ) {
                            Text("اولین بودجه را بساز")
                        }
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
            FinanceSection("روند هفتگی", "مقایسه درآمد و هزینه روزانه")
            FinancePanel { FinanceSevenDayChart(snapshot.days) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            FinanceSection("سهم دسته‌ها", "پول بیشتر کجا خرج شده؟")
            FinancePanel { FinanceCategoryChart(snapshot.categories) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            FinanceSection("پیشنهادها", "هشدارها و نکات قابل اقدام")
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
private fun FinanceMetricCard(title: String, amount: Long, modifier: Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(
                title,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                (if (amount < 0) "− " else "") + MoneyFormatter.compactToman(abs(amount)),
                fontSize = 18.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "تومان",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(budget.category, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "سقف ${MoneyFormatter.fullToman(budget.monthlyLimitToman)}",
                        fontSize = 10.sp,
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
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        when {
                            progress.ratio >= 1.0 -> "سقف رد شده"
                            progress.ratio >= 0.85 -> "نزدیک سقف"
                            else -> "${MoneyFormatter.percent(progress.ratio * 100)} مصرف شده"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (progress.ratio >= 0.85) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Text(
                    "هشدار این بودجه فعلاً خاموش است.",
                    fontSize = 10.sp,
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
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (existing == null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FinanceCategories.filter { it != "انتقال" }) { item ->
                            AssistChip(
                                onClick = { category = item },
                                label = { Text(item) }
                            )
                        }
                    }
                    Text(
                        "دسته انتخاب‌شده: $category",
                        fontSize = 10.sp,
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
