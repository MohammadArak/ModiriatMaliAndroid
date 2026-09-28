package com.personal.financemanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * Report charts. Marks follow one spec: 2dp lines, 4dp rounded data-ends with a square
 * baseline, hairline solid gridlines, 2dp surface gaps between touching fills, and text
 * in text colours (never the series colour). Time runs with the reading direction, so in
 * Persian the first day or month sits on the right.
 */

/** Categorical slots in a fixed order, validated for adjacent use in both themes. */
private val SeriesLight = listOf(0xFF2A78D6, 0xFFEB6834, 0xFF1BAF7A, 0xFFEDA100, 0xFFE87BA4)
private val SeriesDark = listOf(0xFF3987E5, 0xFFD95926, 0xFF199E70, 0xFFC98500, 0xFFD55181)

@Composable
private fun seriesColors(): List<Color> = (if (isSystemInDarkTheme()) SeriesDark else SeriesLight).map(::Color)

/** A column or bar whose data-end is rounded and whose baseline stays square. */
internal fun DrawScope.drawColumn(color: Color, left: Float, top: Float, width: Float, bottom: Float, radius: Float) {
    if (bottom - top <= 0f || width <= 0f) return
    val r = CornerRadius(minOf(radius, width / 2f, bottom - top))
    val path = Path().apply {
        addRoundRect(RoundRect(Rect(left, top, left + width, bottom), topLeft = r, topRight = r, bottomRight = CornerRadius.Zero, bottomLeft = CornerRadius.Zero))
    }
    drawPath(path, color)
}

/** 1, 2 or 5 times a power of ten at or above [value], so gridlines land on round numbers. */
internal fun niceCeiling(value: Long): Long {
    if (value <= 0L) return 1L
    val magnitude = 10.0.pow(kotlin.math.floor(kotlin.math.log10(value.toDouble())))
    val step = listOf(1.0, 2.0, 5.0, 10.0).first { it * magnitude >= value }
    return (step * magnitude).toLong()
}

/**
 * Running total of this month's spending against last month's. The line the reader
 * cares about is this month (accent); last month is context (grey). Tap or drag to read
 * any day; the readout above the chart defaults to today.
 */
@Composable
internal fun FinanceSpendingPaceChart(pace: SpendingPace?, amountsVisible: Boolean) {
    if (!amountsVisible) {
        FinancePrivateReportState("روند هزینه این ماه")
        return
    }
    val current = pace?.current.orEmpty()
    val previous = pace?.previous.orEmpty()
    if (pace == null || (current.lastOrNull() ?: 0L) == 0L && (previous.lastOrNull() ?: 0L) == 0L) {
        FinanceEmptyState("هنوز هزینه‌ای برای این ماه و ماه قبل ثبت نشده", compact = true)
        return
    }

    val accent = MaterialTheme.colorScheme.primary
    // Context line: a quiet grey that never competes with this month's accent.
    val context = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = FinanceThemeTokens.colors.elevatedCard
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val measurer = rememberTextMeasurer()
    val axisStyle = TextStyle(fontSize = 10.sp, color = muted)

    val dayCount = max(pace.daysInMonth, previous.size).coerceAtLeast(2)
    val top = niceCeiling(max(current.maxOrNull() ?: 0L, previous.maxOrNull() ?: 0L))
    val today = current.lastIndex
    var selected by remember(pace) { mutableStateOf<Int?>(null) }
    val shown = (selected ?: today).coerceIn(0, dayCount - 1)

    val thisMonth = current.getOrNull(shown)
    val lastMonth = previous.getOrNull(shown)
    Column(
        modifier = Modifier.semantics {
            contentDescription = buildString {
                append("هزینه این ماه تا امروز ${MoneyFormatter.fullToman(current.lastOrNull() ?: 0L)}")
                previous.getOrNull(today)?.let { append("؛ ماه قبل تا همین روز ${MoneyFormatter.fullToman(it)}") }
            }
        }
    ) {
        // Readout: values lead, labels follow.
        Text(
            "روز ${MoneyFormatter.toPersianDigits((shown + 1).toString())}" + if (shown == today && selected == null) " · امروز" else "",
            style = MaterialTheme.typography.labelMedium,
            color = muted
        )
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Bottom) {
            PaceReadout(thisMonth?.let(MoneyFormatter::fullToman) ?: "—", "این ماه", accent, strong = true)
            PaceReadout(lastMonth?.let(MoneyFormatter::fullToman) ?: "—", "ماه قبل", context, strong = false)
        }
        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .pointerInput(pace, rtl) {
                    fun indexAt(x: Float): Int {
                        val fraction = (x / size.width).coerceIn(0f, 1f)
                        val ltr = if (rtl) 1f - fraction else fraction
                        return (ltr * (dayCount - 1)).roundToInt()
                    }
                    detectTapGestures { selected = indexAt(it.x) }
                }
                .pointerInput(pace, rtl) {
                    detectHorizontalDragGestures { change, _ ->
                        val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        selected = ((if (rtl) 1f - fraction else fraction) * (dayCount - 1)).roundToInt()
                    }
                }
        ) {
            val axisBand = 20.dp.toPx()
            val plotTop = 6.dp.toPx()
            val plotBottom = size.height - axisBand
            val labelGutter = 44.dp.toPx()
            val plotStart = labelGutter
            val plotEnd = size.width - 6.dp.toPx()
            fun x(day: Int): Float {
                val ltr = plotStart + (plotEnd - plotStart) * day / (dayCount - 1).toFloat()
                return if (rtl) size.width - ltr else ltr
            }
            fun y(value: Long): Float = plotBottom - (plotBottom - plotTop) * (value.toFloat() / top.toFloat())

            // Hairline grid at 0, half and top, labelled on the far side from day 1.
            listOf(0L, top / 2, top).forEach { level ->
                val gy = y(level)
                drawLine(grid, Offset(if (rtl) 0f else plotStart, gy), Offset(if (rtl) size.width - plotStart else size.width, gy), strokeWidth = 1f)
                val label = measurer.measure(if (level == 0L) "۰" else MoneyFormatter.compactToman(level), axisStyle)
                val lx = if (rtl) size.width - plotStart + 4.dp.toPx() else 0f
                drawText(label, topLeft = Offset(lx, gy - label.size.height / 2f))
            }
            // Day ticks: first, middle, last.
            listOf(0, dayCount / 2, dayCount - 1).forEach { day ->
                val label = measurer.measure(MoneyFormatter.toPersianDigits((day + 1).toString()), axisStyle)
                drawText(label, topLeft = Offset(x(day) - label.size.width / 2f, plotBottom + 4.dp.toPx()))
            }

            fun linePath(values: List<Long>) = Path().apply {
                values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
            }
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (previous.size >= 2) drawPath(linePath(previous), context, style = stroke)
            if (current.isNotEmpty()) {
                if (current.size >= 2) {
                    val area = linePath(current).apply {
                        lineTo(x(current.lastIndex), plotBottom)
                        lineTo(x(0), plotBottom)
                        close()
                    }
                    drawPath(area, accent.copy(alpha = 0.10f))
                    drawPath(linePath(current), accent, style = stroke)
                }
                // End marker with a surface ring.
                val end = Offset(x(current.lastIndex), y(current.last()))
                drawCircle(surface, radius = 6.dp.toPx(), center = end)
                drawCircle(accent, radius = 4.dp.toPx(), center = end)
            }

            selected?.let { day ->
                drawLine(muted.copy(alpha = 0.6f), Offset(x(day), plotTop), Offset(x(day), plotBottom), strokeWidth = 1f)
                listOfNotNull(
                    current.getOrNull(day)?.let { it to accent },
                    previous.getOrNull(day)?.let { it to context }
                ).forEach { (value, color) ->
                    val c = Offset(x(day), y(value))
                    drawCircle(surface, radius = 6.dp.toPx(), center = c)
                    drawCircle(color, radius = 4.dp.toPx(), center = c)
                }
            }
        }
    }
}

@Composable
private fun PaceReadout(value: String, label: String, key: Color, strong: Boolean) {
    Column {
        Text(
            value,
            style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (strong) FontWeight.ExtraBold else FontWeight.SemiBold
        )
        LineKey(key, label)
    }
}

@Composable
private fun LineKey(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(2.dp).background(color, RoundedCornerShape(1.dp)))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * This month's spending as one bar split by category: the five largest in fixed colour
 * slots, the rest folded into grey. The legend below names every segment with its share,
 * so identity never rests on colour alone; a legend row opens that category.
 */
@Composable
internal fun FinanceCategoryShareBar(
    categories: List<CategorySlice>,
    amountsVisible: Boolean,
    onCategoryClick: (CategorySlice) -> Unit
) {
    val slices = categories.filter { it.amountToman > 0L }
    if (slices.isEmpty()) return
    val total = slices.sumOf { it.amountToman }.coerceAtLeast(1L)
    val colors = seriesColors()
    val leading = slices.take(colors.size)
    val restAmount = slices.drop(colors.size).sumOf { it.amountToman }
    val rest = MaterialTheme.colorScheme.outline
    data class Segment(val label: String, val amount: Long, val color: Color, val slice: CategorySlice?)
    val segments = leading.mapIndexed { i, slice -> Segment(slice.name, slice.amountToman, colors[i], slice) } +
        if (restAmount > 0L) listOf(Segment("بقیه دسته‌ها", restAmount, rest, null)) else emptyList()

    Column(
        modifier = Modifier.semantics {
            contentDescription = segments.joinToString(prefix = "سهم دسته‌ها از هزینه. ", separator = "، ") {
                "${it.label} ${MoneyFormatter.percent(it.amount * 100.0 / total)}"
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(4.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            segments.forEach { segment ->
                Box(
                    Modifier
                        .weight(max(segment.amount.toFloat() / total, 0.006f))
                        .fillMaxHeight()
                        .background(segment.color)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        segments.forEach { segment ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = segment.slice != null) { segment.slice?.let(onCategoryClick) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).background(segment.color, RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(8.dp))
                Text(segment.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (amountsVisible) {
                    Text(
                        MoneyFormatter.compactToman(segment.amount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    MoneyFormatter.percent(segment.amount * 100.0 / total),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Largest payees this month as single-hue bars, value at the tip. */
@Composable
internal fun FinanceTopPayeesChart(payees: List<PayeeTotal>, amountsVisible: Boolean) {
    if (!amountsVisible) {
        FinancePrivateReportState("بیشترین پرداخت‌ها")
        return
    }
    if (payees.isEmpty()) {
        FinanceEmptyState("هنوز پرداختی با نام پذیرنده ثبت نشده", compact = true)
        return
    }
    val bar = MaterialTheme.colorScheme.primary
    val maxAmount = payees.maxOf { it.amountToman }.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        payees.forEach { payee ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        MoneyFormatter.toPersianDigits(payee.name),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${MoneyFormatter.toPersianDigits(payee.count.toString())} بار",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The longest bar keeps a quarter of the row free for its value at the tip.
                    val fraction = (payee.amountToman.toFloat() / maxAmount).coerceIn(0.02f, 1f) * 0.75f
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(12.dp)
                            .background(bar, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        MoneyFormatter.compactToman(payee.amountToman),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
