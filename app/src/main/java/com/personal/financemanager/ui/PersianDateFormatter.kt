package com.personal.financemanager.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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

    fun timeLabel(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val time = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalTime()
        return MoneyFormatter.toPersianDigits("%02d:%02d".format(time.hour, time.minute))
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
