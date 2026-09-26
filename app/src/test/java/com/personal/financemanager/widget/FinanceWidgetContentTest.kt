package com.personal.financemanager.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FinanceWidgetContentTest {
    @Test
    fun maskedNeverShowsDigitsOfTheAmount() {
        val content = financeWidgetContent(dailyToman = 0L, overspent = true, daysLeft = 9, pendingCount = 2, masked = true)
        assertEquals("••••••", content.amount)
        assertEquals("امروز می‌توانید خرج کنید", content.label)
        assertEquals("۲ تراکنش منتظر تأیید", content.footer)
    }

    @Test
    fun visibleShowsDailyAmountAndDaysLeft() {
        val content = financeWidgetContent(dailyToman = 350_000L, overspent = false, daysLeft = 12, pendingCount = 0, masked = false)
        assertFalse(content.amount == "••••••")
        assertEquals("۱۲ روز تا پایان ماه", content.footer)
    }

    @Test
    fun overspentAndNoIncomeHaveTheirOwnLabels() {
        assertEquals("بودجه این ماه تمام شده", financeWidgetContent(0L, true, 5, 0, false).label)
        val empty = financeWidgetContent(null, false, 5, 0, false)
        assertEquals("—", empty.amount)
        assertEquals("برای شروع، پیامک‌ها را وارد کنید", empty.footer)
    }
}
