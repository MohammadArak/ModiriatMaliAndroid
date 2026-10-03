@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.personal.financemanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlin.math.abs
import kotlin.math.max

internal fun financeAmountText(
    amountToman: Long,
    amountsVisible: Boolean,
    compact: Boolean = false
): String = when {
    !amountsVisible -> MoneyFormatter.maskedToman()
    compact -> MoneyFormatter.compactToman(amountToman) + " تومان"
    else -> MoneyFormatter.fullToman(amountToman)
}

@Composable
internal fun FinanceMonthComparisonHero(
    comparison: MonthComparison,
    amountsVisible: Boolean
) {
    val semantic = FinanceThemeTokens.colors
    val pace = comparison.expensePaceChangePercent
    val paceTone = when {
        pace == null -> FinanceTone.NEUTRAL
        pace > 10.0 -> FinanceTone.ERROR
        pace < -10.0 -> FinanceTone.SUCCESS
        else -> FinanceTone.INFO
    }
    val paceText = when {
        pace == null -> "سابقه کافی نداریم"
        pace > 0.0 -> "${MoneyFormatter.percent(abs(pace))} سریع‌تر از ماه قبل"
        pace < 0.0 -> "${MoneyFormatter.percent(abs(pace))} کمتر از ماه قبل"
        else -> "هم‌سطح ماه قبل"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(19.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FinanceIconTile(
                    icon = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tone = FinanceTone.PRIMARY
                )
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        comparison.current.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "هزینه ثبت‌شده تا امروز",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(Modifier.height(17.dp))
            Text(
                financeAmountText(comparison.current.expenseToman, amountsVisible),
                modifier = Modifier.fillMaxWidth().testTag("report-current-expense"),
                style = if (LocalDensity.current.fontScale > 1.25f) MaterialTheme.typography.headlineSmall
                    else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = semantic.expense
            )
            Spacer(Modifier.height(12.dp))
            FinanceStatusPill(
                text = if (amountsVisible) paceText else "مقایسه مبلغ‌ها مخفی است",
                icon = when {
                    !amountsVisible -> Icons.Rounded.VisibilityOff
                    pace != null && pace > 0.0 -> Icons.Rounded.ArrowUpward
                    pace != null && pace < 0.0 -> Icons.Rounded.ArrowDownward
                    else -> Icons.Rounded.Remove
                },
                tone = if (amountsVisible) paceTone else FinanceTone.NEUTRAL
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnalyticsHeroFact(
                    title = "تراکنش این ماه",
                    value = MoneyFormatter.toPersianDigits(comparison.current.transactionCount.toString()),
                    modifier = Modifier.weight(1f)
                )
                AnalyticsHeroFact(
                    title = "نرخ پس‌انداز",
                    value = if (amountsVisible) MoneyFormatter.percent(comparison.current.savingsRate) else "••••",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AnalyticsHeroFact(title: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
internal fun FinanceMetricComparisonGrid(
    comparison: MonthComparison,
    amountsVisible: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        val compact = maxWidth < 390.dp
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                MetricComparisonCard("درآمد", comparison.income, true, amountsVisible, Modifier.fillMaxWidth())
                MetricComparisonCard("هزینه", comparison.expense, false, amountsVisible, Modifier.fillMaxWidth())
                MetricComparisonCard("خالص", comparison.net, true, amountsVisible, Modifier.fillMaxWidth())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    MetricComparisonCard("درآمد", comparison.income, true, amountsVisible, Modifier.weight(1f))
                    MetricComparisonCard("هزینه", comparison.expense, false, amountsVisible, Modifier.weight(1f))
                }
                MetricComparisonCard("خالص جریان مالی", comparison.net, true, amountsVisible, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun MetricComparisonCard(
    title: String,
    metric: MetricDelta,
    increaseIsGood: Boolean,
    amountsVisible: Boolean,
    modifier: Modifier
) {
    val delta = metric.deltaToman
    val isGood = if (increaseIsGood) delta >= 0L else delta <= 0L
    val tone = when {
        delta == 0L -> FinanceTone.NEUTRAL
        isGood -> FinanceTone.SUCCESS
        else -> FinanceTone.ERROR
    }
    val deltaText = when {
        !amountsVisible -> "مقایسه مخفی"
        metric.changePercent == null -> "داده جدید"
        delta > 0L -> "${MoneyFormatter.percent(abs(metric.changePercent))} افزایش"
        delta < 0L -> "${MoneyFormatter.percent(abs(metric.changePercent))} کاهش"
        else -> "بدون تغییر"
    }

    FinanceCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FinanceStatusPill(
                text = deltaText,
                icon = when {
                    !amountsVisible -> Icons.Rounded.VisibilityOff
                    delta > 0L -> Icons.Rounded.KeyboardArrowUp
                    delta < 0L -> Icons.Rounded.KeyboardArrowDown
                    else -> Icons.Rounded.Remove
                },
                tone = if (amountsVisible) tone else FinanceTone.NEUTRAL
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            financeAmountText(metric.currentToman, amountsVisible),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            if (amountsVisible) "ماه قبل: ${MoneyFormatter.fullToman(metric.previousToman)}" else "ماه قبل: مبلغ مخفی",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun FinanceMonthlyTrendChart(
    points: List<MonthlyTrendPoint>,
    amountsVisible: Boolean
) {
    if (!amountsVisible) {
        FinancePrivateReportState("نمودار شش‌ماهه")
        return
    }
    if (points.isEmpty() || points.all { it.incomeToman == 0L && it.expenseToman == 0L }) {
        FinanceEmptyState("برای نمایش روند شش‌ماهه داده کافی نداریم", compact = true)
        return
    }

    val incomeColor = FinanceThemeTokens.colors.income
    val expenseColor = FinanceThemeTokens.colors.expense
    val baseline = MaterialTheme.colorScheme.outlineVariant
    val maxValue = max(
        1L,
        points.maxOfOrNull { max(it.incomeToman, it.expenseToman) } ?: 1L
    )
    val description = points.joinToString(prefix = "روند شش‌ماهه. ", separator = "، ") {
        "${it.label}: درآمد ${MoneyFormatter.fullToman(it.incomeToman)} و هزینه ${MoneyFormatter.fullToman(it.expenseToman)}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            // Each month's pair sits under its label: the label row follows the reading
            // direction, so the drawing mirrors in RTL too.
            val rtl = layoutDirection == LayoutDirection.Rtl
            val groupWidth = size.width / points.size.coerceAtLeast(1)
            val maxHeight = size.height - 12.dp.toPx()
            val gap = 2.dp.toPx()
            drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)
            points.forEachIndexed { index, point ->
                val slot = if (rtl) points.size - 1 - index else index
                val center = groupWidth * slot + groupWidth / 2f
                val barWidth = minOf(13.dp.toPx(), groupWidth * 0.23f)
                val incomeHeight = point.incomeToman.toFloat() / maxValue.toFloat() * maxHeight
                val expenseHeight = point.expenseToman.toFloat() / maxValue.toFloat() * maxHeight
                val alpha = if (point.isCurrent) 1f else 0.66f
                // Income on the leading side of the pair, expense on the trailing side.
                val incomeLeft = if (rtl) center + gap / 2f else center - barWidth - gap / 2f
                val expenseLeft = if (rtl) center - barWidth - gap / 2f else center + gap / 2f
                drawColumn(incomeColor.copy(alpha = alpha), incomeLeft, size.height - incomeHeight, barWidth, size.height, 4.dp.toPx())
                drawColumn(expenseColor.copy(alpha = alpha), expenseLeft, size.height - expenseHeight, barWidth, size.height, 4.dp.toPx())
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { point ->
                // Equal-width cells keep every label centred under its pair of columns.
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        point.label.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (point.isCurrent) FontWeight.Black else FontWeight.Normal,
                        color = if (point.isCurrent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ReportLegend(incomeColor, "درآمد")
            ReportLegend(expenseColor, "هزینه")
        }
    }
}

@Composable
private fun ReportLegend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun FinanceCategoryPerformanceList(
    categories: List<CategorySlice>,
    amountsVisible: Boolean,
    onCategoryClick: (CategorySlice) -> Unit
) {
    if (categories.isEmpty()) {
        FinancePanel {
            FinanceEmptyState(
                title = "هنوز هزینه دسته‌بندی‌شده‌ای نداریم",
                description = "پس از تأیید چند تراکنش، سهم دسته‌ها و تغییر نسبت به ماه قبل نمایش داده می‌شود.",
                icon = Icons.Rounded.PieChart,
                compact = true
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.take(10).forEach { category ->
            CategoryPerformanceCard(category, amountsVisible, onCategoryClick)
        }
    }
}

@Composable
private fun CategoryPerformanceCard(
    category: CategorySlice,
    amountsVisible: Boolean,
    onClick: (CategorySlice) -> Unit
) {
    val tint = categoryTint(category.name)
    val change = category.changePercent
    val changeTone = when {
        change == null -> FinanceTone.INFO
        change > 10.0 -> FinanceTone.ERROR
        change < -10.0 -> FinanceTone.SUCCESS
        else -> FinanceTone.NEUTRAL
    }
    val changeText = when {
        !amountsVisible -> "مخفی"
        change == null && category.amountToman > 0L -> "جدید"
        change != null && change > 0.0 -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, MoneyFormatter.percent(change))
        change != null && change < 0.0 -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, MoneyFormatter.percent(abs(change)))
        else -> "بدون تغییر"
    }

    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        onClick = { onClick(category) }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(15.dp),
                color = tint.copy(alpha = 0.11f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(category.name, income = false, transfer = false),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(category.name, fontWeight = FontWeight.ExtraBold)
                Text(
                    "${MoneyFormatter.toPersianDigits(category.transactionCount.toString())} تراکنش · میانگین ${if (amountsVisible) MoneyFormatter.compactToman(category.averageAmountToman) else "••••"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 140.dp)) {
                Text(
                    financeAmountText(category.amountToman, amountsVisible, compact = true),
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FinanceStatusPill(
                    text = changeText,
                    icon = when {
                        !amountsVisible -> Icons.Rounded.VisibilityOff
                        change != null && change > 0.0 -> Icons.Rounded.KeyboardArrowUp
                        change != null && change < 0.0 -> Icons.Rounded.KeyboardArrowDown
                        else -> Icons.Rounded.Remove
                    },
                    tone = if (amountsVisible) changeTone else FinanceTone.NEUTRAL
                )
            }
        }
        if (amountsVisible) {
            Spacer(Modifier.height(11.dp))
            LinearProgressIndicator(
                progress = { (category.sharePercent / 100.0).coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = tint,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "${MoneyFormatter.percent(category.sharePercent)} از کل هزینه این ماه",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun FinanceCategoryDetailSheet(
    category: CategorySlice,
    transactions: List<TransactionEntity>,
    comparison: MonthComparison,
    budget: BudgetProgress?,
    amountsVisible: Boolean,
    onDismiss: () -> Unit,
    onOpenTransaction: (TransactionEntity) -> Unit
) {
    val rows = transactions
        .asSequence()
        .filter { it.deletedAt == null && !it.source.startsWith("DEMO") }
        .filter { it.type == "EXPENSE" }
        .filter { it.transactionAt in comparison.current.startAt until comparison.current.endAt }
        .filter {
            val effective = it.category?.takeIf(String::isNotBlank)
                ?: it.suggestedCategory?.takeIf(String::isNotBlank)
                ?: "بدون دسته"
            effective == category.name
        }
        .sortedByDescending { it.transactionAt }
        .toList()
    val topMerchant = rows
        .groupBy { it.merchantName ?: it.counterpartyHint ?: it.note ?: it.bankName ?: "بدون عنوان" }
        .mapValues { (_, items) -> items.sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) } }
        .maxByOrNull { it.value }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FinanceIconTile(
                        icon = categoryIcon(category.name, income = false, transfer = false),
                        contentDescription = null,
                        tone = FinanceTone.PRIMARY
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(category.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                        Text(
                            "جزئیات ${comparison.current.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            item {
                BoxWithConstraints(modifier = Modifier.padding(horizontal = 16.dp)) {
                    if (maxWidth < 390.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryDetailMetric("هزینه این ماه", category.amountToman, amountsVisible, Modifier.fillMaxWidth())
                            CategoryDetailMetric("ماه قبل", category.previousAmountToman, amountsVisible, Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryDetailMetric("هزینه این ماه", category.amountToman, amountsVisible, Modifier.weight(1f))
                            CategoryDetailMetric("ماه قبل", category.previousAmountToman, amountsVisible, Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            item {
                FinanceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    CategoryDetailLine(
                        "سهم از کل هزینه",
                        if (amountsVisible) MoneyFormatter.percent(category.sharePercent) else "••••"
                    )
                    CategoryDetailLine(
                        "میانگین هر تراکنش",
                        financeAmountText(category.averageAmountToman, amountsVisible)
                    )
                    CategoryDetailLine(
                        "بیشترین مقصد هزینه",
                        topMerchant?.key ?: "داده کافی نیست"
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            budget?.let { progress ->
                item {
                    FinanceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        containerColor = when (progress.health) {
                            BudgetHealth.ON_TRACK -> FinanceThemeTokens.colors.successContainer
                            BudgetHealth.WATCH -> FinanceThemeTokens.colors.warningContainer
                            BudgetHealth.EXCEEDED -> MaterialTheme.colorScheme.errorContainer
                        }
                    ) {
                        Text("وضعیت بودجه", fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (amountsVisible) {
                                "${MoneyFormatter.fullToman(progress.spentToman)} از سقف ${MoneyFormatter.fullToman(progress.limitToman)} مصرف شده است."
                            } else {
                                "مبلغ بودجه مخفی است."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (amountsVisible) {
                            Spacer(Modifier.height(9.dp))
                            LinearProgressIndicator(
                                progress = { progress.ratio.coerceIn(0.0, 1.0).toFloat() },
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            item {
                FinanceSection(
                    title = "تراکنش‌های این دسته",
                    subtitle = "${MoneyFormatter.toPersianDigits(rows.size.toString())} مورد در ماه جاری"
                )
            }

            if (rows.isEmpty()) {
                item {
                    FinanceEmptyState(
                        title = "تراکنشی پیدا نشد",
                        icon = Icons.Rounded.ReceiptLong,
                        compact = true
                    )
                }
            } else {
                items(rows.take(20), key = { it.id }) { transaction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTransaction(transaction) }
                    ) {
                        FinanceTransactionRow(
                            tx = transaction,
                            amountsVisible = amountsVisible,
                            embedded = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDetailMetric(
    title: String,
    amount: Long,
    amountsVisible: Boolean,
    modifier: Modifier
) {
    FinanceCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(5.dp))
        Text(
            financeAmountText(amount, amountsVisible),
            fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryDetailLine(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            modifier = Modifier.widthIn(max = 190.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
}

@Composable
internal fun FinancePrivateReportState(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 132.dp)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.VisibilityOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text("$title مخفی است", fontWeight = FontWeight.ExtraBold)
        Text(
            "برای دیدن مبلغ‌ها و الگوی نمودار، نمایش مبلغ را از بالای صفحه فعال کن.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
