package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

@Composable
internal fun NetWorthHero(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    val semantic = FinanceThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        shape = RoundedCornerShape(28.dp),
        color = semantic.hero
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(0.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = androidx.compose.ui.graphics.Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinanceSpacing.xl)
                ) {
                    Text(
                        "ارزش خالص فعلی",
                        color = semantic.onHeroMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        privateSignedToman(wealth.netWorthToman, amountsVisible),
                        color = semantic.onHero,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    Text(
                        "دارایی و طلب ${privateCompactToman(wealth.grossAssetsToman, amountsVisible)} · بدهی ${privateCompactToman(wealth.liabilitiesToman, amountsVisible)}",
                        color = semantic.onHeroMuted,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    val health = WealthAnalytics.healthLevel(wealth)
                    FinanceStatusPill(
                        text = when (health) {
                            WealthHealthLevel.HEALTHY -> "ساختار مالی متعادل"
                            WealthHealthLevel.WATCH -> "بدهی نیازمند توجه"
                            WealthHealthLevel.HIGH_RISK -> "ریسک بدهی بالا"
                        },
                        icon = when (health) {
                            WealthHealthLevel.HEALTHY -> Icons.Rounded.CheckCircle
                            WealthHealthLevel.WATCH -> Icons.Rounded.Info
                            WealthHealthLevel.HIGH_RISK -> Icons.Rounded.WarningAmber
                        },
                        tone = when (health) {
                            WealthHealthLevel.HEALTHY -> FinanceTone.SUCCESS
                            WealthHealthLevel.WATCH -> FinanceTone.WARNING
                            WealthHealthLevel.HIGH_RISK -> FinanceTone.ERROR
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun WealthHealthCard(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    val level = WealthAnalytics.healthLevel(wealth)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = when (level) {
                    WealthHealthLevel.HEALTHY -> Icons.Rounded.TrendingUp
                    WealthHealthLevel.WATCH -> Icons.Rounded.Info
                    WealthHealthLevel.HIGH_RISK -> Icons.Rounded.WarningAmber
                },
                contentDescription = null,
                tone = when (level) {
                    WealthHealthLevel.HEALTHY -> FinanceTone.SUCCESS
                    WealthHealthLevel.WATCH -> FinanceTone.WARNING
                    WealthHealthLevel.HIGH_RISK -> FinanceTone.ERROR
                }
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("سلامت ارزش خالص", fontWeight = FontWeight.Black)
                Text(
                    text = when (level) {
                        WealthHealthLevel.HEALTHY -> "بدهی ثبت‌شده نسبت به دارایی‌ها در محدوده کم‌ریسک است."
                        WealthHealthLevel.WATCH -> "حدود یک‌چهارم یا بیشتر از دارایی‌ها معادل بدهی است؛ روند را ماهانه بررسی کن."
                        WealthHealthLevel.HIGH_RISK -> "بدهی نسبت به دارایی بالاست یا ارزش خالص منفی شده؛ کاهش تعهدات را در اولویت قرار بده."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        HorizontalDivider()
        Spacer(Modifier.height(FinanceSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
            HealthMetric(
                label = "نسبت بدهی به دارایی",
                value = MoneyFormatter.percent(wealth.debtToAssetsRatio * 100),
                modifier = Modifier.weight(1f)
            )
            HealthMetric(
                label = "پوشش بدهی با بانک",
                value = wealth.bankDebtCoverageRatio?.let { ratio ->
                    MoneyFormatter.percent(ratio * 100)
                } ?: "بدون بدهی",
                modifier = Modifier.weight(1f)
            )
        }
        if (wealth.excludedItemCount > 0) {
            Spacer(Modifier.height(FinanceSpacing.sm))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = FinanceThemeTokens.colors.softCard
            ) {
                Text(
                    text = "${MoneyFormatter.toPersianDigits(wealth.excludedItemCount.toString())} مورد به ارزش ${privateFullToman(wealth.excludedAmountToman, amountsVisible)} خارج از محاسبه است.",
                    modifier = Modifier.padding(FinanceSpacing.sm),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun HealthMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WealthMetrics(
    wealth: WealthSummary,
    amountsVisible: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        val narrow = maxWidth < 340.dp
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                WealthMetric("موجودی بانک‌ها", wealth.bankLiquidityToman, amountsVisible)
                WealthMetric("دارایی دستی", wealth.manualAssetsToman, amountsVisible)
                WealthMetric("طلب‌ها", wealth.receivablesToman, amountsVisible)
                WealthMetric(
                    "بدهی‌ها",
                    wealth.liabilitiesToman,
                    amountsVisible,
                    danger = wealth.liabilitiesToman > 0L
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    WealthMetric(
                        "موجودی بانک‌ها",
                        wealth.bankLiquidityToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                    WealthMetric(
                        "دارایی دستی",
                        wealth.manualAssetsToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    WealthMetric(
                        "طلب‌ها",
                        wealth.receivablesToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f)
                    )
                    WealthMetric(
                        "بدهی‌ها",
                        wealth.liabilitiesToman,
                        amountsVisible,
                        modifier = Modifier.weight(1f),
                        danger = wealth.liabilitiesToman > 0L
                    )
                }
            }
        }
    }
}

@Composable
internal fun WealthMetric(
    label: String,
    amount: Long,
    amountsVisible: Boolean,
    modifier: Modifier = Modifier,
    danger: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = FinanceThemeTokens.colors.softCard
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.sm)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                privateCompactToman(amount, amountsVisible),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun WealthAccountCard(
    account: AccountSummary,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.bankName, fontWeight = FontWeight.Black)
                Text(
                    "${account.maskedAccount} · به‌روزرسانی ${PersianDateFormatter.dayLabel(
                        Instant.ofEpochMilli(account.balanceUpdatedAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    )}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                privateSignedToman(account.balanceToman, amountsVisible),
                modifier = Modifier.widthIn(max = 150.dp),
                fontWeight = FontWeight.Black,
                color = if (account.balanceToman < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        Text(
            "این ماه ورودی ${privateCompactToman(account.monthIncomeToman, amountsVisible)} · خروجی ${privateCompactToman(account.monthExpenseToman, amountsVisible)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WealthBreakdownChart(
    wealth: WealthSummary,
    amountsVisible: Boolean = true
) {
    val maxValue = (wealth.breakdown.maxOfOrNull { it.amountToman } ?: 1L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
        wealth.breakdown.take(10).forEach { item ->
            val liability = item.kind == "LIABILITY"
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        privateFullToman(item.amountToman, amountsVisible),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(FinanceSpacing.xxs))
                LinearProgressIndicator(
                    progress = {
                        (item.amountToman.toDouble() / maxValue.toDouble())
                            .coerceIn(0.0, 1.0)
                            .toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinanceSizes.progressHeight),
                    color = if (liability) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun WealthTransferCard(
    transfer: InternalTransferMatch,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.SwapHoriz,
                contentDescription = null,
                tone = FinanceTone.INFO
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("${transfer.fromBank} ← ${transfer.toBank}", fontWeight = FontWeight.Black)
                Text(
                    "انتقال داخلی · اطمینان ${MoneyFormatter.percent(transfer.confidence * 100)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    privateFullToman(transfer.amountToman, amountsVisible),
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (transfer.feeToman > 0L) {
                    Text(
                        "کارمزد ${privateFullToman(transfer.feeToman, amountsVisible)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun WealthOverviewEmptyState(
    onAddItem: () -> Unit,
    onAddGoal: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FinanceIconTile(
                icon = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text("تصویر مالی هنوز کامل نیست", fontWeight = FontWeight.Black)
            Text(
                "یک دارایی یا هدف اضافه کن؛ حساب‌های بانکی با پیامک دارای مانده به‌صورت خودکار ظاهر می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                Button(onClick = onAddItem, modifier = Modifier.weight(1f)) {
                    Text("ثبت دارایی")
                }
                OutlinedButton(onClick = onAddGoal, modifier = Modifier.weight(1f)) {
                    Text("ساخت هدف")
                }
            }
        }
    }
}

@Composable
internal fun FinanceNetWorthMiniCard(
    wealth: WealthSummary,
    onOpen: () -> Unit,
    amountsVisible: Boolean = true
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = onOpen
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.Savings,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "ارزش خالص",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    privateSignedToman(wealth.netWorthToman, amountsVisible),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "دارایی ${privateCompactToman(wealth.grossAssetsToman, amountsVisible)}",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "بدهی ${privateCompactToman(wealth.liabilitiesToman, amountsVisible)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (wealth.liabilitiesToman > 0L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
