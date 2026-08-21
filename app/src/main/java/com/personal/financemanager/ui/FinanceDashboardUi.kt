package com.personal.financemanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.data.TransactionEntity
import kotlin.math.abs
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
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Surface(
            modifier = Modifier.size(48.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun FinanceHomeScreen(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    pendingCount: Int,
    onReview: () -> Unit,
    onOpenAnalytics: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { FinanceHeader("مدیریت مالی", "یک نگاه سریع به وضعیت پولت") }
        item {
            FinanceHero(snapshot)
            Spacer(Modifier.height(12.dp))
        }
        if (pendingCount > 0) {
            item {
                FinancePendingCard(pendingCount, onReview)
                Spacer(Modifier.height(14.dp))
            }
        }
        if (snapshot.budgets.isNotEmpty()) {
            item {
                FinanceSection("بودجه‌های مهم", "این ماه")
                FinanceBudgetMiniOverview(snapshot.budgets.take(2), onOpenAnalytics)
                Spacer(Modifier.height(16.dp))
            }
        }
        item {
            FinanceSection("روند ۷ روز اخیر", "هزینه و درآمد")
            FinancePanel { FinanceSevenDayChart(snapshot.days) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            FinanceSection("ترکیب هزینه‌ها", "این ماه")
            FinancePanel { FinanceCategoryChart(snapshot.categories) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            FinanceSection("پیشنهادها", "بر اساس رفتار مالی واقعی")
            FinanceInsights(snapshot.insights)
            Spacer(Modifier.height(16.dp))
        }
        item { FinanceSection("آخرین تراکنش‌ها", "") }
        items(transactions.take(5), key = { it.id }) { tx ->
            FinanceTransactionRow(tx)
        }
    }
}

@Composable
private fun FinanceHero(snapshot: FinanceSnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = "خالص این ماه",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
            )
            Text(
                text = (if (snapshot.netToman >= 0) "+ " else "− ") +
                    MoneyFormatter.compactToman(abs(snapshot.netToman)) + " تومان",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FinanceHeroMetric("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                FinanceHeroMetric("هزینه", snapshot.expenseToman, Modifier.weight(1f))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پس‌انداز",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                    Text(
                        text = MoneyFormatter.percent(snapshot.savingsRate),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FinanceHeroMetric(label: String, amount: Long, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
            fontSize = 10.sp
        )
        Text(
            text = MoneyFormatter.compactToman(amount),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FinancePendingCard(count: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${MoneyFormatter.toPersianDigits(count.toString())} تراکنش نیازمند بررسی",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "پیشنهاد هوشمند را تأیید یا اصلاح کن",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun FinanceBudgetMiniOverview(items: List<BudgetProgress>, onOpen: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(17.dp)) {
            items.forEachIndexed { index, budget ->
                FinanceBudgetProgressRow(budget)
                if (index < items.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "مدیریت همه بودجه‌ها",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
internal fun FinanceBudgetProgressRow(budget: BudgetProgress) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(budget.category, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Text(
                MoneyFormatter.percent(budget.ratio * 100),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (budget.ratio >= 0.85) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { budget.ratio.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth().height(7.dp),
            color = if (budget.ratio >= 1.0) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Spacer(Modifier.height(5.dp))
        Text(
            "${MoneyFormatter.fullToman(budget.spentToman)} از ${MoneyFormatter.fullToman(budget.limitToman)}",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FinanceSection(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 7.dp)
    ) {
        Text(text = title, fontWeight = FontWeight.ExtraBold)
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                fontSize = 10.sp,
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(modifier = Modifier.padding(20.dp)) { content() }
    }
}

@Composable
internal fun FinanceSevenDayChart(days: List<DayPoint>) {
    val expenseColor = MaterialTheme.colorScheme.primary
    val incomeColor = MaterialTheme.colorScheme.primaryContainer
    val maxValue = max(1L, days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L)

    Column(modifier = Modifier.fillMaxWidth().height(190.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            val groupWidth = size.width / max(1, days.size)
            val maxHeight = size.height - 8.dp.toPx()
            days.forEachIndexed { index, day ->
                val center = groupWidth * index + groupWidth / 2
                val barWidth = minOf(12.dp.toPx(), groupWidth * 0.2f)
                val expenseHeight = day.expenseToman.toFloat() / maxValue * maxHeight
                val incomeHeight = day.incomeToman.toFloat() / maxValue * maxHeight

                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(center - barWidth - 2.dp.toPx(), size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(center + 2.dp.toPx(), size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            days.forEach { day ->
                Text(
                    text = day.label,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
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
        Text(text = text, fontSize = 10.sp)
    }
}

@Composable
internal fun FinanceCategoryChart(categories: List<CategorySlice>) {
    if (categories.isEmpty()) {
        FinanceEmptyState("هنوز داده کافی نداریم")
        return
    }

    val total = categories.sumOf { it.amountToman }.coerceAtLeast(1)
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        Color(0xFF46B996),
        Color(0xFF81CDB4),
        Color(0xFFB7DFD2),
        Color(0xFF607D74),
        Color(0xFFA7B8B2)
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var start = -90f
                categories.take(6).forEachIndexed { index, category ->
                    val sweep = category.amountToman.toFloat() / total * 360f
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(16.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("کل", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    MoneyFormatter.compactToman(total),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.width(17.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.take(5).forEachIndexed { index, category ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(colors[index % colors.size], CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = category.name,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = MoneyFormatter.percent(category.amountToman.toDouble() / total * 100),
                        fontSize = 10.sp,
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
            val background = when (insight.tone) {
                InsightTone.GOOD -> Color(0xFFE0F5EC)
                InsightTone.WARNING -> Color(0xFFFFF0DC)
                InsightTone.INFO -> MaterialTheme.colorScheme.surfaceVariant
            }
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = background
            ) {
                Row(modifier = Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text(insight.title, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(
                            insight.body,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceTransactionRow(tx: TransactionEntity, modifier: Modifier = Modifier) {
    val income = tx.type == "INCOME"
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = if (income) Color(0xFFE0F5EC) else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (income) Icons.Rounded.CheckCircle else Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = if (income) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tx.merchantName ?: tx.note ?: tx.suggestedReason ?: tx.bankName ?: "تراکنش",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tx.category ?: tx.suggestedCategory
                    ?: if (tx.status == "PENDING") "نیازمند بررسی" else "بدون دسته",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = (if (income) "+ " else "− ") + MoneyFormatter.display(tx.amount, tx.amountUnit),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = if (income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun FinanceEmptyState(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
    }
}
