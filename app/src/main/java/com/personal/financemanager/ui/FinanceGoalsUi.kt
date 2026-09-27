package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max

internal val GoalCategories = listOf(
    "صندوق اضطراری",
    "خرید خودرو",
    "خانه",
    "سفر",
    "سرمایه‌گذاری",
    "تسویه بدهی",
    "آموزش",
    "سایر"
)

@Composable
internal fun GoalPortfolioSummary(
    portfolio: GoalPortfolio,
    amountsVisible: Boolean
) {
    val ratio = if (portfolio.totalTargetsToman > 0L) {
        portfolio.totalFundedTargetToman.toDouble() / portfolio.totalTargetsToman.toDouble()
    } else {
        0.0
    }
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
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
                    text = "پیشرفت کل هدف‌ها",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.74f)
                )
                Text(
                    text = privateFullToman(portfolio.totalSavedToman, amountsVisible),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            ) {
                Text(
                    text = MoneyFormatter.percent(ratio * 100),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinanceSizes.progressHeight),
            color = FinanceThemeTokens.colors.gold,
            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
        )
        Spacer(Modifier.height(FinanceSpacing.xs))
        Text(
            text = buildString {
                append("از مجموع ")
                append(privateFullToman(portfolio.totalTargetsToman, amountsVisible))
                append(" · ")
                append(MoneyFormatter.toPersianDigits(portfolio.activeCount.toString()))
                append(" فعال")
                if (portfolio.overdueCount > 0) {
                    append(" · ")
                    append(MoneyFormatter.toPersianDigits(portfolio.overdueCount.toString()))
                    append(" عقب‌افتاده")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f)
        )
    }
}

@Composable
internal fun GoalFilterRow(
    selected: GoalListFilter,
    portfolio: GoalPortfolio,
    onSelected: (GoalListFilter) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        items(GoalListFilter.entries) { filter ->
            val count = when (filter) {
                GoalListFilter.ACTIVE -> portfolio.activeCount
                GoalListFilter.OVERDUE -> portfolio.overdueCount
                GoalListFilter.PAUSED -> portfolio.pausedCount
                GoalListFilter.COMPLETED -> portfolio.completedCount
                GoalListFilter.ALL -> portfolio.goals.size
            }
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = {
                    Text("${filter.label} ${MoneyFormatter.toPersianDigits(count.toString())}")
                }
            )
        }
    }
}

@Composable
internal fun GoalCard(
    progress: GoalProgress,
    amountsVisible: Boolean,
    onOpen: () -> Unit,
    onAddMoney: () -> Unit
) {
    val status = goalTimelinePresentation(progress)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs),
        onClick = onOpen
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = goalIcon(progress.goal.category),
                contentDescription = null,
                tone = status.tone
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = progress.goal.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${progress.goal.category} · ${goalPriorityLabel(progress.goal.priority)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FinanceStatusPill(
                text = status.label,
                icon = status.icon,
                tone = status.tone
            )
        }

        Spacer(Modifier.height(FinanceSpacing.sm))
        LinearProgressIndicator(
            progress = { progress.progress.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinanceSizes.progressHeight),
            color = when (status.tone) {
                FinanceTone.ERROR -> MaterialTheme.colorScheme.error
                FinanceTone.WARNING -> FinanceThemeTokens.colors.onWarningContainer
                FinanceTone.SUCCESS -> FinanceThemeTokens.colors.income
                else -> FinanceThemeTokens.colors.gold
            },
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Spacer(Modifier.height(FinanceSpacing.xs))
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ذخیره‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = privateFullToman(progress.savedToman, amountsVisible),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (progress.isCompleted) "بیش از هدف" else "باقی‌مانده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = privateFullToman(
                        if (progress.isCompleted) {
                            (progress.savedToman - progress.goal.targetAmountToman).coerceAtLeast(0L)
                        } else {
                            progress.remainingToman
                        },
                        amountsVisible
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(FinanceSpacing.sm))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = FinanceThemeTokens.colors.softCard
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = FinanceSpacing.sm,
                    vertical = FinanceSpacing.xs
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (progress.goal.targetDateAt == null) Icons.Rounded.Flag else Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = status.iconColor()
                )
                Spacer(Modifier.width(FinanceSpacing.xs))
                Text(
                    text = goalScheduleText(progress, amountsVisible),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(FinanceSpacing.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            FilledTonalButton(
                onClick = onAddMoney,
                enabled = !progress.isCompleted && progress.goal.status != "PAUSED",
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" واریز")
            }
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.weight(1f)
            ) {
                Text("جزئیات و گردش")
            }
        }
    }
}

@Composable
internal fun GoalEmptyState(
    filter: GoalListFilter,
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
                icon = when (filter) {
                    GoalListFilter.COMPLETED -> Icons.Rounded.CheckCircle
                    GoalListFilter.PAUSED -> Icons.Rounded.PauseCircle
                    else -> Icons.Rounded.Flag
                },
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text(
                text = when (filter) {
                    GoalListFilter.ACTIVE -> "هدف فعالی نداری"
                    GoalListFilter.OVERDUE -> "هدف عقب‌افتاده‌ای نیست"
                    GoalListFilter.PAUSED -> "هدف متوقفی نداری"
                    GoalListFilter.COMPLETED -> "هنوز هدفی تکمیل نشده"
                    GoalListFilter.ALL -> "هنوز هدف مالی نداری"
                },
                fontWeight = FontWeight.Black
            )
            Text(
                text = if (filter == GoalListFilter.OVERDUE) {
                    "موعد هدف‌های فعال فعلاً تحت کنترل است."
                } else {
                    "صندوق اضطراری، سفر یا خرید مهم را به یک برنامه قابل پیگیری تبدیل کن."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (filter != GoalListFilter.OVERDUE) {
                Spacer(Modifier.height(FinanceSpacing.sm))
                OutlinedButton(onClick = onAddGoal) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" هدف جدید")
                }
            }
        }
    }
}

@Composable
internal fun FinanceGoalMiniCard(
    goal: GoalProgress,
    onOpen: () -> Unit,
    amountsVisible: Boolean = true
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(FinanceSpacing.md),
        onClick = onOpen
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = goalIcon(goal.goal.category),
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.size(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.goal.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = goal.goal.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = MoneyFormatter.percent(goal.progress * 100),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        LinearProgressIndicator(
            progress = { goal.progress.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinanceSizes.progressHeight),
            color = FinanceThemeTokens.colors.gold,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Spacer(Modifier.height(FinanceSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ذخیره‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = privateFullToman(goal.savedToman, amountsVisible),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.size(FinanceSpacing.sm))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "باقی‌مانده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = privateFullToman(goal.remainingToman, amountsVisible),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (goal.requiredMonthlyToman > 0L) {
            Spacer(Modifier.height(FinanceSpacing.sm))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = FinanceThemeTokens.colors.softCard
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = FinanceSpacing.sm,
                        vertical = FinanceSpacing.xs
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.size(FinanceSpacing.xs))
                    Text(
                        text = "پیشنهاد ماهانه: ${privateFullToman(goal.requiredMonthlyToman, amountsVisible)}",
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

internal data class GoalTimelinePresentation(
    val label: String,
    val icon: ImageVector,
    val tone: FinanceTone
) {
    @Composable
    fun iconColor() = when (tone) {
        FinanceTone.ERROR -> MaterialTheme.colorScheme.error
        FinanceTone.WARNING -> FinanceThemeTokens.colors.onWarningContainer
        FinanceTone.SUCCESS -> FinanceThemeTokens.colors.income
        else -> MaterialTheme.colorScheme.primary
    }
}

internal fun goalTimelinePresentation(progress: GoalProgress): GoalTimelinePresentation = when (progress.timelineState) {
    GoalTimelineState.COMPLETED -> GoalTimelinePresentation(
        "تکمیل",
        Icons.Rounded.CheckCircle,
        FinanceTone.SUCCESS
    )
    GoalTimelineState.PAUSED -> GoalTimelinePresentation(
        "متوقف",
        Icons.Rounded.PauseCircle,
        FinanceTone.NEUTRAL
    )
    GoalTimelineState.OVERDUE -> GoalTimelinePresentation(
        "عقب‌افتاده",
        Icons.Rounded.Schedule,
        FinanceTone.ERROR
    )
    GoalTimelineState.DUE_SOON -> GoalTimelinePresentation(
        "موعد نزدیک",
        Icons.Rounded.Event,
        FinanceTone.WARNING
    )
    GoalTimelineState.ON_TRACK -> GoalTimelinePresentation(
        if (progress.isOnTrack) "در مسیر" else "نیاز به جبران",
        if (progress.isOnTrack) Icons.Rounded.TrendingUp else Icons.Rounded.Schedule,
        if (progress.isOnTrack) FinanceTone.INFO else FinanceTone.WARNING
    )
    GoalTimelineState.NO_DEADLINE -> GoalTimelinePresentation(
        "بدون موعد",
        Icons.Rounded.Flag,
        FinanceTone.NEUTRAL
    )
}

internal fun goalScheduleText(
    progress: GoalProgress,
    amountsVisible: Boolean
): String = when {
    progress.isCompleted -> "هدف تکمیل شده؛ جزئیات گردش برای بررسی باقی می‌ماند."
    progress.goal.status == "PAUSED" -> "هدف موقتاً متوقف است؛ برای ادامه، آن را فعال کن."
    progress.timelineState == GoalTimelineState.OVERDUE -> {
        "${goalDaysLabel(progress.daysRemaining)} · ${privateFullToman(progress.remainingToman, amountsVisible)} باقی مانده"
    }
    progress.goal.targetDateAt != null -> {
        val target = PersianDateFormatter.format(
            Instant.ofEpochMilli(progress.goal.targetDateAt)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        )
        val monthly = if (progress.requiredMonthlyToman > 0L) {
            " · ماهانه ${privateCompactToman(progress.requiredMonthlyToman, amountsVisible)}"
        } else {
            ""
        }
        "موعد $target$monthly"
    }
    progress.averageMonthlyContributionToman > 0L -> {
        "میانگین واریز ماهانه ${privateCompactToman(progress.averageMonthlyContributionToman, amountsVisible)}"
    }
    else -> "بدون موعد؛ با اولین واریز، روند پیشرفت دقیق‌تر می‌شود."
}

internal fun goalPriorityLabel(priority: String): String = when (priority) {
    "HIGH" -> "اولویت زیاد"
    "LOW" -> "اولویت کم"
    else -> "اولویت متوسط"
}

internal fun goalIcon(category: String): ImageVector = when {
    category.contains("اضطراری") -> Icons.Rounded.Savings
    category.contains("خودرو") -> Icons.Rounded.DirectionsCar
    category.contains("خانه") -> Icons.Rounded.Home
    category.contains("سفر") -> Icons.Rounded.Flight
    category.contains("سرمایه") -> Icons.Rounded.TrendingUp
    category.contains("بدهی") -> Icons.Rounded.CreditCard
    category.contains("آموزش") -> Icons.Rounded.School
    else -> Icons.Rounded.Flag
}
