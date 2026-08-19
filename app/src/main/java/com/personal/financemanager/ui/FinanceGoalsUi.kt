package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.data.FinancialGoalEntity
import java.time.Instant
import java.time.ZoneId

internal val GoalCategories = listOf("صندوق اضطراری", "خرید خودرو", "خانه", "سفر", "سرمایه‌گذاری", "تسویه بدهی", "آموزش", "سایر")

@Composable
internal fun FinanceGoalsSection(
    portfolio: GoalPortfolio,
    onAddGoal: () -> Unit,
    onEditGoal: (FinancialGoalEntity) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddMoney: (String) -> Unit,
    onWithdrawMoney: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("اهداف و صندوق‌ها", fontWeight = FontWeight.ExtraBold)
            Text("برای خریدها و تصمیم‌های بزرگ، پول را هدفمند کنار بگذار", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(onClick = onAddGoal) {
            androidx.compose.material3.Icon(Icons.Rounded.Add, contentDescription = null)
            Text(" هدف")
        }
    }

    if (portfolio.goals.isEmpty()) {
        FinancePanel {
            Column {
                Text("هنوز هدف مالی نداری", fontWeight = FontWeight.Bold)
                Text("مثلاً صندوق اضطراری، خرید ماشین یا تسویه یک بدهی را تعریف کن.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onAddGoal) { Text("اولین هدف را بساز") }
            }
        }
    } else {
        portfolio.goals.forEach { progress ->
            GoalCard(progress, onEditGoal, onDeleteGoal, onAddMoney, onWithdrawMoney)
        }
        if (portfolio.insights.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FinanceInsights(portfolio.insights)
        }
    }
}

@Composable
private fun GoalCard(
    progress: GoalProgress,
    onEdit: (FinancialGoalEntity) -> Unit,
    onDelete: (String) -> Unit,
    onAddMoney: (String) -> Unit,
    onWithdrawMoney: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp), shape = RoundedCornerShape(22.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text(progress.goal.title, fontWeight = FontWeight.Black)
                    Text(progress.goal.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (progress.isCompleted) "تکمیل" else MoneyFormatter.percent(progress.progress * 100),
                    fontWeight = FontWeight.Bold,
                    color = if (progress.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.progress.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "${MoneyFormatter.fullToman(progress.savedToman)} از ${MoneyFormatter.fullToman(progress.goal.targetAmountToman)}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!progress.isCompleted && progress.requiredMonthlyToman > 0) {
                Text(
                    "پیشنهاد: ماهانه ${MoneyFormatter.fullToman(progress.requiredMonthlyToman)} کنار بگذار",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilledTonalButton(onClick = { onAddMoney(progress.goal.id) }, modifier = Modifier.weight(1f)) { Text("+ واریز") }
                OutlinedButton(onClick = { onWithdrawMoney(progress.goal.id) }, modifier = Modifier.weight(1f)) { Text("برداشت") }
                TextButton(onClick = { onEdit(progress.goal) }) { Text("ویرایش") }
                TextButton(onClick = { onDelete(progress.goal.id) }) { Text("حذف") }
            }
        }
    }
}

@Composable
internal fun GoalEditorDialog(
    existing: FinancialGoalEntity?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, Long, Long?, String) -> Unit
) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: GoalCategories.first()) }
    var amount by remember(existing?.id) { mutableStateOf(existing?.targetAmountToman?.toString().orEmpty()) }
    var months by remember(existing?.id) {
        val m = existing?.targetDateAt?.let {
            val now = System.currentTimeMillis()
            ((it - now) / (30L * 24L * 60L * 60L * 1000L)).coerceAtLeast(1L).toString()
        }.orEmpty()
        mutableStateOf(m)
    }
    var priority by remember(existing?.id) { mutableStateOf(existing?.priority ?: "MEDIUM") }
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val parsedMonths = MoneyFormatter.toAsciiDigits(months).trim().toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "هدف مالی جدید" else "ویرایش هدف", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("نام هدف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("نوع هدف", fontSize = 10.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GoalCategories) { item -> AssistChip(onClick = { category = item }, label = { Text(item) }) }
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("مبلغ هدف (تومان)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(months, { months = it }, label = { Text("چند ماه تا هدف؟ (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("اولویت", fontSize = 10.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HIGH" to "زیاد", "MEDIUM" to "متوسط", "LOW" to "کم").forEach { (value, label) ->
                        AssistChip(onClick = { priority = value }, label = { Text(label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && parsedAmount != null,
                onClick = {
                    val target = parsedMonths?.let {
                        Instant.now().atZone(ZoneId.systemDefault()).plusMonths(it.toLong()).toInstant().toEpochMilli()
                    }
                    onSave(existing?.id, title, category, parsedAmount ?: 0L, target, priority)
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
internal fun GoalMovementDialog(
    title: String,
    withdrawing: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, String?) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val parsed = MoneyFormatter.parseTomanInput(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (withdrawing) "برداشت از $title" else "واریز به $title") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amount, { amount = it }, label = { Text("مبلغ (تومان)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("یادداشت (اختیاری)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = parsed != null, onClick = { parsed?.let { onSave(if (withdrawing) -it else it, note) } }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
internal fun FinanceGoalMiniCard(goal: GoalProgress, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.goal.title, fontWeight = FontWeight.Black)
                    Text(goal.goal.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(MoneyFormatter.percent(goal.progress * 100), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { goal.progress.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${MoneyFormatter.fullToman(goal.savedToman)} ذخیره شده · ${MoneyFormatter.fullToman(goal.remainingToman)} باقی مانده",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
