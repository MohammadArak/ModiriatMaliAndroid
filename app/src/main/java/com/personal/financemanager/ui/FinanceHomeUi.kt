package com.personal.financemanager.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

@Composable
internal fun FinanceHomeScreen(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    pendingCount: Int,
    onReview: () -> Unit,
    onImportSms: () -> Unit,
    onOpenWealth: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenTransaction: (TransactionEntity) -> Unit,
    goalPortfolio: GoalPortfolio,
    syncConfigured: Boolean,
    lastSyncAt: Long,
    syncError: String?,
    pendingSyncCount: Int,
    onOpenSettings: () -> Unit,
    amountsVisible: Boolean,
    onAmountsVisibilityChange: (Boolean) -> Unit
) {
    val riskyBudget = snapshot.budgets.firstOrNull { it.ratio >= 0.85 }
    val anomaly = snapshot.anomalies.firstOrNull()
    val attentionItems = buildHomeAttentionItems(
        pendingCount = pendingCount,
        riskyBudget = riskyBudget,
        anomaly = anomaly,
        amountsVisible = amountsVisible,
        onReview = onReview,
        onOpenAnalytics = onOpenAnalytics
    )

    LazyColumn(
        contentPadding = PaddingValues(bottom = FinanceSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            FinanceHeader(
                title = "سلام 👋",
                subtitle = "نمای کلی ${PersianDateFormatter.monthLabel()}",
                actionIcon = if (amountsVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                actionContentDescription = if (amountsVisible) "مخفی کردن مبالغ" else "نمایش مبالغ",
                onAction = { onAmountsVisibilityChange(!amountsVisible) }
            )
        }
        item {
            HomeSyncStatus(
                configured = syncConfigured,
                lastSyncAt = lastSyncAt,
                lastError = syncError,
                pendingSyncCount = pendingSyncCount,
                onOpenSettings = onOpenSettings
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
        }
        item {
            HomeBalanceHero(snapshot = snapshot, amountsVisible = amountsVisible)
            Spacer(Modifier.height(FinanceSpacing.sm))
            HomeIncomeExpenseCards(snapshot = snapshot, amountsVisible = amountsVisible)
            Spacer(Modifier.height(FinanceSpacing.xl))
        }
        item {
            FinanceSection(
                title = "دسترسی سریع",
                subtitle = "کارهای پرتکرار را بدون جست‌وجو انجام بده"
            )
            HomeQuickActions(
                pendingCount = pendingCount,
                onReview = onReview,
                onImportSms = onImportSms,
                onOpenAnalytics = onOpenAnalytics,
                onOpenWealth = onOpenWealth
            )
            Spacer(Modifier.height(FinanceSpacing.xl))
        }

        if (attentionItems.isNotEmpty()) {
            item {
                FinanceSection(
                    title = "نیازمند توجه",
                    subtitle = "مواردی که بیشترین اثر را روی دقت گزارش‌ها دارند"
                )
                HomeAttentionCenter(attentionItems)
                Spacer(Modifier.height(FinanceSpacing.xl))
            }
        }

        goalPortfolio.nextGoal?.let { goal ->
            item {
                FinanceSection(
                    title = "هدف بعدی",
                    subtitle = "پیشرفت نزدیک‌ترین برنامه مالی",
                    actionLabel = "همه اهداف",
                    onAction = onOpenWealth
                )
                FinanceGoalMiniCard(
                    goal = goal,
                    onOpen = onOpenWealth,
                    amountsVisible = amountsVisible
                )
                Spacer(Modifier.height(FinanceSpacing.xl))
            }
        }

        item {
            FinanceSection(
                title = "آخرین تراکنش‌ها",
                subtitle = "جدیدترین فعالیت‌های ثبت‌شده",
                actionLabel = if (transactions.isEmpty()) null else "مشاهده همه",
                onAction = if (transactions.isEmpty()) null else onOpenTransactions
            )
            HomeRecentTransactions(
                transactions = transactions.take(5),
                amountsVisible = amountsVisible,
                onOpenTransaction = onOpenTransaction,
                onImportSms = onImportSms
            )
        }
    }
}

@Composable
private fun HomeSyncStatus(
    configured: Boolean,
    lastSyncAt: Long,
    lastError: String?,
    pendingSyncCount: Int,
    onOpenSettings: () -> Unit
) {
    val kind = classifyHomeSync(configured, lastError, pendingSyncCount, lastSyncAt)
    val visual = when (kind) {
        HomeSyncKind.DISABLED -> HomeSyncVisual(
            text = "همگام‌سازی خاموش",
            icon = Icons.Rounded.CloudOff,
            tone = FinanceTone.NEUTRAL
        )

        HomeSyncKind.ERROR -> HomeSyncVisual(
            text = "خطا در همگام‌سازی",
            icon = Icons.Rounded.ErrorOutline,
            tone = FinanceTone.ERROR
        )

        HomeSyncKind.PENDING -> HomeSyncVisual(
            text = "${MoneyFormatter.toPersianDigits(pendingSyncCount.toString())} مورد در صف همگام‌سازی",
            icon = Icons.Rounded.CloudSync,
            tone = FinanceTone.INFO
        )

        HomeSyncKind.SYNCED -> HomeSyncVisual(
            text = "همگام‌سازی ${homeSyncTimeLabel(lastSyncAt)}",
            icon = Icons.Rounded.CloudDone,
            tone = FinanceTone.SUCCESS
        )

        HomeSyncKind.READY -> HomeSyncVisual(
            text = "همگام‌سازی آماده",
            icon = Icons.Rounded.CloudSync,
            tone = FinanceTone.INFO
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        FinanceStatusPill(
            text = visual.text,
            icon = visual.icon,
            tone = visual.tone,
            onClick = onOpenSettings
        )
    }
}

private data class HomeSyncVisual(
    val text: String,
    val icon: ImageVector,
    val tone: FinanceTone
)

private fun homeSyncTimeLabel(timestamp: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    return "${PersianDateFormatter.dayLabel(date)} · ${PersianDateFormatter.timeLabel(timestamp, zone)}"
}

@Composable
private fun HomeBalanceHero(
    snapshot: FinanceSnapshot,
    amountsVisible: Boolean
) {
    val semantic = FinanceThemeTokens.colors
    val balance = selectHomeBalance(
        hasAccounts = snapshot.accounts.isNotEmpty(),
        totalLiquidityToman = snapshot.totalLiquidityToman,
        hasWealth = snapshot.wealth.breakdown.isNotEmpty(),
        netWorthToman = snapshot.wealth.netWorthToman,
        monthlyNetToman = snapshot.netToman
    )
    val expenseShare = homeExpenseSharePercent(snapshot.incomeToman, snapshot.expenseToman)
    val expenseProgress = homeExpenseProgress(snapshot.incomeToman, snapshot.expenseToman)
    val balanceText = privateAmount(
        amountsVisible,
        signedFullToman(balance.amountToman, positiveSign = false)
    )
    val secondaryMetricLabel: String
    val secondaryMetricText: String
    if (balance.kind == HomeBalanceKind.MONTHLY_NET) {
        secondaryMetricLabel = "پیش‌بینی هزینه ماه"
        secondaryMetricText = privateAmount(
            amountsVisible,
            "${MoneyFormatter.compactToman(snapshot.forecast.projectedMonthExpenseToman)} تومان"
        )
    } else {
        secondaryMetricLabel = "خالص ${PersianDateFormatter.monthLabel()}"
        secondaryMetricText = privateAmount(
            amountsVisible,
            signedCompactToman(snapshot.netToman)
        )
    }
    val expenseStatus = when {
        snapshot.incomeToman <= 0L && snapshot.expenseToman <= 0L -> "این ماه هنوز جریان مالی ثبت نشده"
        snapshot.incomeToman <= 0L -> "هزینه ثبت شده، اما درآمدی ثبت نشده"
        expenseShare != null && expenseShare <= 100.0 ->
            "${MoneyFormatter.percent(expenseShare)} از درآمد این ماه خرج شده"

        else -> "هزینه‌ها ${MoneyFormatter.percent(expenseShare ?: 0.0)} درآمد این ماه هستند"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    listOf(semantic.heroStart, semantic.heroMiddle, semantic.heroEnd)
                )
            )
            .semantics {
                contentDescription = if (amountsVisible) {
                    "${balance.label}، $balanceText. $secondaryMetricLabel، $secondaryMetricText. $expenseStatus"
                } else {
                    "${balance.label} و مبالغ مالی مخفی هستند. $expenseStatus"
                }
            }
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(FinanceSizes.iconTile),
                    shape = MaterialTheme.shapes.small,
                    color = semantic.onHero.copy(alpha = 0.14f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = semantic.onHero,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = balance.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    Text(
                        text = balanceText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = semantic.onHero,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(FinanceSpacing.lg))
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                HomeHeroMetric(
                    label = secondaryMetricLabel,
                    value = secondaryMetricText,
                    modifier = Modifier.weight(1f)
                )
                HomeHeroMetric(
                    label = "نرخ پس‌انداز",
                    value = if (snapshot.incomeToman > 0L) MoneyFormatter.percent(snapshot.savingsRate) else "—",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(FinanceSpacing.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = expenseStatus,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.onHeroMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (expenseShare != null) {
                    Spacer(Modifier.width(FinanceSpacing.xs))
                    Text(
                        text = MoneyFormatter.percent(expenseShare),
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.onHero,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
            LinearProgressIndicator(
                progress = { expenseProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceSizes.progressHeight),
                color = semantic.onHero,
                trackColor = semantic.onHero.copy(alpha = 0.18f)
            )
        }
    }
}

@Composable
private fun HomeHeroMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val semantic = FinanceThemeTokens.colors
    Surface(
        modifier = modifier.heightIn(min = 74.dp),
        shape = MaterialTheme.shapes.medium,
        color = semantic.onHero.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.xs),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.onHeroMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(FinanceSpacing.xxs))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = semantic.onHero,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeIncomeExpenseCards(
    snapshot: FinanceSnapshot,
    amountsVisible: Boolean
) {
    val semantic = FinanceThemeTokens.colors
    val expenseShare = homeExpenseSharePercent(snapshot.incomeToman, snapshot.expenseToman)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        val stacked = maxWidth < 330.dp
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                HomeMetricCard(
                    label = "درآمد این ماه",
                    amount = snapshot.incomeToman,
                    subtitle = "ورودی ثبت‌شده در ${PersianDateFormatter.monthLabel()}",
                    icon = Icons.Rounded.ArrowUpward,
                    tone = FinanceTone.SUCCESS,
                    containerColor = semantic.incomeContainer,
                    amountsVisible = amountsVisible,
                    modifier = Modifier.fillMaxWidth()
                )
                HomeMetricCard(
                    label = "هزینه این ماه",
                    amount = snapshot.expenseToman,
                    subtitle = expenseMetricSubtitle(expenseShare),
                    icon = Icons.Rounded.ArrowDownward,
                    tone = FinanceTone.ERROR,
                    containerColor = semantic.expenseContainer,
                    amountsVisible = amountsVisible,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                HomeMetricCard(
                    label = "درآمد این ماه",
                    amount = snapshot.incomeToman,
                    subtitle = "ورودی ثبت‌شده در ماه",
                    icon = Icons.Rounded.ArrowUpward,
                    tone = FinanceTone.SUCCESS,
                    containerColor = semantic.incomeContainer,
                    amountsVisible = amountsVisible,
                    modifier = Modifier.weight(1f)
                )
                HomeMetricCard(
                    label = "هزینه این ماه",
                    amount = snapshot.expenseToman,
                    subtitle = expenseMetricSubtitle(expenseShare),
                    icon = Icons.Rounded.ArrowDownward,
                    tone = FinanceTone.ERROR,
                    containerColor = semantic.expenseContainer,
                    amountsVisible = amountsVisible,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun expenseMetricSubtitle(expenseShare: Double?): String = if (expenseShare == null) {
    "بدون درآمد ثبت‌شده"
} else {
    "${MoneyFormatter.percent(expenseShare)} از درآمد ماه"
}

@Composable
private fun HomeMetricCard(
    label: String,
    amount: Long,
    subtitle: String,
    icon: ImageVector,
    tone: FinanceTone,
    containerColor: Color,
    amountsVisible: Boolean,
    modifier: Modifier = Modifier
) {
    FinanceCard(
        modifier = modifier.heightIn(min = 126.dp),
        containerColor = containerColor,
        borderColor = Color.Transparent,
        contentPadding = PaddingValues(FinanceSpacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = icon,
                contentDescription = null,
                tone = tone
            )
            Spacer(Modifier.width(FinanceSpacing.xs))
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        Text(
            text = privateAmount(amountsVisible, MoneyFormatter.fullToman(amount)),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeQuickActions(
    pendingCount: Int,
    onReview: () -> Unit,
    onImportSms: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenWealth: () -> Unit
) {
    val actions = listOf(
        HomeQuickActionItem(
            icon = Icons.Rounded.CloudDownload,
            title = "ورود پیامک‌ها",
            subtitle = "تراکنش‌های بانکی را از صندوق پیامک بخوان",
            tone = FinanceTone.PRIMARY,
            onClick = onImportSms
        ),
        HomeQuickActionItem(
            icon = Icons.Rounded.FactCheck,
            title = "بررسی تراکنش‌ها",
            subtitle = if (pendingCount > 0) {
                "${MoneyFormatter.toPersianDigits(pendingCount.toString())} مورد منتظر تأیید است"
            } else {
                "دسته‌بندی و جزئیات ثبت‌ها را مرور کن"
            },
            tone = if (pendingCount > 0) FinanceTone.WARNING else FinanceTone.INFO,
            badgeCount = pendingCount.takeIf { it > 0 },
            emphasized = pendingCount > 0,
            onClick = onReview
        ),
        HomeQuickActionItem(
            icon = Icons.Rounded.Analytics,
            title = "گزارش و بودجه",
            subtitle = "نمودار، پیش‌بینی و سقف هزینه‌ها",
            tone = FinanceTone.INFO,
            onClick = onOpenAnalytics
        ),
        HomeQuickActionItem(
            icon = Icons.Rounded.Flag,
            title = "دارایی و اهداف",
            subtitle = "ارزش خالص و برنامه‌های پس‌انداز",
            tone = FinanceTone.SUCCESS,
            onClick = onOpenWealth
        )
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        val singleColumn = maxWidth < 330.dp
        if (singleColumn) {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                actions.forEach { action ->
                    HomeQuickActionCard(action, Modifier.fillMaxWidth())
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                actions.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                        rowItems.forEach { action ->
                            HomeQuickActionCard(action, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private data class HomeQuickActionItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val tone: FinanceTone,
    val badgeCount: Int? = null,
    val emphasized: Boolean = false,
    val onClick: () -> Unit
)

@Composable
private fun HomeQuickActionCard(
    item: HomeQuickActionItem,
    modifier: Modifier = Modifier
) {
    FinanceCard(
        modifier = modifier.heightIn(min = 124.dp),
        containerColor = if (item.emphasized) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            FinanceThemeTokens.colors.elevatedCard
        },
        borderColor = if (item.emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        },
        contentPadding = PaddingValues(FinanceSpacing.sm),
        onClick = item.onClick
    ) {
        Row(verticalAlignment = Alignment.Top) {
            FinanceIconTile(
                icon = item.icon,
                contentDescription = null,
                tone = item.tone
            )
            Spacer(Modifier.weight(1f))
            item.badgeCount?.let { count ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error
                ) {
                    Text(
                        text = MoneyFormatter.toPersianDigits(count.coerceAtMost(99).toString()),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class HomeAttentionItem(
    val icon: ImageVector,
    val tone: FinanceTone,
    val title: String,
    val body: String,
    val onClick: () -> Unit
)

private fun buildHomeAttentionItems(
    pendingCount: Int,
    riskyBudget: BudgetProgress?,
    anomaly: AnomalyExpense?,
    amountsVisible: Boolean,
    onReview: () -> Unit,
    onOpenAnalytics: () -> Unit
): List<HomeAttentionItem> = buildList {
    if (pendingCount > 0) {
        add(
            HomeAttentionItem(
                icon = Icons.Rounded.FactCheck,
                tone = FinanceTone.INFO,
                title = "${MoneyFormatter.toPersianDigits(pendingCount.toString())} تراکنش منتظر تأیید",
                body = "برای دقیق ماندن گزارش‌ها، دسته و دلیل این موارد را بررسی کن.",
                onClick = onReview
            )
        )
    }
    anomaly?.let { item ->
        add(
            HomeAttentionItem(
                icon = Icons.Rounded.WarningAmber,
                tone = FinanceTone.WARNING,
                title = "هزینه غیرعادی در ${item.identity}",
                body = "${privateAmount(amountsVisible, MoneyFormatter.fullToman(item.amountToman))} · حدود ${MoneyFormatter.oneDecimal(item.multiplier)} برابر الگوی معمول",
                onClick = onOpenAnalytics
            )
        )
    }
    riskyBudget?.let { budget ->
        val title = if (budget.ratio >= 1.0) {
            "بودجه ${budget.category} از سقف عبور کرده"
        } else {
            "بودجه ${budget.category} نزدیک سقف است"
        }
        val remaining = if (amountsVisible) {
            " · ${MoneyFormatter.fullToman(budget.remainingToman.coerceAtLeast(0L))} باقی مانده"
        } else {
            ""
        }
        add(
            HomeAttentionItem(
                icon = Icons.Rounded.TrackChanges,
                tone = if (budget.ratio >= 1.0) FinanceTone.ERROR else FinanceTone.WARNING,
                title = title,
                body = "${MoneyFormatter.percent(budget.ratio * 100)} مصرف شده$remaining",
                onClick = onOpenAnalytics
            )
        )
    }
}

@Composable
private fun HomeAttentionCenter(items: List<HomeAttentionItem>) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(0.dp)
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = item.onClick)
                    .heightIn(min = 78.dp)
                    .padding(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FinanceIconTile(
                    icon = item.icon,
                    contentDescription = null,
                    tone = item.tone
                )
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(FinanceSpacing.xs))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            if (index < items.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FinanceSpacing.md),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
private fun HomeRecentTransactions(
    transactions: List<TransactionEntity>,
    amountsVisible: Boolean,
    onOpenTransaction: (TransactionEntity) -> Unit,
    onImportSms: () -> Unit
) {
    if (transactions.isEmpty()) {
        FinanceCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinanceSpacing.pageHorizontal),
            contentPadding = PaddingValues(0.dp)
        ) {
            FinanceEmptyState(
                title = "هنوز تراکنشی ثبت نشده",
                description = "پیامک‌های بانکی را وارد کن تا خلاصه و گزارش‌ها به‌صورت خودکار ساخته شوند.",
                icon = Icons.Rounded.ReceiptLong,
                actionLabel = "ورود پیامک‌ها",
                onAction = onImportSms,
                compact = true
            )
        }
        return
    }

    val zone = ZoneId.systemDefault()
    val grouped = transactions.groupBy {
        Instant.ofEpochMilli(it.transactionAt).atZone(zone).toLocalDate()
    }
    val totalRows = transactions.size
    var renderedRows = 0

    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(0.dp)
    ) {
        grouped.forEach { (date, rows) ->
            Text(
                text = PersianDateFormatter.dayLabel(date),
                modifier = Modifier.padding(
                    start = FinanceSpacing.md,
                    end = FinanceSpacing.md,
                    top = FinanceSpacing.sm,
                    bottom = FinanceSpacing.xxs
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            rows.forEach { transaction ->
                FinanceTransactionRow(
                    tx = transaction,
                    modifier = Modifier.clickable { onOpenTransaction(transaction) },
                    amountsVisible = amountsVisible,
                    embedded = true
                )
                renderedRows += 1
                if (renderedRows < totalRows) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinanceSpacing.md),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

private fun privateAmount(visible: Boolean, value: String): String =
    if (visible) value else MoneyFormatter.maskedToman()

private fun signedFullToman(amount: Long, positiveSign: Boolean): String = when {
    amount < 0L -> "− ${MoneyFormatter.fullToman(abs(amount))}"
    amount > 0L && positiveSign -> "+ ${MoneyFormatter.fullToman(amount)}"
    else -> MoneyFormatter.fullToman(amount)
}

private fun signedCompactToman(amount: Long): String = when {
    amount < 0L -> "− ${MoneyFormatter.compactToman(abs(amount))} تومان"
    amount > 0L -> "+ ${MoneyFormatter.compactToman(amount)} تومان"
    else -> "${MoneyFormatter.compactToman(0L)} تومان"
}
