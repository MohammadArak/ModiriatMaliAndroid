package com.personal.financemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens

/** Monthly spending heat map: darker navy = heavier spending day. Tap a day for its total. */
@Composable
internal fun FinanceSpendingCalendarCard(
    transactions: List<TransactionEntity>,
    amountsVisible: Boolean
) {
    val calendar = remember(transactions) { buildSpendingCalendar(transactions) }
    var selectedDay by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = calendar.days.firstOrNull { it.dayOfMonth == selectedDay }
        ?: calendar.days.firstOrNull { it.isToday }
    val ramp = calendarRamp()

    FinancePanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                selected?.let { PersianDateFormatter.format(it.date) } ?: calendar.monthLabel,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                selected?.let {
                    when {
                        !amountsVisible -> MoneyFormatter.maskedToman()
                        it.isFuture -> "هنوز نرسیده"
                        it.expenseToman == 0L -> "بدون هزینه"
                        else -> MoneyFormatter.fullToman(it.expenseToman)
                    }
                }.orEmpty(),
                style = MaterialTheme.typography.titleSmall,
                color = FinanceThemeTokens.colors.expense
            )
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        Row(modifier = Modifier.fillMaxWidth()) {
            PersianWeekdayInitials.forEach { initial ->
                Text(
                    initial,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        val cells: List<CalendarDay?> = List(calendar.leadingBlanks) { null } + calendar.days
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { day ->
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f)) {
                        if (day != null) {
                            val isSelected = day.dayOfMonth == selected?.dayOfMonth
                            val background = if (day.isFuture) Color.Transparent else ramp[day.level]
                            val content = if (day.level >= 3) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(1.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(background)
                                    .then(
                                        if (isSelected) Modifier.border(
                                            2.dp,
                                            FinanceThemeTokens.colors.heroAccent,
                                            MaterialTheme.shapes.small
                                        ) else Modifier
                                    )
                                    .selectable(selected = isSelected, role = Role.Button) {
                                        selectedDay = day.dayOfMonth
                                    }
                                    .semantics {
                                        contentDescription = buildString {
                                            append(PersianDateFormatter.format(day.date))
                                            if (!day.isFuture && amountsVisible) {
                                                append("، هزینه ")
                                                append(MoneyFormatter.fullToman(day.expenseToman))
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    MoneyFormatter.toPersianDigits(day.dayOfMonth.toString()),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (day.isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (day.isFuture) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else content
                                )
                            }
                        }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "کم",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ramp.drop(1).forEach { color ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .height(10.dp)
                        .aspectRatio(1.6f)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(color)
                )
            }
            Text(
                "زیاد",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (amountsVisible) {
                Text(
                    "جمع ماه ${MoneyFormatter.compactToman(calendar.totalToman)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Level 0 (no spending) … 4 (heaviest quartile), from the navy tonal palette. */
@Composable
private fun calendarRamp(): List<Color> {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    return if (dark) {
        listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            Color(0xFF2D386A), Color(0xFF394377), Color(0xFF6974AB), Color(0xFF9EA8E2)
        )
    } else {
        listOf(
            MaterialTheme.colorScheme.surfaceContainer,
            Color(0xFFDDE1FF), Color(0xFFB9C3FF), Color(0xFF6974AB), Color(0xFF394377)
        )
    }
}
