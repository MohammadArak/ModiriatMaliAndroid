package com.personal.financemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.data.TransactionEntity
import kotlin.math.abs

@Composable
internal fun FinanceHomeScreenV09(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    pendingCount: Int,
    onReview: () -> Unit,
    onOpenWealth: () -> Unit,
    onOpenAnalytics: () -> Unit,
    goalPortfolio: GoalPortfolio
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { FinanceHeader("مدیریت مالی", "وضعیت امروز، پیش‌بینی فردا") }
        item {
            FinanceHeroV09(snapshot)
            Spacer(Modifier.height(12.dp))
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    HomeQuickAction(Icons.Rounded.UploadFile, "ÙˆØ§Ø±Ø¯ Ú©Ø±Ø¯Ù† SMS", onOpenAnalytics)
                }
                item {
                    HomeQuickAction(Icons.Rounded.Analytics, "Ø¯ÛŒØ¯Ù† ØªØ­Ù„ÛŒÙ„", onOpenAnalytics)
                }
                item {
                    HomeQuickAction(Icons.Rounded.Savings, "Ø¯Ø§Ø±Ø§ÛŒÛŒ Ùˆ Ù‡Ø¯Ù", onOpenWealth)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        if (pendingCount > 0) {
            item {
                FinancePendingV09(pendingCount, onReview)
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            FinanceSection("ارزش خالص", "بانک + دارایی + طلب − بدهی")
            FinanceNetWorthMiniCard(snapshot.wealth, onOpenWealth)
            Spacer(Modifier.height(16.dp))
        }
        if (goalPortfolio.nextGoal != null) {
            item {
                FinanceSection("هدف بعدی", "پیشرفت صندوق مالی")
                FinanceGoalMiniCard(goalPortfolio.nextGoal, onOpenWealth)
                Spacer(Modifier.height(16.dp))
            }
        }
        item {
            FinanceForecastCard(snapshot.forecast)
            Spacer(Modifier.height(16.dp))
        }
        if (snapshot.recurringExpenses.isNotEmpty()) {
            item {
                FinanceSection("پرداخت‌های پیشِ‌رو", "هزینه‌های تکرارشونده‌ای که احتمالاً نزدیک‌اند")
                FinanceRecurringOverview(snapshot.recurringExpenses.take(2))
                Spacer(Modifier.height(16.dp))
            }
        }
        if (snapshot.budgets.isNotEmpty()) {
            item {
                FinanceSection("بودجه‌های مهم", "دسته‌هایی که باید حواست به آن‌ها باشد")
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable(onClick = onOpenAnalytics),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(modifier = Modifier.padding(17.dp)) {
                        snapshot.budgets.take(2).forEachIndexed { index, budget ->
                            FinanceBudgetProgressRow(budget)
                            if (index < snapshot.budgets.take(2).lastIndex) {
                                Spacer(Modifier.height(12.dp))
                            }
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            "مدیریت بودجه و پیش‌بینی",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        if (snapshot.anomalies.isNotEmpty()) {
            item {
                FinanceSection("نیازمند توجه", "خرج‌های غیرعادی این ماه")
                FinanceAnomalyOverview(snapshot.anomalies.take(1))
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
            FinanceSection("پیشنهادهای هوشمند", "بر اساس رفتار مالی واقعی")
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
private fun FinanceHeroV09(snapshot: FinanceSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                "خالص این ماه",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
            )
            Text(
                (if (snapshot.netToman >= 0) "+ " else "− ") +
                    MoneyFormatter.compactToman(abs(snapshot.netToman)) + " تومان",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroMetricV09("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                HeroMetricV09("هزینه", snapshot.expenseToman, Modifier.weight(1f))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "پس‌انداز",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                    Text(
                        MoneyFormatter.percent(snapshot.savingsRate),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeroMetricV09(label: String, amount: Long, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
            fontSize = 10.sp
        )
        Text(
            MoneyFormatter.compactToman(amount),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FinancePendingV09(count: Int, onClick: () -> Unit) {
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
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${MoneyFormatter.toPersianDigits(count.toString())} تراکنش نیازمند بررسی",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "تأییدشان کن تا پیش‌بینی و نمودار دقیق‌تر شود",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
