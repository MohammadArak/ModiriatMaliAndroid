package com.personal.financemanager.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class PersianMonthRange(
    val startInclusive: LocalDate,
    val endExclusive: LocalDate
) {
    val lengthInDays: Int
        get() = ChronoUnit.DAYS.between(startInclusive, endExclusive).toInt()
}

internal object PersianDateFormatter {
    private val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now(ZoneId.systemDefault())): String = when (date) {
        today -> "امروز"
        today.minusDays(1) -> "دیروز"
        else -> format(date)
    }

    fun format(date: LocalDate): String {
        val (year, month, day) = toJalali(date.year, date.monthValue, date.dayOfMonth)
        return "${MoneyFormatter.toPersianDigits(day.toString())} ${monthNames[month - 1]} ${MoneyFormatter.toPersianDigits(year.toString())}"
    }

    fun monthLabel(date: LocalDate = LocalDate.now(ZoneId.systemDefault())): String {
        val (year, month, _) = toJalali(date.year, date.monthValue, date.dayOfMonth)
        return "${monthNames[month - 1]} ${MoneyFormatter.toPersianDigits(year.toString())}"
    }

    private val weekdayNames = mapOf(
        java.time.DayOfWeek.SATURDAY to "شنبه",
        java.time.DayOfWeek.SUNDAY to "یکشنبه",
        java.time.DayOfWeek.MONDAY to "دوشنبه",
        java.time.DayOfWeek.TUESDAY to "سه‌شنبه",
        java.time.DayOfWeek.WEDNESDAY to "چهارشنبه",
        java.time.DayOfWeek.THURSDAY to "پنجشنبه",
        java.time.DayOfWeek.FRIDAY to "جمعه"
    )

    /** e.g. "شنبه، ۵ مهر ۱۴۰۵" */
    fun fullDayLabel(date: LocalDate = LocalDate.now(ZoneId.systemDefault())): String =
        "${weekdayNames.getValue(date.dayOfWeek)}، ${format(date)}"

    /** Day number and month name without the year, e.g. "۸ مهر". */
    fun shortDayMonth(date: LocalDate): Pair<String, String> {
        val (_, month, day) = toJalali(date.year, date.monthValue, date.dayOfMonth)
        return MoneyFormatter.toPersianDigits(day.toString()) to monthNames[month - 1]
    }

    fun jalaliDayOfMonth(date: LocalDate): Int =
        toJalali(date.year, date.monthValue, date.dayOfMonth).third

    /**
     * Returns the Gregorian dates that delimit the Persian month containing [date].
     * The conversion stays local and deterministic, so reports, budgets and labels
     * all use the exact same calendar boundary.
     */
    fun monthRange(date: LocalDate): PersianMonthRange {
        val (year, month, day) = toJalali(date.year, date.monthValue, date.dayOfMonth)
        val start = date.minusDays((day - 1).toLong())
        var end = date.plusDays(1)
        while (true) {
            val (nextYear, nextMonth, _) = toJalali(end.year, end.monthValue, end.dayOfMonth)
            if (nextYear != year || nextMonth != month) break
            end = end.plusDays(1)
        }
        return PersianMonthRange(start, end)
    }

    fun timeLabel(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val time = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalTime()
        return MoneyFormatter.toPersianDigits("%02d:%02d".format(time.hour, time.minute))
    }

    fun dateTimeLabel(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
        return "${format(date)}، ${timeLabel(timestamp, zoneId)}"
    }

    internal fun toJalali(gyInput: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gDayOfMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gy = gyInput
        var jy: Int
        if (gy > 1600) {
            jy = 979
            gy -= 1600
        } else {
            jy = 0
            gy -= 621
        }

        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 365 * gy +
            (gy2 + 3) / 4 -
            (gy2 + 99) / 100 +
            (gy2 + 399) / 400 -
            80 + gd + gDayOfMonth[gm - 1]

        jy += 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461

        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }

        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + days % 31
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + (days - 186) % 30
        }
        return Triple(jy, jm, jd)
    }
}
