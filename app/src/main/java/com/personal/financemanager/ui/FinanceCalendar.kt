package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One day of the spending calendar (Money Manager-style monthly heat map). */
internal data class CalendarDay(
    val date: LocalDate,
    val dayOfMonth: Int,
    val expenseToman: Long,
    /** 0 = no spending, 1..4 = quartiles of this month's spending days. */
    val level: Int,
    val isToday: Boolean,
    val isFuture: Boolean
)

internal data class SpendingCalendar(
    val monthLabel: String,
    /** Empty cells before day 1; Persian weeks start on Saturday. */
    val leadingBlanks: Int,
    val days: List<CalendarDay>,
    val totalToman: Long,
    val busiestDay: CalendarDay?
)

internal fun buildSpendingCalendar(
    transactions: List<TransactionEntity>,
    today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    zone: ZoneId = ZoneId.systemDefault()
): SpendingCalendar {
    val range = PersianDateFormatter.monthRange(today)
    val spendByDay = transactions
        .asSequence()
        .filter { it.deletedAt == null && it.type == "EXPENSE" && it.contextKind != "TRANSFER" }
        .map { transactionLocalDate(it.transactionAt, zone) to MoneyFormatter.toToman(it.amount, it.amountUnit) }
        .filter { (date, _) -> !date.isBefore(range.startInclusive) && date.isBefore(range.endExclusive) }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, amounts) -> amounts.sum() }

    val positive = spendByDay.values.filter { it > 0L }.sorted()
    fun level(amount: Long): Int {
        if (amount <= 0L || positive.isEmpty()) return 0
        val rank = positive.count { it <= amount }
        return ((rank * 4 + positive.size - 1) / positive.size).coerceIn(1, 4)
    }

    val length = ChronoUnit.DAYS.between(range.startInclusive, range.endExclusive).toInt()
    val days = (0 until length).map { offset ->
        val date = range.startInclusive.plusDays(offset.toLong())
        val amount = spendByDay[date] ?: 0L
        CalendarDay(
            date = date,
            dayOfMonth = offset + 1,
            expenseToman = amount,
            level = level(amount),
            isToday = date == today,
            isFuture = date.isAfter(today)
        )
    }
    return SpendingCalendar(
        monthLabel = PersianDateFormatter.monthLabel(today),
        leadingBlanks = persianWeekdayIndex(range.startInclusive.dayOfWeek),
        days = days,
        totalToman = days.sumOf { it.expenseToman },
        busiestDay = days.filter { it.expenseToman > 0L }.maxByOrNull { it.expenseToman }
    )
}

/** Saturday = 0 … Friday = 6. */
internal fun persianWeekdayIndex(day: DayOfWeek): Int = (day.value + 1) % 7

internal val PersianWeekdayInitials = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
