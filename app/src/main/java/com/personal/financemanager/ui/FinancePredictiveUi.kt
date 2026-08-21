package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ReportProblem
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
import androidx.compose.ui.unit.dp

@Composable
internal fun FinanceForecastCard(forecast: ForecastSummary) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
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
                    Text("پیش‌بینی پایان ماه", fontWeight = FontWeight.ExtraBold)
                    Text(
                        "بر اساس ریتم خرج و پرداخت‌های تکرارشونده",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    MoneyFormatter.percent(forecast.confidence * 100),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(15.dp))
            Text(
                MoneyFormatter.fullToman(forecast.projectedMonthExpenseToman),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Text(
                "برآورد کل هزینه این ماه",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ForecastMetric(
                    title = "خرج تا الآن",
                    value = MoneyFormatter.compactToman(forecast.spentSoFarToman),
                    modifier = Modifier.weight(1f)
                )
                ForecastMetric(
                    title = "احتمالاً باقی‌مانده",
                    value = MoneyFormatter.compactToman(forecast.remainingProjectedToman),
                    modifier = Modifier.weight(1f)
                )
                ForecastMetric(
                    title = "تکرارشونده پیشِ‌رو",
                    value = MoneyFormatter.compactToman(forecast.expectedRecurringToman),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { forecast.confidence.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "با ثبت و تأیید تراکنش‌های بیشتر، دقت پیش‌بینی بهتر می‌شود.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ForecastMetric(title: String, value: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun FinanceRecurringOverview(items: List<RecurringExpensePrediction>) {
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
        items.take(5).forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp)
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
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            MoneyFormatter.compactToman(item.averageAmountToman),
                            fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text("تومان", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceAnomalyOverview(items: List<AnomalyExpense>) {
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
        items.take(4).forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ReportProblem,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.size(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.identity, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "معمولاً حدود ${MoneyFormatter.fullToman(item.baselineToman)} · این بار ${MoneyFormatter.oneDecimal(item.multiplier)} برابر",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        item.category?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                    Text(
                        MoneyFormatter.fullToman(item.amountToman),
                        fontWeight = FontWeight.Black,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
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
