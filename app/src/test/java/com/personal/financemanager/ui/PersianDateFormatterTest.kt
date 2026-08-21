package com.personal.financemanager.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PersianDateFormatterTest {
    @Test
    fun convertsNowruzDates() {
        assertEquals(Triple(1403, 1, 1), PersianDateFormatter.toJalali(2024, 3, 20))
        assertEquals(Triple(1404, 1, 1), PersianDateFormatter.toJalali(2025, 3, 21))
        assertEquals(Triple(1405, 1, 1), PersianDateFormatter.toJalali(2026, 3, 21))
    }

    @Test
    fun formatsPersianDateLabel() {
        assertEquals("۳۰ مرداد ۱۴۰۵", PersianDateFormatter.format(LocalDate.of(2026, 8, 21)))
    }
}
