package com.personal.financemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlin.math.abs

@Composable
internal fun FinanceForecastCard(
    forecast: ForecastSummary,
    amountsVisible: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(9.dp).size(20.dp)
                    )
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("پیش‌بینی پایان ماه", fontWeight = FontWeight.Black)
                    Text(
                        "بر اساس ریتم خرج، سابقه ماه‌ها و پرداخت‌های تکرارشونده",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FinanceStatusPill(
                    text = "اطمینان ${MoneyFormatter.percent(forecast.confidence * 100)}",
                    icon = Icons.Rounded.AutoGraph,
                    tone = when {
                        forecast.confidence >= 0.75 -> FinanceTone.SUCCESS
                        forecast.confidence >= 0.55 -> FinanceTone.INFO
                        else -> FinanceTone.WARNING
                    }
                )
            }

            Spacer(Modifier.height(17.dp))
            Text(
                financeAmountText(forecast.projectedMonthExpenseToman, amountsVisible),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "برآورد کل هزینه این ماه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (amountsVisible) {
                Spacer(Modifier.height(7.dp))
                Text(
                    "بازه محتمل: ${MoneyFormatter.fullToman(forecast.lowEstimateToman)} تا ${MoneyFormatter.fullToman(forecast.highEstimateToman)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(14.dp))
            ForecastPaceStatus(forecast, amountsVisible)
            Spacer(Modifier.height(12.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 390.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ForecastMetric(
                            title = "خرج تا الآن",
                            value = financeAmountText(forecast.spentSoFarToman, amountsVisible, compact = true),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForecastMetric(
                            title = "احتمالاً باقی‌مانده",
                            value = financeAmountText(forecast.remainingProjectedToman, amountsVisible, compact = true),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForecastMetric(
                            title = "خالص احتمالی با درآمد ثبت‌شده",
                            value = financeAmountText(forecast.projectedMonthNetToman, amountsVisible, compact = true),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ForecastMetric(
                                title = "خرج تا الآن",
                                value = financeAmountText(forecast.spentSoFarToman, amountsVisible, compact = true),
                                modifier = Modifier.weight(1f)
                            )
                            ForecastMetric(
                                title = "احتمالاً باقی‌مانده",
                                value = financeAmountText(forecast.remainingProjectedToman, amountsVisible, compact = true),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ForecastMetric(
                            title = "خالص احتمالی با درآمد ثبت‌شده",
                            value = financeAmountText(forecast.projectedMonthNetToman, amountsVisible, compact = true),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ForecastMetric(
                    title = "پرداخت تکراری پیشِ‌رو",
                    value = financeAmountText(forecast.expectedRecurringToman, amountsVisible, compact = true),
                    modifier = Modifier.weight(1f)
                )
                ForecastMetric(
                    title = "میانگین روزانه",
                    value = financeAmountText(forecast.dailyAverageExpenseToman, amountsVisible, compact = true),
                    modifier = Modifier.weight(1f)
                )
            }

            if (forecast.projectedBudgetOverrunToman > 0L) {
                Spacer(Modifier.height(11.dp))
                FinanceStatusPill(
                    text = if (amountsVisible) {
                        "احتمال عبور ${MoneyFormatter.fullToman(forecast.projectedBudgetOverrunToman)} از بودجه‌ها"
                    } else {
                        "احتمال عبور از بعضی بودجه‌ها"
                    },
                    icon = Icons.Rounded.ReportProblem,
                    tone = FinanceTone.ERROR
                )
            }

            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = {
                    if (forecast.daysInMonth <= 0) 0f
                    else (forecast.daysElapsed.toFloat() / forecast.daysInMonth.toFloat()).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth().height(7.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "روز ${MoneyFormatter.toPersianDigits(forecast.daysElapsed.toString())} از ${MoneyFormatter.toPersianDigits(forecast.daysInMonth.toString())} · ${MoneyFormatter.toPersianDigits(forecast.daysRemaining.toString())} روز باقی مانده",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ForecastPaceStatus(
    forecast: ForecastSummary,
    amountsVisible: Boolean
) {
    val pace = forecast.paceChangePercent
    val text = when {
        !amountsVisible -> "مقایسه سرعت خرج مخفی است"
        pace == null -> "برای مقایسه با ماه قبل داده کافی نیست"
        pace > 0.0 -> "تا همین روز ${MoneyFormatter.percent(abs(pace))} بیشتر از ماه قبل خرج شده"
        pace < 0.0 -> "تا همین روز ${MoneyFormatter.percent(abs(pace))} کمتر از ماه قبل خرج شده"
        else -> "سرعت خرج با ماه قبل برابر است"
    }
    FinanceStatusPill(
        text = text,
        icon = when {
            !amountsVisible -> Icons.Rounded.VisibilityOff
            pace != null && pace > 0.0 -> Icons.AutoMirrored.Rounded.TrendingUp
            pace != null && pace < 0.0 -> Icons.AutoMirrored.Rounded.TrendingDown
            else -> Icons.AutoMirrored.Rounded.TrendingFlat
        },
        tone = when {
            !amountsVisible || pace == null -> FinanceTone.NEUTRAL
            pace > 15.0 -> FinanceTone.ERROR
            pace < -15.0 -> FinanceTone.SUCCESS
            else -> FinanceTone.INFO
        }
    )
}

@Composable
private fun ForecastMetric(title: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.64f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun FinanceRecurringOverview(
    items: List<RecurringExpensePrediction>,
    amountsVisible: Boolean = true
) {
    if (items.isEmpty()) {
        FinancePanel {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Rounded.EventRepeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(7.dp))
                Text("هنوز الگوی تکرارشونده مطمئنی پیدا نشده", fontWeight = FontWeight.Bold)
                Text(
                    "با چند هفته سابقه، اشتراک‌ها، قبوض و پرداخت‌های منظم اینجا ظاهر می‌شوند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.take(6).forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(21.dp),
                colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.elevatedCard)
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            Icons.Rounded.EventRepeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(9.dp).size(19.dp)
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.identity, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            buildString {
                                append(cadenceLabel(item.cadenceDays))
                                item.category?.let { append(" · ").append(it) }
                                append(" · ").append(relativeDue(item.daysUntilNext))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "بر اساس ${MoneyFormatter.toPersianDigits(item.occurrenceCount.toString())} پرداخت · اطمینان ${MoneyFormatter.percent(item.confidence * 100)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(
                        modifier = Modifier.widthIn(max = 122.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            financeAmountText(item.averageAmountToman, amountsVisible, compact = true),
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceAnomalyOverview(
    items: List<AnomalyExpense>,
    amountsVisible: Boolean = true,
    onClick: ((AnomalyExpense) -> Unit)? = null
) {
    if (items.isEmpty()) {
        FinancePanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.ReportProblem,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(9.dp))
                Column {
                    Text("خرج غیرعادی مهمی دیده نشد", fontWeight = FontWeight.Bold)
                    Text(
                        "مبالغ جدید با سابقه همان پذیرنده یا دسته مقایسه می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.take(6).forEach { item ->
            val interaction = if (onClick != null) Modifier.clickable { onClick(item) } else Modifier
            val high = item.severity == AnomalySeverity.HIGH
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .then(interaction),
                shape = RoundedCornerShape(21.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (high) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ReportProblem,
                        contentDescription = null,
                        tint = if (high) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item.identity,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (high) "مهم" else "قابل توجه",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = if (high) MaterialTheme.colorScheme.error else FinanceThemeTokens.colors.onWarningContainer
                            )
                        }
                        Text(
                            if (amountsVisible) {
                                "حدود ${MoneyFormatter.oneDecimal(item.multiplier)} برابر الگوی معمول · ${item.reason}"
                            } else {
                                "جزئیات مبلغ مخفی است"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (high) MaterialTheme.colorScheme.onErrorContainer else FinanceThemeTokens.colors.onWarningContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        item.category?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (high) MaterialTheme.colorScheme.onErrorContainer else FinanceThemeTokens.colors.onWarningContainer
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier.widthIn(max = 132.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            financeAmountText(item.amountToman, amountsVisible, compact = true),
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (high) MaterialTheme.colorScheme.error else FinanceThemeTokens.colors.onWarningContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (onClick != null) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "مشاهده تراکنش",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun cadenceLabel(days: Int): String = when (days) {
    in 6..8 -> "تقریباً هفتگی"
    in 12..16 -> "تقریباً دوهفته‌ای"
    in 25..35 -> "تقریباً ماهانه"
    else -> "هر ${MoneyFormatter.toPersianDigits(days.toString())} روز"
}

private fun relativeDue(days: Long): String = when {
    days <= 0 -> "احتمالاً امروز"
    days == 1L -> "احتمالاً فردا"
    else -> "احتمالاً ${MoneyFormatter.toPersianDigits(days.toString())} روز دیگر"
}
