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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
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
            color = MaterialTheme.colorScheme.primary,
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
                else -> MaterialTheme.colorScheme.primary
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalEditorSheet(
    existing: FinancialGoalEntity?,
    savedToman: Long,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, Long, Long?, String) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val today = remember { Instant.now().atZone(zone).toLocalDate() }
    val initialMonths = remember(existing?.id, existing?.targetDateAt) {
        existing?.targetDateAt?.let { target ->
            val targetDate = Instant.ofEpochMilli(target).atZone(zone).toLocalDate()
            max(
                1L,
                ceil(ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(1L) / 30.4375).toLong()
            ).toInt()
        }
    }
    val initialDeadlineMode = remember(initialMonths) {
        when (initialMonths) {
            null -> "NONE"
            3 -> "3"
            6 -> "6"
            12 -> "12"
            else -> "CUSTOM"
        }
    }

    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var category by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.category ?: GoalCategories.first())
    }
    var amount by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.targetAmountToman?.toString().orEmpty())
    }
    var priority by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.priority ?: "MEDIUM")
    }
    var deadlineMode by rememberSaveable(existing?.id) { mutableStateOf(initialDeadlineMode) }
    var customMonths by rememberSaveable(existing?.id) {
        mutableStateOf(initialMonths?.toString().orEmpty())
    }

    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val parsedCustomMonths = MoneyFormatter.toAsciiDigits(customMonths)
        .trim()
        .toIntOrNull()
        ?.takeIf { it in 1..240 }
    val selectedMonths = when (deadlineMode) {
        "3" -> 3
        "6" -> 6
        "12" -> 12
        "CUSTOM" -> parsedCustomMonths
        else -> null
    }
    val canSave = title.isNotBlank() && parsedAmount != null &&
        (deadlineMode != "CUSTOM" || parsedCustomMonths != null)
    val remaining = ((parsedAmount ?: 0L) - savedToman).coerceAtLeast(0L)
    val requiredMonthly = selectedMonths?.let { months ->
        if (remaining == 0L) 0L else ceil(remaining.toDouble() / months.toDouble()).toLong()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = FinanceSpacing.sectionHorizontal),
            verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
        ) {
            Text(
                text = if (existing == null) "هدف مالی جدید" else "ویرایش هدف",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "مبلغ، موعد و اولویت را طوری تنظیم کن که برنامه ماهانه قابل اجرا باشد.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("نام هدف") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("نوع هدف", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                items(GoalCategories) { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    )
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("مبلغ هدف (تومان)") },
                supportingText = {
                    parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Text("موعد هدف", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                items(
                    listOf(
                        "NONE" to "بدون موعد",
                        "3" to "۳ ماه",
                        "6" to "۶ ماه",
                        "12" to "۱۲ ماه",
                        "CUSTOM" to "سفارشی"
                    )
                ) { (value, label) ->
                    FilterChip(
                        selected = deadlineMode == value,
                        onClick = { deadlineMode = value },
                        label = { Text(label) }
                    )
                }
            }
            if (deadlineMode == "CUSTOM") {
                OutlinedTextField(
                    value = customMonths,
                    onValueChange = { customMonths = it },
                    label = { Text("تعداد ماه تا هدف") },
                    supportingText = {
                        if (customMonths.isNotBlank() && parsedCustomMonths == null) {
                            Text("عددی بین ۱ تا ۲۴۰ وارد کن")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text("اولویت", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                listOf("HIGH" to "زیاد", "MEDIUM" to "متوسط", "LOW" to "کم").forEach { (value, label) ->
                    FilterChip(
                        selected = priority == value,
                        onClick = { priority = value },
                        label = { Text(label) }
                    )
                }
            }

            if (requiredMonthly != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (remaining == 0L) {
                        FinanceThemeTokens.colors.successContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(FinanceSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (remaining == 0L) Icons.Rounded.CheckCircle else Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = if (remaining == 0L) {
                                FinanceThemeTokens.colors.onSuccessContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Spacer(Modifier.width(FinanceSpacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (remaining == 0L) "این هدف با پس‌انداز فعلی تکمیل است" else "پیشنهاد پس‌انداز ماهانه",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (remaining > 0L) {
                                Text(
                                    text = MoneyFormatter.fullToman(requiredMonthly),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            Button(
                enabled = canSave,
                onClick = {
                    val targetDate = when {
                        selectedMonths == null -> null
                        deadlineMode == initialDeadlineMode &&
                            selectedMonths == initialMonths &&
                            existing?.targetDateAt != null -> existing.targetDateAt
                        else -> today.plusMonths(selectedMonths.toLong())
                            .atStartOfDay(zone)
                            .toInstant()
                            .toEpochMilli()
                    }
                    onSave(
                        existing?.id,
                        title,
                        category,
                        parsedAmount ?: 0L,
                        targetDate,
                        priority
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (existing == null) "ساخت هدف" else "ذخیره تغییرات")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("انصراف")
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalMovementSheet(
    goal: GoalProgress,
    withdrawing: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, String?) -> Unit
) {
    var amount by rememberSaveable(goal.goal.id, withdrawing) { mutableStateOf("") }
    var note by rememberSaveable(goal.goal.id, withdrawing) { mutableStateOf("") }
    val parsed = MoneyFormatter.parseTomanInput(amount)
    val maxAvailable = goal.savedToman
    val validAmount = parsed != null && parsed > 0L &&
        (!withdrawing || parsed <= maxAvailable)
    val quickAmounts = remember(goal.goal.id, withdrawing, goal.remainingToman, maxAvailable) {
        buildList {
            add(100_000L)
            add(500_000L)
            add(1_000_000L)
            if (withdrawing && maxAvailable > 0L) add(maxAvailable)
            if (!withdrawing && goal.remainingToman > 0L) add(goal.remainingToman)
        }.filter { value ->
            value > 0L && (!withdrawing || value <= maxAvailable)
        }.distinct().sorted()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = FinanceSpacing.sectionHorizontal),
            verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
        ) {
            Text(
                text = if (withdrawing) "برداشت از ${goal.goal.title}" else "واریز به ${goal.goal.title}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                text = if (withdrawing) {
                    "موجودی قابل برداشت: ${MoneyFormatter.fullToman(maxAvailable)}"
                } else {
                    "تا هدف: ${MoneyFormatter.fullToman(goal.remainingToman)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (quickAmounts.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                    items(quickAmounts) { value ->
                        FilterChip(
                            selected = parsed == value,
                            onClick = { amount = value.toString() },
                            label = {
                                Text(
                                    when {
                                        withdrawing && value == maxAvailable -> "کل موجودی"
                                        !withdrawing && value == goal.remainingToman -> "کل باقی‌مانده"
                                        else -> MoneyFormatter.compactToman(value)
                                    }
                                )
                            }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("مبلغ (تومان)") },
                supportingText = {
                    when {
                        parsed != null && withdrawing && parsed > maxAvailable -> {
                            Text("مبلغ از موجودی هدف بیشتر است")
                        }
                        parsed != null -> Text(MoneyFormatter.fullToman(parsed))
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("یادداشت (اختیاری)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = validAmount,
                onClick = {
                    parsed?.let { value ->
                        onSave(if (withdrawing) -value else value, note.trim().takeIf { it.isNotEmpty() })
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (withdrawing) Icons.Rounded.Remove else Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(if (withdrawing) " ثبت برداشت" else " ثبت واریز")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("انصراف")
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalDetailsSheet(
    progress: GoalProgress,
    movements: List<GoalMovementEntity>,
    amountsVisible: Boolean,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onAddMoney: () -> Unit,
    onWithdrawMoney: () -> Unit,
    onEdit: () -> Unit,
    onTogglePause: () -> Unit,
    onDeleteGoal: () -> Unit,
    onDeleteMovement: (GoalMovementEntity) -> Unit
) {
    var confirmDeleteGoal by rememberSaveable(progress.goal.id) { mutableStateOf(false) }
    var pendingMovementDelete by remember { mutableStateOf<GoalMovementEntity?>(null) }
    val orderedMovements = remember(movements) { movements.sortedByDescending { it.occurredAt } }
    val status = goalTimelinePresentation(progress)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 720.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = FinanceSpacing.sectionHorizontal,
                    end = FinanceSpacing.sectionHorizontal,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
            ) {
                item {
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
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${progress.goal.category} · ${goalPriorityLabel(progress.goal.priority)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FinanceStatusPill(
                            text = status.label,
                            icon = status.icon,
                            tone = status.tone
                        )
                    }
                }

                item {
                    FinanceCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "پیشرفت هدف",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = MoneyFormatter.percent(progress.progress * 100),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = privateFullToman(progress.savedToman, amountsVisible),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(FinanceSpacing.sm))
                        LinearProgressIndicator(
                            progress = { progress.progress.coerceIn(0.0, 1.0).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(FinanceSizes.progressHeight),
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
                        )
                        Spacer(Modifier.height(FinanceSpacing.xs))
                        Text(
                            text = "هدف ${privateFullToman(progress.goal.targetAmountToman, amountsVisible)} · باقی‌مانده ${privateFullToman(progress.remainingToman, amountsVisible)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                    }
                }

                item {
                    GoalDetailMetrics(progress, amountsVisible)
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                        Button(
                            onClick = onAddMoney,
                            enabled = !progress.isCompleted && progress.goal.status != "PAUSED",
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" واریز")
                        }
                        OutlinedButton(
                            onClick = onWithdrawMoney,
                            enabled = progress.savedToman > 0L,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" برداشت")
                        }
                    }
                }

                item {
                    FinanceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "مدیریت هدف",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black
                            )
                            TextButton(onClick = onEdit) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" ویرایش")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                            OutlinedButton(
                                onClick = onTogglePause,
                                enabled = !progress.isCompleted,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (progress.goal.status == "PAUSED") Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(if (progress.goal.status == "PAUSED") " ادامه هدف" else " توقف موقت")
                            }
                            TextButton(
                                onClick = { confirmDeleteGoal = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(" حذف هدف", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "گردش هدف",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${MoneyFormatter.toPersianDigits(orderedMovements.size.toString())} واریز یا برداشت ثبت‌شده",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (orderedMovements.isEmpty()) {
                    item {
                        FinanceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FinanceIconTile(
                                    icon = Icons.Rounded.Savings,
                                    contentDescription = null,
                                    tone = FinanceTone.NEUTRAL
                                )
                                Spacer(Modifier.height(FinanceSpacing.sm))
                                Text("هنوز گردشی ثبت نشده", fontWeight = FontWeight.Black)
                                Text(
                                    "اولین واریز را ثبت کن تا روند هدف قابل اندازه‌گیری شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(orderedMovements, key = { it.id }) { movement ->
                        GoalMovementRow(
                            movement = movement,
                            amountsVisible = amountsVisible,
                            onDelete = { pendingMovementDelete = movement }
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(FinanceSpacing.sm)
            )
        }
    }

    if (confirmDeleteGoal) {
        AlertDialog(
            onDismissRequest = { confirmDeleteGoal = false },
            title = { Text("حذف «${progress.goal.title}»؟") },
            text = {
                Text("هدف و گردش‌های آن به‌صورت قابل بازگردانی حذف می‌شوند و روی تراکنش‌های بانکی اثری ندارد.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteGoal = false
                        onDeleteGoal()
                    }
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteGoal = false }) { Text("انصراف") }
            }
        )
    }

    pendingMovementDelete?.let { movement ->
        AlertDialog(
            onDismissRequest = { pendingMovementDelete = null },
            title = { Text("حذف این گردش؟") },
            text = {
                Text(
                    if (movement.amountToman > 0L) {
                        "این واریز از موجودی هدف کم می‌شود."
                    } else {
                        "این برداشت از سابقه حذف و مبلغ آن به موجودی هدف برمی‌گردد."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingMovementDelete = null
                        onDeleteMovement(movement)
                    }
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMovementDelete = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun GoalDetailMetrics(
    progress: GoalProgress,
    amountsVisible: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            GoalMetricCard(
                label = "پیشنهاد ماهانه",
                value = if (progress.requiredMonthlyToman > 0L) {
                    privateCompactToman(progress.requiredMonthlyToman, amountsVisible)
                } else {
                    "نیاز ندارد"
                },
                icon = Icons.Rounded.Schedule,
                modifier = Modifier.weight(1f)
            )
            GoalMetricCard(
                label = "میانگین واریز",
                value = if (progress.averageMonthlyContributionToman > 0L) {
                    privateCompactToman(progress.averageMonthlyContributionToman, amountsVisible)
                } else {
                    "هنوز ندارد"
                },
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            GoalMetricCard(
                label = "موعد",
                value = progress.goal.targetDateAt?.let { timestamp ->
                    PersianDateFormatter.format(
                        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
                    )
                } ?: "بدون موعد",
                icon = Icons.Rounded.Event,
                modifier = Modifier.weight(1f)
            )
            GoalMetricCard(
                label = "برآورد تکمیل",
                value = progress.projectedCompletionAt?.let { timestamp ->
                    PersianDateFormatter.format(
                        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
                    )
                } ?: "داده کافی نیست",
                icon = Icons.Rounded.CalendarMonth,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GoalMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = FinanceThemeTokens.colors.softCard
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.sm)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(FinanceSpacing.xs))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GoalMovementRow(
    movement: GoalMovementEntity,
    amountsVisible: Boolean,
    onDelete: () -> Unit
) {
    val deposit = movement.amountToman > 0L
    FinanceCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = if (deposit) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                contentDescription = null,
                tone = if (deposit) FinanceTone.SUCCESS else FinanceTone.WARNING
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (deposit) "واریز به هدف" else "برداشت از هدف",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = buildString {
                        append(PersianDateFormatter.format(
                            Instant.ofEpochMilli(movement.occurredAt)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                        ))
                        append(" · ")
                        append(PersianDateFormatter.timeLabel(movement.occurredAt))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                movement.note?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = buildString {
                        if (amountsVisible) {
                            append(if (deposit) "+ " else "− ")
                            append(MoneyFormatter.fullToman(kotlin.math.abs(movement.amountToman)))
                        } else {
                            append(MoneyFormatter.maskedToman())
                        }
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = if (deposit) FinanceThemeTokens.colors.income else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(FinanceSizes.minTouchTarget)
                        .semantics { contentDescription = "حذف گردش" }
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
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

private data class GoalTimelinePresentation(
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

private fun goalTimelinePresentation(progress: GoalProgress): GoalTimelinePresentation = when (progress.timelineState) {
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
        if (progress.isOnTrack) Icons.AutoMirrored.Rounded.TrendingUp else Icons.Rounded.Schedule,
        if (progress.isOnTrack) FinanceTone.INFO else FinanceTone.WARNING
    )
    GoalTimelineState.NO_DEADLINE -> GoalTimelinePresentation(
        "بدون موعد",
        Icons.Rounded.Flag,
        FinanceTone.NEUTRAL
    )
}

private fun goalScheduleText(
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

private fun goalPriorityLabel(priority: String): String = when (priority) {
    "HIGH" -> "اولویت زیاد"
    "LOW" -> "اولویت کم"
    else -> "اولویت متوسط"
}

internal fun goalIcon(category: String): ImageVector = when {
    category.contains("اضطراری") -> Icons.Rounded.Savings
    category.contains("خودرو") -> Icons.Rounded.DirectionsCar
    category.contains("خانه") -> Icons.Rounded.Home
    category.contains("سفر") -> Icons.Rounded.Flight
    category.contains("سرمایه") -> Icons.AutoMirrored.Rounded.TrendingUp
    category.contains("بدهی") -> Icons.Rounded.CreditCard
    category.contains("آموزش") -> Icons.Rounded.School
    else -> Icons.Rounded.Flag
}
