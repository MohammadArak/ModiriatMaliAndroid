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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.InsertChart
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.SmsFailed
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.LocalDate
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
    onAmountsVisibilityChange: (Boolean) -> Unit,
    installments: List<InstallmentSeries> = emptyList(),
    onOpenInstallments: () -> Unit = onOpenWealth
) {
    val today = LocalDate.now(ZoneId.systemDefault())
    val upcoming = homeUpcomingPayments(snapshot.recurringExpenses)
    val pace = homeSafeToSpend(snapshot, today)
    val alerts = buildHomeAlerts(
        riskyBudget = snapshot.budgets.firstOrNull { it.ratio >= 0.85 },
        anomaly = snapshot.anomalies.firstOrNull(),
        mismatch = remember(transactions) { BalanceMismatchDetector.detect(transactions).firstOrNull() },
        amountsVisible = amountsVisible,
        onOpenAnalytics = onOpenAnalytics,
        onImportSms = onImportSms
    )
    val budgets = snapshot.budgets.sortedByDescending { it.ratio }.take(3)

    LazyColumn(contentPadding = PaddingValues(bottom = FinanceSpacing.xxl)) {
        item {
            HomeTopBar(
                date = PersianDateFormatter.fullDayLabel(today),
                amountsVisible = amountsVisible,
                onAmountsVisibilityChange = onAmountsVisibilityChange
            )
        }
        item {
            HomeHero(
                snapshot = snapshot,
                pace = pace,
                sync = homeSyncVisual(syncConfigured, lastSyncAt, syncError, pendingSyncCount),
                amountsVisible = amountsVisible,
                onOpenSettings = onOpenSettings
            )
        }
        if (pendingCount > 0) {
            item {
                HomeSpacer()
                HomeReviewBanner(pendingCount = pendingCount, onReview = onReview)
            }
        }
        if (alerts.isNotEmpty()) {
            item {
                HomeSpacer(FinanceSpacing.sm)
                HomeAlerts(alerts)
            }
        }
        if (snapshot.accounts.isNotEmpty()) {
            item {
                HomeSpacer(FinanceSpacing.xl)
                HomeSectionTitle(
                    title = "حساب‌ها",
                    trailing = if (amountsVisible) {
                        "جمع ${MoneyFormatter.fullToman(snapshot.totalLiquidityToman)}"
                    } else null
                )
                HomeAccountsRow(accounts = snapshot.accounts, amountsVisible = amountsVisible)
            }
        }
        item {
            HomeSpacer(FinanceSpacing.xl)
            HomeQuickActions(
                pendingCount = pendingCount,
                onImportSms = onImportSms,
                onReview = onReview,
                onOpenAnalytics = onOpenAnalytics,
                onOpenWealth = onOpenWealth
            )
        }
        if (budgets.isNotEmpty()) {
            item {
                HomeSpacer(FinanceSpacing.xl)
                HomeBudgetsCard(
                    monthLabel = PersianDateFormatter.monthLabel(today),
                    budgets = budgets,
                    amountsVisible = amountsVisible,
                    onOpenAll = onOpenAnalytics
                )
            }
        }
        if (upcoming.isNotEmpty()) {
            item {
                HomeSpacer(FinanceSpacing.md)
                HomeUpcomingCard(payments = upcoming, today = today, amountsVisible = amountsVisible)
            }
        }
        if (installments.any { !it.finished }) {
            item {
                HomeSpacer(FinanceSpacing.xl)
                HomeSectionTitle(title = "اقساط", actionLabel = "همه اقساط", onAction = onOpenInstallments)
                HomeInstallmentsCard(
                    series = installments,
                    amountsVisible = amountsVisible,
                    nowMillis = System.currentTimeMillis(),
                    onOpen = onOpenInstallments
                )
            }
        }
        goalPortfolio.nextGoal?.let { goal ->
            item {
                HomeSpacer(FinanceSpacing.xl)
                HomeSectionTitle(title = "هدف بعدی", actionLabel = "همه اهداف", onAction = onOpenWealth)
                FinanceGoalMiniCard(goal = goal, onOpen = onOpenWealth, amountsVisible = amountsVisible)
            }
        }
        item {
            HomeSpacer(FinanceSpacing.xl)
            HomeSectionTitle(
                title = "آخرین تراکنش‌ها",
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
private fun HomeSpacer(height: androidx.compose.ui.unit.Dp = FinanceSpacing.md) {
    Spacer(Modifier.height(height))
}

@Composable
private fun HomeTopBar(
    date: String,
    amountsVisible: Boolean,
    onAmountsVisibilityChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = FinanceSpacing.sectionHorizontal, end = FinanceSpacing.xs, top = FinanceSpacing.md, bottom = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = date,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "سلام",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Surface(
            onClick = { onAmountsVisibilityChange(!amountsVisible) },
            modifier = Modifier.size(FinanceSizes.iconButton),
            shape = CircleShape,
            color = Color.Transparent
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (amountsVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (amountsVisible) "مخفی کردن مبلغ‌ها" else "نمایش مبلغ‌ها",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class HomeSyncVisual(val text: String, val icon: ImageVector, val isError: Boolean)

private fun homeSyncVisual(
    configured: Boolean,
    lastSyncAt: Long,
    lastError: String?,
    pendingSyncCount: Int
): HomeSyncVisual = when (classifyHomeSync(configured, lastError, pendingSyncCount, lastSyncAt)) {
    HomeSyncKind.DISABLED -> HomeSyncVisual("همگام‌سازی خاموش", Icons.Rounded.CloudOff, false)
    HomeSyncKind.ERROR -> HomeSyncVisual("خطای همگام‌سازی", Icons.Rounded.ErrorOutline, true)
    HomeSyncKind.PENDING -> HomeSyncVisual(
        "${MoneyFormatter.toPersianDigits(pendingSyncCount.toString())} مورد در صف",
        Icons.Rounded.CloudSync,
        false
    )
    HomeSyncKind.SYNCED -> HomeSyncVisual("همگام · ${homeSyncTimeLabel(lastSyncAt)}", Icons.Rounded.CloudDone, false)
    HomeSyncKind.READY -> HomeSyncVisual("همگام‌سازی آماده", Icons.Rounded.CloudSync, false)
}

private fun homeSyncTimeLabel(timestamp: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    return if (date == LocalDate.now(zone)) {
        PersianDateFormatter.timeLabel(timestamp, zone)
    } else {
        PersianDateFormatter.dayLabel(date)
    }
}

@Composable
private fun HomeHero(
    snapshot: FinanceSnapshot,
    pace: HomeSpendingPace?,
    sync: HomeSyncVisual,
    amountsVisible: Boolean,
    onOpenSettings: () -> Unit
) {
    val semantic = FinanceThemeTokens.colors
    val netText = privateAmount(amountsVisible, signedGrouped(snapshot.netToman))
    val incomeText = privateAmount(amountsVisible, MoneyFormatter.compactToman(snapshot.incomeToman))
    val expenseText = privateAmount(amountsVisible, MoneyFormatter.compactToman(snapshot.expenseToman))
    val paceText = when {
        pace == null -> null
        pace.overspent -> "با پرداخت‌های پیش رو، خرج این ماه از درآمد بیشتر می‌شود"
        else -> privateAmount(amountsVisible, MoneyFormatter.fullToman(pace.dailyToman))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(semantic.hero)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append("خالص ${PersianDateFormatter.monthLabel()}، ")
                    append(if (amountsVisible) "$netText تومان" else "مخفی")
                    append(". درآمد $incomeText، هزینه $expenseText.")
                    paceText?.let { append(" قابل خرج روزانه: $it.") }
                }
            }
            .padding(FinanceSpacing.lg)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "مانده خالص ${PersianDateFormatter.monthLabel().substringBefore(' ')}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.onHeroMuted
            )
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                color = if (sync.isError) MaterialTheme.colorScheme.errorContainer else semantic.heroTile
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        sync.icon,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (sync.isError) MaterialTheme.colorScheme.onErrorContainer else semantic.onHeroMuted
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        sync.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sync.isError) MaterialTheme.colorScheme.onErrorContainer else semantic.onHero
                    )
                }
            }
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = netText,
                style = MaterialTheme.typography.displaySmall,
                color = semantic.onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (amountsVisible) {
                Spacer(Modifier.width(FinanceSpacing.xs))
                Text(
                    text = "تومان",
                    modifier = Modifier.padding(bottom = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.onHeroMuted
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
            HomeHeroFlow(
                label = "درآمد",
                value = incomeText,
                icon = Icons.Rounded.SouthWest,
                modifier = Modifier.weight(1f)
            )
            HomeHeroFlow(
                label = "هزینه",
                value = expenseText,
                icon = Icons.Rounded.NorthEast,
                modifier = Modifier.weight(1f)
            )
        }
        if (paceText != null) {
            Spacer(Modifier.height(FinanceSpacing.md))
            HorizontalDivider(color = semantic.onHero.copy(alpha = 0.16f))
            Spacer(Modifier.height(FinanceSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = semantic.heroAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(FinanceSpacing.xs))
                if (pace?.overspent == true) {
                    Text(
                        text = paceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.heroAccent
                    )
                } else {
                    Text(
                        text = "قابل خرج در هر روز تا آخر ماه",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    Text(
                        text = paceText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = semantic.heroAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeroFlow(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val semantic = FinanceThemeTokens.colors
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(semantic.heroTile)
            .padding(horizontal = FinanceSpacing.sm, vertical = FinanceSpacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = semantic.onHeroMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = semantic.onHeroMuted)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = semantic.onHero,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeReviewBanner(pendingCount: Int, onReview: () -> Unit) {
    val semantic = FinanceThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
            .clip(MaterialTheme.shapes.large)
            .background(semantic.warningContainer)
            .clickable(role = Role.Button, onClick = onReview)
            .padding(horizontal = FinanceSpacing.md, vertical = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(FinanceSizes.iconTile)
                .clip(MaterialTheme.shapes.medium)
                .background(semantic.onWarningContainer.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.RateReview, contentDescription = null, tint = semantic.onWarningContainer)
        }
        Spacer(Modifier.width(FinanceSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${MoneyFormatter.toPersianDigits(pendingCount.toString())} تراکنش منتظر تأیید",
                style = MaterialTheme.typography.titleSmall,
                color = semantic.onWarningContainer
            )
            Text(
                "دسته پیشنهادی آماده است؛ هر مورد با یک لمس تأیید می‌شود",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.onWarningContainer.copy(alpha = 0.85f),
                maxLines = 2
            )
        }
        Spacer(Modifier.width(FinanceSpacing.xs))
        Button(
            onClick = onReview,
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.onWarningContainer,
                contentColor = semantic.warningContainer
            ),
            contentPadding = PaddingValues(horizontal = FinanceSpacing.md)
        ) {
            Text("بررسی", style = MaterialTheme.typography.labelLarge)
        }
    }
}

private data class HomeAlert(
    val icon: ImageVector,
    val tone: FinanceTone,
    val title: String,
    val body: String,
    val onClick: () -> Unit
)

private fun buildHomeAlerts(
    riskyBudget: BudgetProgress?,
    anomaly: AnomalyExpense?,
    mismatch: BalanceMismatch?,
    amountsVisible: Boolean,
    onOpenAnalytics: () -> Unit,
    onImportSms: () -> Unit
): List<HomeAlert> = buildList {
    mismatch?.let { gap ->
        val account = gap.accountHint?.takeLast(4)?.let { " ${MoneyFormatter.toPersianDigits(it)}" }.orEmpty()
        val direction = if (gap.differenceToman < 0) "کمتر" else "بیشتر"
        add(
            HomeAlert(
                icon = Icons.Rounded.SmsFailed,
                tone = FinanceTone.WARNING,
                title = "موجودی ${gap.bankName}$account با تراکنش‌ها نمی‌خواند",
                body = "${privateAmount(amountsVisible, MoneyFormatter.fullToman(abs(gap.differenceToman)))} $direction از انتظار · شاید پیامکی جا افتاده؛ صندوق پیامک را دوباره بخوانید",
                onClick = onImportSms
            )
        )
    }
    riskyBudget?.let { budget ->
        val over = budget.ratio >= 1.0
        val remaining = if (amountsVisible && !over) {
            " · ${MoneyFormatter.fullToman(budget.remainingToman.coerceAtLeast(0L))} مانده"
        } else ""
        add(
            HomeAlert(
                icon = Icons.Rounded.TrackChanges,
                tone = if (over) FinanceTone.ERROR else FinanceTone.WARNING,
                title = if (over) "بودجه ${budget.category} از سقف گذشت" else "بودجه ${budget.category} نزدیک سقف است",
                body = "${MoneyFormatter.percent(budget.ratio * 100)} مصرف شده$remaining",
                onClick = onOpenAnalytics
            )
        )
    }
    anomaly?.let { item ->
        add(
            HomeAlert(
                icon = Icons.Rounded.WarningAmber,
                tone = FinanceTone.WARNING,
                title = "هزینه غیرعادی در ${item.identity}",
                body = "${privateAmount(amountsVisible, MoneyFormatter.fullToman(item.amountToman))} · حدود ${MoneyFormatter.oneDecimal(item.multiplier)} برابر معمول",
                onClick = onOpenAnalytics
            )
        )
    }
}

@Composable
private fun HomeAlerts(alerts: List<HomeAlert>) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(0.dp)
    ) {
        alerts.forEachIndexed { index, alert ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = alert.onClick)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = FinanceSpacing.md, vertical = FinanceSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FinanceIconTile(icon = alert.icon, contentDescription = null, tone = alert.tone)
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(alert.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    Text(
                        alert.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (index < alerts.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FinanceSpacing.md),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun HomeSectionTitle(
    title: String,
    trailing: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = FinanceSpacing.sectionHorizontal),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = FinanceSpacing.xs, vertical = FinanceSpacing.sm),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HomeAccountsRow(accounts: List<AccountSummary>, amountsVisible: Boolean) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
    ) {
        items(accounts, key = { it.key }) { account ->
            FinanceCard(
                modifier = Modifier.width(164.dp),
                contentPadding = PaddingValues(FinanceSpacing.md)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(FinanceSpacing.xs))
                    Column {
                        Text(account.bankName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            MoneyFormatter.toPersianDigits(account.maskedAccount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(FinanceSpacing.sm))
                Text(
                    privateAmount(amountsVisible, MoneyFormatter.fullToman(account.balanceToman)),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (account.balanceUpdatedAt > 0L) {
                    Text(
                        "مانده پیامک · ${homeSyncTimeLabel(account.balanceUpdatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class HomeQuickAction(
    val label: String,
    val icon: ImageVector,
    val badge: Int?,
    val onClick: () -> Unit
)

@Composable
private fun HomeQuickActions(
    pendingCount: Int,
    onImportSms: () -> Unit,
    onReview: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenWealth: () -> Unit
) {
    val actions = listOf(
        HomeQuickAction("ورود پیامک", Icons.Rounded.CloudDownload, null, onImportSms),
        HomeQuickAction("بررسی", Icons.AutoMirrored.Rounded.ReceiptLong, pendingCount.takeIf { it > 0 }, onReview),
        HomeQuickAction("بودجه", Icons.Rounded.InsertChart, null, onOpenAnalytics),
        HomeQuickAction("اهداف", Icons.Rounded.Flag, null, onOpenWealth)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        actions.forEach { action ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClick = action.onClick)
                    .padding(vertical = FinanceSpacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = MaterialTheme.shapes.large,
                        color = FinanceThemeTokens.colors.elevatedCard,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    action.badge?.let { count ->
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error
                        ) {
                            Text(
                                MoneyFormatter.toPersianDigits(count.coerceAtMost(99).toString()),
                                modifier = Modifier.padding(horizontal = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    action.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HomeBudgetsCard(
    monthLabel: String,
    budgets: List<BudgetProgress>,
    amountsVisible: Boolean,
    onOpenAll: () -> Unit
) {
    val semantic = FinanceThemeTokens.colors
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(start = FinanceSpacing.md, end = FinanceSpacing.md, bottom = FinanceSpacing.md, top = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                "بودجه‌های ${monthLabel.substringBefore(' ')}",
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "همه",
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onOpenAll)
                    .padding(horizontal = FinanceSpacing.xs, vertical = FinanceSpacing.sm),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        budgets.forEachIndexed { index, budget ->
            if (index > 0) Spacer(Modifier.height(FinanceSpacing.md))
            val over = budget.ratio >= 1.0
            val near = budget.ratio >= 0.85
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(budget.category, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = when {
                        over -> "${MoneyFormatter.percent(budget.ratio * 100)} · از سقف گذشت"
                        near -> "${MoneyFormatter.percent(budget.ratio * 100)} · نزدیک سقف"
                        amountsVisible -> "${MoneyFormatter.compactToman(budget.spentToman)} از ${MoneyFormatter.compactToman(budget.limitToman)}"
                        else -> MoneyFormatter.percent(budget.ratio * 100)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (near) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (near) semantic.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { budget.ratio.coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinanceSizes.progressHeight),
                color = if (near) semantic.expense else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
    }
}

@Composable
private fun HomeUpcomingCard(
    payments: List<RecurringExpensePrediction>,
    today: LocalDate,
    amountsVisible: Boolean
) {
    val total = payments.sumOf { it.averageAmountToman }
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(start = FinanceSpacing.md, end = FinanceSpacing.md, bottom = FinanceSpacing.sm, top = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(
                "پرداخت‌های پیش رو",
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "۱۰ روز آینده" + if (amountsVisible) " · ${MoneyFormatter.compactToman(total)}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        payments.forEach { payment ->
            val (day, month) = PersianDateFormatter.shortDayMonth(today.plusDays(payment.daysUntilNext))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .size(FinanceSizes.iconTile)
                        .clip(MaterialTheme.shapes.medium)
                        .background(FinanceThemeTokens.colors.transferContainer),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(day, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(month, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(payment.identity, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (payment.daysUntilNext) {
                            0L -> "امروز"
                            1L -> "فردا"
                            else -> "${MoneyFormatter.toPersianDigits(payment.daysUntilNext.toString())} روز دیگر"
                        } + " · تخمین از ${MoneyFormatter.toPersianDigits(payment.occurrenceCount.toString())} پرداخت قبلی",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    privateAmount(amountsVisible, MoneyFormatter.compactToman(payment.averageAmountToman)),
                    style = MaterialTheme.typography.titleSmall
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
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                actionLabel = "ورود پیامک‌ها",
                onAction = onImportSms,
                compact = true
            )
        }
        return
    }

    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(vertical = FinanceSpacing.xxs)
    ) {
        transactions.forEachIndexed { index, transaction ->
            FinanceTransactionRow(
                tx = transaction,
                modifier = Modifier.clickable { onOpenTransaction(transaction) },
                amountsVisible = amountsVisible,
                embedded = true
            )
            if (index < transactions.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FinanceSpacing.md),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

private fun privateAmount(visible: Boolean, value: String): String =
    if (visible) value else MoneyFormatter.maskedToman()

/** Grouped Persian digits with an explicit sign; the unit is rendered separately. */
private fun signedGrouped(amount: Long): String {
    val digits = MoneyFormatter.fullToman(abs(amount)).removeSuffix(" تومان")
    return when {
        amount < 0L -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, digits)
        amount > 0L -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, digits)
        else -> digits
    }
}
