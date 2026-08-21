package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("هدف‌های من", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text("برای برنامه‌های مهم، قدم‌به‌قدم پس‌انداز کن", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(onClick = onAddGoal) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" هدف جدید")
        }
    }

    if (portfolio.goals.isEmpty()) {
        FinancePanel {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("هنوز هدف مالی نداری", fontWeight = FontWeight.Bold)
                Text(
                    "مثلاً صندوق اضطراری، سفر یا خرید ماشین را تعریف کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onAddGoal) { Text("اولین هدف را بساز") }
            }
        }
    } else {
        GoalPortfolioSummary(portfolio)
        Spacer(Modifier.height(8.dp))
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
private fun GoalPortfolioSummary(portfolio: GoalPortfolio) {
    val ratio = if (portfolio.totalTargetsToman > 0L)
        portfolio.totalSavedToman.toDouble() / portfolio.totalTargetsToman.toDouble() else 0.0
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("پیشرفت کل اهداف", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f))
                    Text(
                        MoneyFormatter.fullToman(portfolio.totalSavedToman),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)) {
                    Text(
                        MoneyFormatter.percent(ratio * 100),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { ratio.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "از مجموع ${MoneyFormatter.fullToman(portfolio.totalTargetsToman)} · ${MoneyFormatter.toPersianDigits(portfolio.goals.count { !it.isCompleted }.toString())} هدف فعال",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
            )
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
    val icon = goalIcon(progress.goal.category)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.elevatedCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                    }
                }
                Spacer(Modifier.size(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(progress.goal.title, fontWeight = FontWeight.Black, style = MaterialTheme.typography.bodyLarge)
                    Text(progress.goal.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (progress.isCompleted) FinanceThemeTokens.colors.successContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        if (progress.isCompleted) "تکمیل" else MoneyFormatter.percent(progress.progress * 100),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (progress.isCompleted) FinanceThemeTokens.colors.onSuccessContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            LinearProgressIndicator(
                progress = { progress.progress.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(7.dp))
            Row {
                Text(
                    "پس‌انداز ${MoneyFormatter.fullToman(progress.savedToman)}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "هدف ${MoneyFormatter.fullToman(progress.goal.targetAmountToman)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val targetDateLabel = progress.goal.targetDateAt?.let { timestamp ->
                PersianDateFormatter.format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate())
            }
            if (targetDateLabel != null || progress.monthsRemaining != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        targetDateLabel?.let { append("موعد: ").append(it) }
                        progress.monthsRemaining?.let { months ->
                            if (isNotEmpty()) append(" · ")
                            append(MoneyFormatter.toPersianDigits(months.toString())).append(" ماه باقی مانده")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!progress.isCompleted && progress.requiredMonthlyToman > 0) {
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "پیشنهاد ماهانه: ${MoneyFormatter.fullToman(progress.requiredMonthlyToman)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilledTonalButton(
                    onClick = { onAddMoney(progress.goal.id) },
                    modifier = Modifier.weight(1f),
                    enabled = !progress.isCompleted
                ) { Text("+ واریز") }
                OutlinedButton(
                    onClick = { onWithdrawMoney(progress.goal.id) },
                    modifier = Modifier.weight(1f),
                    enabled = progress.savedToman > 0L
                ) { Text("برداشت") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
    val initialMonths = remember(existing?.id) {
        existing?.targetDateAt?.let { target ->
            val zone = ZoneId.systemDefault()
            val start = Instant.now().atZone(zone).toLocalDate()
            val end = Instant.ofEpochMilli(target).atZone(zone).toLocalDate()
            ChronoUnit.MONTHS.between(start.withDayOfMonth(1), end.withDayOfMonth(1))
                .coerceAtLeast(1L)
                .toString()
        }.orEmpty()
    }
    var months by remember(existing?.id) { mutableStateOf(initialMonths) }
    var priority by remember(existing?.id) { mutableStateOf(existing?.priority ?: "MEDIUM") }
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val parsedMonths = MoneyFormatter.toAsciiDigits(months).trim().toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "هدف مالی جدید" else "ویرایش هدف", fontWeight = FontWeight.Black) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("نام هدف") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("نوع هدف", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GoalCategories) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item) }
                        )
                    }
                }
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text("مبلغ هدف (تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    months,
                    { months = it },
                    label = { Text("چند ماه تا هدف؟ (اختیاری)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("اولویت", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HIGH" to "زیاد", "MEDIUM" to "متوسط", "LOW" to "کم").forEach { (value, label) ->
                        FilterChip(
                            selected = priority == value,
                            onClick = { priority = value },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && parsedAmount != null,
                onClick = {
                    val target = when {
                        parsedMonths == null -> null
                        existing?.targetDateAt != null && months.trim() == initialMonths -> existing.targetDateAt
                        else -> Instant.now().atZone(ZoneId.systemDefault())
                            .plusMonths(parsedMonths.toLong())
                            .toInstant()
                            .toEpochMilli()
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
    maxAvailableToman: Long? = null,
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
                OutlinedTextField(
                    amount,
                    { amount = it },
                    label = { Text("مبلغ (تومان)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        if (withdrawing && maxAvailableToman != null) {
                            Text("حداکثر قابل برداشت: ${MoneyFormatter.fullToman(maxAvailableToman)}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(note, { note = it }, label = { Text("یادداشت (اختیاری)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val validAmount = parsed != null && (!withdrawing || maxAvailableToman == null || parsed <= maxAvailableToman)
            Button(enabled = validAmount, onClick = { parsed?.let { onSave(if (withdrawing) -it else it, note) } }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
internal fun FinanceGoalMiniCard(goal: GoalProgress, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.elevatedCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = onOpen
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(goalIcon(goal.goal.category), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                    }
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.goal.title, fontWeight = FontWeight.Black)
                    Text(goal.goal.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(MoneyFormatter.percent(goal.progress * 100), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(9.dp))
            LinearProgressIndicator(
                progress = { goal.progress.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(7.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${MoneyFormatter.fullToman(goal.savedToman)} ذخیره شده · ${MoneyFormatter.fullToman(goal.remainingToman)} باقی مانده",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun goalIcon(category: String): ImageVector = when {
    category.contains("اضطراری") -> Icons.Rounded.Savings
    category.contains("خودرو") -> Icons.Rounded.DirectionsCar
    category.contains("خانه") -> Icons.Rounded.Home
    category.contains("سفر") -> Icons.Rounded.Flight
    category.contains("سرمایه") -> Icons.Rounded.TrendingUp
    category.contains("بدهی") -> Icons.Rounded.CreditCard
    category.contains("آموزش") -> Icons.Rounded.School
    else -> Icons.Rounded.Flag
}
