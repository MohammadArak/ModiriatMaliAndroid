package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class FinanceCalendarTest {
    private val zone = ZoneOffset.UTC

    private fun tx(date: LocalDate, toman: Long, type: String = "EXPENSE", deleted: Boolean = false) = TransactionEntity(
        id = "$date-$toman-$type", dedupeKey = "$date-$toman-$type", type = type, amount = toman, amountUnit = "TOMAN",
        balanceAfter = null, balanceUnit = null, bankName = null, accountHint = null, sender = "", rawSms = "",
        transactionAt = date.atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L, receivedAt = 0L,
        category = null, subcategory = null, note = null, status = "CONFIRMED", source = "SMS", confidence = 1.0,
        syncStatus = "SYNCED", merchantName = null, counterpartyHint = null, contextKind = null, contextAmount = null,
        contextAmountUnit = null, feeAmount = null, suggestedCategory = null, suggestedReason = null,
        suggestionConfidence = null, createdAt = 0L, updatedAt = 0L, deletedAt = if (deleted) 1L else null
    )

    @Test
    fun `Persian week starts on Saturday`() {
        assertEquals(0, persianWeekdayIndex(DayOfWeek.SATURDAY))
        assertEquals(1, persianWeekdayIndex(DayOfWeek.SUNDAY))
        assertEquals(6, persianWeekdayIndex(DayOfWeek.FRIDAY))
    }

    @Test
    fun `calendar covers the whole Persian month and sums only real expenses`() {
        // 2026-09-27 = 5 Mehr 1405; Mehr started on 2026-09-23 (a Wednesday) and has 30 days.
        val today = LocalDate.of(2026, 9, 27)
        val calendar = buildSpendingCalendar(
            listOf(
                tx(LocalDate.of(2026, 9, 23), 100_000),
                tx(LocalDate.of(2026, 9, 23), 50_000),
                tx(LocalDate.of(2026, 9, 25), 900_000),
                tx(LocalDate.of(2026, 9, 25), 5_000_000, type = "INCOME"),
                tx(LocalDate.of(2026, 9, 26), 400_000, deleted = true),
                tx(LocalDate.of(2026, 9, 22), 700_000) // previous month
            ),
            today = today,
            zone = zone
        )

        assertEquals(30, calendar.days.size)
        assertEquals(4, calendar.leadingBlanks) // Wednesday
        assertEquals(1_050_000L, calendar.totalToman)
        assertEquals(150_000L, calendar.days[0].expenseToman)
        assertEquals(3, calendar.busiestDay?.dayOfMonth)
        assertTrue(calendar.days[4].isToday)
        assertTrue(calendar.days[5].isFuture)
        assertEquals(4, calendar.days[2].level)
        assertEquals(0, calendar.days[1].level)
    }
}
