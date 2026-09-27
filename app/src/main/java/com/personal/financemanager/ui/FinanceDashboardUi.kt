package com.personal.financemanager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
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
    "اقساط و بدهی",
    "انتقال",
    "سایر"
)

@Composable
internal fun FinanceHeader(
    title: String,
    subtitle: String,
    actionIcon: ImageVector? = null,
    actionContentDescription: String? = null,
    onAction: (() -> Unit)? = null
) {
    val pageIcon = when {
        title.contains("تراکنش") || title.contains("بررسی") -> Icons.Rounded.ReceiptLong
        title.contains("گزارش") -> Icons.Rounded.Analytics
        title.contains("تنظیم") -> Icons.Rounded.Settings
        title.contains("هدف") || title.contains("دارایی") || title.contains("کیف پول") -> Icons.Rounded.AccountBalanceWallet
        else -> Icons.Rounded.Home
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(FinanceSpacing.sm))
        if (actionIcon != null && onAction != null) {
            IconButton(
                modifier = Modifier.size(FinanceSizes.iconButton),
                onClick = onAction
            ) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionContentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Surface(
                modifier = Modifier.size(FinanceSizes.iconButton),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = pageIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(23.dp)
                    )
                }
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
            modifier = Modifier.fillMaxWidth().height(FinanceSizes.progressHeight),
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
internal fun FinanceSection(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.sectionHorizontal, vertical = FinanceSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(FinanceSpacing.xs))
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(FinanceSpacing.xxs))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
internal fun FinancePanel(content: @Composable () -> Unit) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(FinanceSpacing.lg)
    ) {
        content()
    }
}

@Composable
internal fun FinanceSevenDayChart(
    days: List<DayPoint>,
    amountsVisible: Boolean = true
) {
    if (!amountsVisible) {
        FinancePrivateReportState("نمودار هفت روز اخیر")
        return
    }
    val expenseColor = FinanceThemeTokens.colors.expense
    val incomeColor = FinanceThemeTokens.colors.income
    val maxValue = max(1L, days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L)

    val chartDescription = buildString {
        append("نمودار هفت روز اخیر. ")
        days.forEach { day ->
            append(day.label).append(": هزینه ")
                .append(MoneyFormatter.fullToman(day.expenseToman))
                .append(" و درآمد ")
                .append(MoneyFormatter.fullToman(day.incomeToman)).append(". ")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(188.dp)
            .semantics { contentDescription = chartDescription }
    ) {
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

    // Ranked slices use one navy ramp (largest = darkest); "other" stays neutral.
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        Color(0xFF515B90),
        Color(0xFF6974AB),
        Color(0xFF838EC6),
        Color(0xFFB9C3FF),
        MaterialTheme.colorScheme.outlineVariant
    )

    val chartDescription = displayedCategories.joinToString(
        prefix = "ترکیب هزینه‌ها. ",
        separator = "، "
    ) { category ->
        "${category.name} ${MoneyFormatter.percent(category.amountToman.toDouble() / total * 100)}"
    }

    Column(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = chartDescription },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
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
        Spacer(Modifier.height(16.dp))
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
internal fun FinanceInsights(
    items: List<FinanceInsight>,
    amountsVisible: Boolean = true
) {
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
                        Text(
                            if (amountsVisible) insight.body else "جزئیات مالی این پیشنهاد مخفی است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = foreground.copy(alpha = 0.84f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceTransactionRow(
    tx: TransactionEntity,
    modifier: Modifier = Modifier,
    amountsVisible: Boolean = true,
    embedded: Boolean = false
) {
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

    val visibleAmount = when {
        income -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, MoneyFormatter.display(tx.amount, tx.amountUnit))
        transfer -> MoneyFormatter.display(tx.amount, tx.amountUnit)
        else -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, MoneyFormatter.display(tx.amount, tx.amountUnit))
    }
    val amountText = if (amountsVisible) visibleAmount else MoneyFormatter.maskedToman()
    val amountDescription = if (amountsVisible) {
        when {
            income -> "واریز ${MoneyFormatter.display(tx.amount, tx.amountUnit)}"
            transfer -> "انتقال ${MoneyFormatter.display(tx.amount, tx.amountUnit)}"
            else -> "برداشت ${MoneyFormatter.display(tx.amount, tx.amountUnit)}"
        }
    } else {
        "مبلغ مخفی"
    }
    val outerPadding = if (embedded) Modifier else Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(outerPadding)
            .semantics {
                contentDescription = "${tx.merchantName ?: tx.note ?: tx.bankName ?: "تراکنش"}، $amountDescription، $category"
            },
        shape = if (embedded) RoundedCornerShape(0.dp) else MaterialTheme.shapes.medium,
        color = if (embedded) Color.Transparent else FinanceThemeTokens.colors.elevatedCard,
        border = if (embedded) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (embedded) FinanceSpacing.sm else 13.dp,
                vertical = FinanceSpacing.sm
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                        if (!tx.splits.isNullOrBlank() && !transfer) append(" +تقسیم")
                        tx.bankName?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                        append(" · ").append(PersianDateFormatter.timeLabel(tx.transactionAt))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                com.personal.financemanager.data.TransactionTags.parse(tx.tags).takeIf { it.isNotEmpty() }?.let { tags ->
                    Text(
                        tags.joinToString("  ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (tx.status == "PENDING") {
                    Text(
                        "منتظر تأیید",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = FinanceThemeTokens.colors.onWarningContainer
                    )
                }
            }
            Column(
                modifier = Modifier.widthIn(max = 146.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = amountText,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        income -> semantic.income
                        transfer -> semantic.transfer
                        else -> semantic.expense
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun categoryTint(category: String): Color {
    // Category hues are harmonized toward the navy seed (Material Color Utilities) so
    // they read as one family; the dark theme uses the lighter tone of the same hue.
    val dark = isSystemInDarkTheme()
    fun tone(light: Long, darkTone: Long) = Color(if (dark) darkTone else light)
    return when {
        category.contains("خوراک") -> tone(0xFFAF2F20, 0xFFFFB4A7)
        category.contains("خرید") -> tone(0xFFB60075, 0xFFFFAFD1)
        category.contains("حمل") -> tone(0xFF285FA2, 0xFFA7C8FF)
        category.contains("خانه") -> tone(0xFF7344B7, 0xFFD7BAFF)
        category.contains("قبوض") -> tone(0xFF006A66, 0xFF61D9D2)
        category.contains("درمان") -> tone(0xFFB12746, 0xFFFFB2B9)
        category.contains("آموزش") -> tone(0xFF394377, 0xFFB9C3FF)
        category.contains("سرمایه") -> tone(0xFF006C4F, 0xFF55DDAD)
        category.contains("کسب") -> tone(0xFF7F5600, 0xFFFCBB49)
        category.contains("تفریح") -> tone(0xFF755B00, 0xFFECC246)
        category.contains("اقساط") -> tone(0xFF4F6354, 0xFFB6CCB9)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

internal fun categoryIcon(category: String, income: Boolean, transfer: Boolean): ImageVector = when {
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
    category.contains("اقساط") -> Icons.Rounded.Payments
    else -> Icons.Rounded.ReceiptLong
}

@Composable
internal fun FinanceEmptyState(
    title: String,
    description: String? = null,
    icon: ImageVector = Icons.Rounded.ReceiptLong,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    compact: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = FinanceSpacing.xl,
                vertical = if (compact) FinanceSpacing.lg else FinanceSpacing.xxl
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        FinanceIconTile(
            icon = icon,
            contentDescription = null,
            tone = FinanceTone.NEUTRAL
        )
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(FinanceSpacing.xxs))
            FilledTonalButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
