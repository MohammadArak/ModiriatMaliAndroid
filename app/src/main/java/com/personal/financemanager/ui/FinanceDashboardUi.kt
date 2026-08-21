package com.personal.financemanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlin.math.max

internal val FinanceCategories = listOf(
    "خوراک",
    "خرید",
    "حمل‌ونقل",
    "خانه",
    "قبوض و ارتباطات",
    "درمان",
    "آموزش",
    "سرمایه‌گذاری",
    "کسب‌وکار",
    "تفریح",
    "انتقال",
    "سایر"
)

@Composable
internal fun FinanceHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            modifier = Modifier.size(42.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
internal fun FinanceBudgetProgressRow(budget: BudgetProgress) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                budget.category,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                MoneyFormatter.percent(budget.ratio * 100),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (budget.ratio >= 0.85) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(7.dp))
        LinearProgressIndicator(
            progress = { budget.ratio.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth().height(7.dp),
            color = if (budget.ratio >= 1.0) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "${MoneyFormatter.fullToman(budget.spentToman)} از ${MoneyFormatter.fullToman(budget.limitToman)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FinanceSection(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun FinancePanel(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.elevatedCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.padding(18.dp)) { content() }
    }
}

@Composable
internal fun FinanceSevenDayChart(days: List<DayPoint>) {
    val expenseColor = FinanceThemeTokens.colors.expense
    val incomeColor = FinanceThemeTokens.colors.income
    val maxValue = max(1L, days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L)

    Column(modifier = Modifier.fillMaxWidth().height(188.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(142.dp)) {
            val groupWidth = size.width / max(1, days.size)
            val maxHeight = size.height - 10.dp.toPx()
            days.forEachIndexed { index, day ->
                val center = groupWidth * index + groupWidth / 2
                val barWidth = minOf(11.dp.toPx(), groupWidth * 0.20f)
                val expenseHeight = day.expenseToman.toFloat() / maxValue * maxHeight
                val incomeHeight = day.incomeToman.toFloat() / maxValue * maxHeight
                drawRoundRect(
                    color = expenseColor.copy(alpha = 0.88f),
                    topLeft = Offset(center - barWidth - 2.dp.toPx(), size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(center + 2.dp.toPx(), size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            days.forEach { day ->
                Text(day.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FinanceLegend(expenseColor, "هزینه")
            FinanceLegend(incomeColor, "درآمد")
        }
    }
}

@Composable
private fun FinanceLegend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun FinanceCategoryChart(categories: List<CategorySlice>) {
    if (categories.isEmpty()) {
        FinanceEmptyState("هنوز داده کافی نداریم")
        return
    }

    val total = categories.sumOf { it.amountToman }.coerceAtLeast(1)
    val displayedCategories = if (categories.size > 5) {
        categories.take(5) + CategorySlice("سایر", categories.drop(5).sumOf { it.amountToman })
    } else categories

    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        Color(0xFF7A5BE7),
        Color(0xFFEF6470),
        MaterialTheme.colorScheme.outlineVariant
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var start = -90f
                displayedCategories.forEachIndexed { index, category ->
                    val sweep = category.amountToman.toFloat() / total * 360f
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = start + 1.2f,
                        sweepAngle = (sweep - 2.4f).coerceAtLeast(0f),
                        useCenter = false,
                        style = Stroke(17.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("هزینه", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(MoneyFormatter.compactToman(total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            displayedCategories.forEachIndexed { index, category ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).background(colors[index % colors.size], CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = category.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = MoneyFormatter.percent(category.amountToman.toDouble() / total * 100),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun FinanceInsights(items: List<FinanceInsight>) {
    if (items.isEmpty()) {
        FinancePanel { FinanceEmptyState("بعد از چند تراکنش، پیشنهادها اینجا ظاهر می‌شوند") }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items.forEach { insight ->
            val semantic = FinanceThemeTokens.colors
            val background = when (insight.tone) {
                InsightTone.GOOD -> semantic.successContainer
                InsightTone.WARNING -> semantic.warningContainer
                InsightTone.INFO -> semantic.infoContainer
            }
            val foreground = when (insight.tone) {
                InsightTone.GOOD -> semantic.onSuccessContainer
                InsightTone.WARNING -> semantic.onWarningContainer
                InsightTone.INFO -> semantic.onInfoContainer
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = background
            ) {
                Row(modifier = Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                    Surface(shape = CircleShape, color = foreground.copy(alpha = 0.10f)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = foreground,
                            modifier = Modifier.padding(7.dp).size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(insight.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = foreground)
                        Text(insight.body, style = MaterialTheme.typography.bodySmall, color = foreground.copy(alpha = 0.84f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceTransactionRow(tx: TransactionEntity, modifier: Modifier = Modifier) {
    val income = tx.type == "INCOME"
    val transfer = tx.type == "TRANSFER" || tx.contextKind == "TRANSFER"
    val semantic = FinanceThemeTokens.colors
    val category = tx.category ?: tx.suggestedCategory ?: when {
        transfer -> "انتقال"
        else -> "سایر"
    }
    val icon = categoryIcon(category, income, transfer)
    val tint = when {
        income -> semantic.income
        transfer -> semantic.transfer
        else -> categoryTint(category)
    }

    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = FinanceThemeTokens.colors.elevatedCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 0.dp
    ) {
        Row(modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(14.dp),
                color = tint.copy(alpha = 0.11f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tx.merchantName ?: tx.note ?: tx.suggestedReason ?: tx.bankName ?: "تراکنش",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        append(if (transfer) "انتقال بین حساب‌ها" else category)
                        tx.bankName?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                        append(" · ").append(PersianDateFormatter.timeLabel(tx.transactionAt))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.status == "PENDING") {
                    Text("نیازمند بررسی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        income -> "+ " + MoneyFormatter.display(tx.amount, tx.amountUnit)
                        transfer -> MoneyFormatter.display(tx.amount, tx.amountUnit)
                        else -> "− " + MoneyFormatter.display(tx.amount, tx.amountUnit)
                    },
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        income -> semantic.income
                        transfer -> semantic.transfer
                        else -> semantic.expense
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun categoryTint(category: String): Color = when {
    category.contains("خوراک") -> MaterialTheme.colorScheme.tertiary
    category.contains("خرید") -> Color(0xFFEF6470)
    category.contains("حمل") -> MaterialTheme.colorScheme.secondary
    category.contains("خانه") -> Color(0xFF7A5BE7)
    category.contains("قبوض") -> Color(0xFF38A6C4)
    category.contains("درمان") -> Color(0xFFE35E79)
    category.contains("آموزش") -> Color(0xFF6279D8)
    category.contains("سرمایه") -> MaterialTheme.colorScheme.primary
    category.contains("کسب") -> Color(0xFF8A6B43)
    category.contains("تفریح") -> Color(0xFF9A62D1)
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun categoryIcon(category: String, income: Boolean, transfer: Boolean): ImageVector = when {
    income -> Icons.Rounded.CheckCircle
    transfer -> Icons.Rounded.SwapHoriz
    category.contains("خوراک") -> Icons.Rounded.Fastfood
    category.contains("خرید") -> Icons.Rounded.ShoppingBag
    category.contains("حمل") -> Icons.Rounded.DirectionsCar
    category.contains("خانه") -> Icons.Rounded.HomeWork
    category.contains("قبوض") -> Icons.Rounded.Wifi
    category.contains("درمان") -> Icons.Rounded.Favorite
    category.contains("آموزش") -> Icons.Rounded.School
    category.contains("سرمایه") -> Icons.Rounded.TrendingUp
    category.contains("کسب") -> Icons.Rounded.BusinessCenter
    category.contains("تفریح") -> Icons.Rounded.Movie
    else -> Icons.Rounded.ReceiptLong
}

@Composable
internal fun FinanceEmptyState(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
