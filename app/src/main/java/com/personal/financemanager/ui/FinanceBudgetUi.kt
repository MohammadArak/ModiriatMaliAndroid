@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.personal.financemanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens

@Composable
internal fun FinanceBudgetOverviewCard(
    overview: BudgetOverview,
    amountsVisible: Boolean,
    onAddBudget: () -> Unit
) {
    val tone = when {
        overview.exceededCount > 0 || overview.projectedOverrunToman > 0L -> FinanceTone.ERROR
        overview.watchCount > 0 -> FinanceTone.WARNING
        overview.activeCount > 0 -> FinanceTone.SUCCESS
        else -> FinanceTone.NEUTRAL
    }
    val statusText = when {
        overview.activeCount == 0 -> "هنوز بودجه فعالی نداری"
        overview.exceededCount > 0 -> "${MoneyFormatter.toPersianDigits(overview.exceededCount.toString())} بودجه در خطر عبور"
        overview.watchCount > 0 -> "${MoneyFormatter.toPersianDigits(overview.watchCount.toString())} بودجه نیازمند توجه"
        else -> "بودجه‌ها در مسیر مناسب‌اند"
    }

    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.Savings,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("کنترل بودجه ماه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(onClick = onAddBudget) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" افزودن")
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BudgetOverviewMetric(
                label = "مجموع سقف",
                value = financeAmountText(overview.totalLimitToman, amountsVisible, compact = true),
                modifier = Modifier.weight(1f)
            )
            BudgetOverviewMetric(
                label = "خرج فعلی",
                value = financeAmountText(overview.spentToman, amountsVisible, compact = true),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        BudgetOverviewMetric(
            label = "پیش‌بینی پایان ماه",
            value = financeAmountText(overview.projectedToman, amountsVisible),
            modifier = Modifier.fillMaxWidth()
        )

        if (overview.activeCount > 0 && amountsVisible) {
            Spacer(Modifier.height(13.dp))
            LinearProgressIndicator(
                progress = {
                    if (overview.totalLimitToman <= 0L) 0f
                    else (overview.spentToman.toDouble() / overview.totalLimitToman.toDouble())
                        .coerceIn(0.0, 1.0)
                        .toFloat()
                },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = when (tone) {
                    FinanceTone.ERROR -> MaterialTheme.colorScheme.error
                    FinanceTone.WARNING -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
            )
        }

        Spacer(Modifier.height(11.dp))
        FinanceStatusPill(
            text = when {
                !amountsVisible -> "جزئیات مبلغ مخفی است"
                overview.projectedOverrunToman > 0L -> "احتمال عبور ${MoneyFormatter.fullToman(overview.projectedOverrunToman)}"
                overview.activeCount > 0 -> "${MoneyFormatter.fullToman(overview.remainingToman)} از سقف‌ها باقی مانده"
                else -> "با یک بودجه کوچک شروع کن"
            },
            icon = when (tone) {
                FinanceTone.ERROR, FinanceTone.WARNING -> Icons.Rounded.WarningAmber
                FinanceTone.SUCCESS -> Icons.Rounded.CheckCircle
                else -> Icons.Rounded.Lightbulb
            },
            tone = tone
        )
    }
}

@Composable
private fun BudgetOverviewMetric(label: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun FinanceBudgetSuggestions(
    suggestions: List<BudgetSuggestion>,
    amountsVisible: Boolean,
    onApply: (BudgetSuggestion) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { suggestion ->
            FinanceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                containerColor = FinanceThemeTokens.colors.infoContainer,
                borderColor = FinanceThemeTokens.colors.onInfoContainer.copy(alpha = 0.14f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FinanceIconTile(
                        icon = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tone = FinanceTone.INFO
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(suggestion.category, fontWeight = FontWeight.ExtraBold)
                        Text(
                            suggestion.basisLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = FinanceThemeTokens.colors.onInfoContainer
                        )
                        Text(
                            if (amountsVisible) {
                                "سقف پیشنهادی ${MoneyFormatter.fullToman(suggestion.recommendedLimitToman)}"
                            } else {
                                "سقف پیشنهادی مخفی است"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = FinanceThemeTokens.colors.onInfoContainer
                        )
                    }
                    OutlinedButton(onClick = { onApply(suggestion) }) {
                        Text("بررسی")
                    }
                }
            }
        }
    }
}

@Composable
internal fun FinanceBudgetEmptyState(onAddBudget: () -> Unit) {
    FinancePanel {
        FinanceEmptyState(
            title = "هنوز بودجه‌ای تعریف نشده",
            description = "برای خوراک، خرید یا هر دسته مهم یک سقف ماهانه بگذار؛ برنامه قبل از عبور هشدار می‌دهد.",
            icon = Icons.Rounded.Savings,
            actionLabel = "ساخت اولین بودجه",
            onAction = onAddBudget,
            compact = true
        )
    }
}

@Composable
internal fun FinanceBudgetManagerCard(
    budget: BudgetEntity,
    progress: BudgetProgress,
    amountsVisible: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tone = when {
        !budget.enabled -> FinanceTone.NEUTRAL
        progress.health == BudgetHealth.EXCEEDED -> FinanceTone.ERROR
        progress.health == BudgetHealth.WATCH -> FinanceTone.WARNING
        else -> FinanceTone.SUCCESS
    }
    val status = when {
        !budget.enabled -> "غیرفعال"
        progress.health == BudgetHealth.EXCEEDED && progress.ratio >= 1.0 -> "سقف رد شده"
        progress.health == BudgetHealth.EXCEEDED -> "احتمال عبور"
        progress.health == BudgetHealth.WATCH -> "نیازمند توجه"
        else -> "در مسیر"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = FinanceThemeTokens.colors.elevatedCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(budget.category, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (amountsVisible) "سقف ${MoneyFormatter.fullToman(budget.monthlyLimitToman)}" else "سقف مخفی است",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FinanceStatusPill(
                    text = status,
                    icon = when (tone) {
                        FinanceTone.ERROR, FinanceTone.WARNING -> Icons.Rounded.WarningAmber
                        FinanceTone.SUCCESS -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.Savings
                    },
                    tone = tone
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (budget.enabled) "هشدار فعال" else "هشدار خاموش",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(checked = budget.enabled, onCheckedChange = onToggle)
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "ویرایش بودجه")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف بودجه")
                }
            }

            if (budget.enabled) {
                if (amountsVisible) {
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { progress.ratio.coerceIn(0.0, 1.0).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = when (tone) {
                            FinanceTone.ERROR -> MaterialTheme.colorScheme.error
                            FinanceTone.WARNING -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(9.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BudgetCardFact(
                        "مصرف فعلی",
                        financeAmountText(progress.spentToman, amountsVisible, compact = true),
                        Modifier.weight(1f)
                    )
                    BudgetCardFact(
                        "پیش‌بینی ماه",
                        financeAmountText(progress.projectedToman, amountsVisible, compact = true),
                        Modifier.weight(1f)
                    )
                }
                if (amountsVisible && progress.projectedToman > progress.limitToman) {
                    Spacer(Modifier.height(9.dp))
                    Text(
                        "با روند فعلی حدود ${MoneyFormatter.fullToman(progress.projectedToman - progress.limitToman)} از سقف عبور می‌کنی. سقف پیشنهادی: ${MoneyFormatter.fullToman(progress.recommendedLimitToman)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    "محاسبه مصرف ادامه دارد، اما هشدار و وضعیت ریسک این بودجه نمایش داده نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BudgetCardFact(title: String, value: String, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
internal fun FinanceBudgetEditorSheet(
    existing: BudgetEntity?,
    initialCategory: String?,
    initialAmountToman: Long?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    val defaultCategory = existing?.category
        ?: initialCategory
        ?: FinanceCategories.first { it != "انتقال" }
    var category by remember(existing?.category, initialCategory) { mutableStateOf(defaultCategory) }
    var customCategory by remember(existing?.category, initialCategory) {
        mutableStateOf(
            defaultCategory.takeIf { it !in FinanceCategories }.orEmpty()
        )
    }
    var amount by remember(existing?.monthlyLimitToman, initialAmountToman) {
        mutableStateOf((existing?.monthlyLimitToman ?: initialAmountToman)?.toString().orEmpty())
    }
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val effectiveCategory = customCategory.trim().takeIf { it.isNotEmpty() } ?: category
    val canSave = effectiveCategory.isNotBlank() && parsedAmount != null
    val quickAmounts = listOf(1_000_000L, 3_000_000L, 5_000_000L, 10_000_000L)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                if (existing == null) "بودجه ماهانه جدید" else "ویرایش بودجه ${existing.category}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                "سقف را به تومان وارد کن. مصرف واقعی و پیش‌بینی پایان ماه جداگانه نمایش داده می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            if (existing == null) {
                Text("دسته هزینه", fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(7.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FinanceCategories.filter { it != "انتقال" }.forEach { item ->
                        FilterChip(
                            selected = customCategory.isBlank() && category == item,
                            onClick = {
                                category = item
                                customCategory = ""
                            },
                            label = { Text(item) }
                        )
                    }
                }
                Spacer(Modifier.height(9.dp))
                OutlinedTextField(
                    value = customCategory,
                    onValueChange = { customCategory = it },
                    label = { Text("یا نام دسته سفارشی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "دسته: ${existing.category}",
                        modifier = Modifier.padding(13.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("سقف ماهانه (تومان)") },
                supportingText = {
                    parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text("مبلغ‌های سریع", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickAmounts.forEach { value ->
                    FilterChip(
                        selected = parsedAmount == value,
                        onClick = { amount = value.toString() },
                        label = { Text(MoneyFormatter.compactToman(value)) }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("انصراف")
                }
                Button(
                    onClick = { parsedAmount?.let { onSave(effectiveCategory, it) } },
                    enabled = canSave,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("ذخیره بودجه")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
