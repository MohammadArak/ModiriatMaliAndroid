package com.personal.financemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import kotlin.math.abs

@Composable
internal fun FinanceHomeScreenV09(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    pendingCount: Int,
    onReview: () -> Unit,
    onImportSms: () -> Unit,
    onOpenWealth: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenTransactions: () -> Unit,
    goalPortfolio: GoalPortfolio
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            FinanceHeader(
                title = "خانه",
                subtitle = "سلام 👋 · وضعیت مالی ${PersianDateFormatter.monthLabel()}"
            )
        }
        item {
            HomeBalanceHero(snapshot)
            Spacer(Modifier.height(12.dp))
            HomeIncomeExpenseRow(snapshot)
            Spacer(Modifier.height(18.dp))
        }
        item {
            Text(
                "دسترسی سریع",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeQuickAction(
                    icon = Icons.Rounded.CloudDownload,
                    label = "ورود پیامک",
                    onClick = onImportSms,
                    modifier = Modifier.weight(1f)
                )
                HomeQuickAction(
                    icon = Icons.Rounded.FactCheck,
                    label = if (pendingCount > 0) "بررسی ${MoneyFormatter.toPersianDigits(pendingCount.toString())}" else "بررسی",
                    onClick = onReview,
                    modifier = Modifier.weight(1f),
                    emphasized = pendingCount > 0
                )
                HomeQuickAction(
                    icon = Icons.Rounded.Analytics,
                    label = "گزارش‌ها",
                    onClick = onOpenAnalytics,
                    modifier = Modifier.weight(1f)
                )
                HomeQuickAction(
                    icon = Icons.Rounded.Flag,
                    label = "اهداف",
                    onClick = onOpenWealth,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        val riskyBudget = snapshot.budgets.firstOrNull { it.ratio >= 0.85 }
        val anomaly = snapshot.anomalies.firstOrNull()
        if (riskyBudget != null || anomaly != null) {
            item {
                FinanceSection("نیازمند توجه", "موارد مهمی که بهتر است همین حالا ببینی")
                HomeAttentionCard(riskyBudget, anomaly, onOpenAnalytics)
                Spacer(Modifier.height(16.dp))
            }
        }

        goalPortfolio.nextGoal?.let { goal ->
            item {
                FinanceSection("هدف بعدی", "یک قدم نزدیک‌تر به برنامه مالی")
                FinanceGoalMiniCard(goal, onOpenWealth)
                Spacer(Modifier.height(16.dp))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("آخرین تراکنش‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "جدیدترین فعالیت‌های مالی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    modifier = Modifier.clickable(onClick = onOpenTransactions),
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("مشاهده همه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(3.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        if (transactions.isEmpty()) {
            item { FinanceEmptyState("هنوز تراکنشی ثبت نشده است") }
        } else {
            items(transactions.take(5), key = { it.id }) { tx ->
                FinanceTransactionRow(tx, Modifier.clickable { onOpenTransactions() })
            }
        }
    }
}

@Composable
private fun HomeBalanceHero(snapshot: FinanceSnapshot) {
    val balance = when {
        snapshot.totalLiquidityToman != 0L -> snapshot.totalLiquidityToman
        snapshot.wealth.netWorthToman != 0L -> snapshot.wealth.netWorthToman
        else -> snapshot.netToman
    }
    val positiveNet = snapshot.netToman >= 0
    val gradient = Brush.linearGradient(
        listOf(Color(0xFF0BB08A), Color(0xFF007E70), Color(0xFF00665D))
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(gradient)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.15f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.size(10.dp))
                Column {
                    Text(
                        if (snapshot.totalLiquidityToman != 0L) "موجودی حساب‌ها" else "ارزش مالی",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Text(
                        (if (balance < 0) "− " else "") + MoneyFormatter.fullToman(abs(balance)),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "خالص ${PersianDateFormatter.monthLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                    Text(
                        (if (snapshot.netToman >= 0) "+ " else "− ") + MoneyFormatter.compactToman(abs(snapshot.netToman)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (positiveNet) Color(0xFFD7FFEE) else Color(0xFFFFD8D9)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        "پس‌انداز ${MoneyFormatter.percent(snapshot.savingsRate)}",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeIncomeExpenseRow(snapshot: FinanceSnapshot) {
    val semantic = FinanceThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeMetricCard(
            label = "درآمد این ماه",
            amount = snapshot.incomeToman,
            valueColor = semantic.income,
            containerColor = semantic.successContainer,
            modifier = Modifier.weight(1f)
        )
        HomeMetricCard(
            label = "هزینه این ماه",
            amount = snapshot.expenseToman,
            valueColor = semantic.expense,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HomeMetricCard(
    label: String,
    amount: Long,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = valueColor.copy(alpha = 0.78f))
            Spacer(Modifier.height(4.dp))
            Text(
                MoneyFormatter.compactToman(amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text("تومان", style = MaterialTheme.typography.labelSmall, color = valueColor.copy(alpha = 0.68f))
        }
    }
}

@Composable
private fun HomeQuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val container = if (emphasized) MaterialTheme.colorScheme.primaryContainer else FinanceThemeTokens.colors.elevatedCard
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = container,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (emphasized) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeAttentionCard(
    riskyBudget: BudgetProgress?,
    anomaly: AnomalyExpense?,
    onOpenAnalytics: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onOpenAnalytics),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.warningContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            anomaly?.let {
                Text("خرج غیرعادی: ${it.identity}", fontWeight = FontWeight.ExtraBold, color = FinanceThemeTokens.colors.onWarningContainer)
                Text(
                    "${MoneyFormatter.fullToman(it.amountToman)} · حدود ${MoneyFormatter.oneDecimal(it.multiplier)} برابر الگوی معمول",
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceThemeTokens.colors.onWarningContainer.copy(alpha = 0.82f)
                )
            }
            if (anomaly != null && riskyBudget != null) Spacer(Modifier.height(12.dp))
            riskyBudget?.let {
                FinanceBudgetProgressRow(it)
            }
            Spacer(Modifier.height(8.dp))
            Text("مشاهده در گزارش‌ها", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
