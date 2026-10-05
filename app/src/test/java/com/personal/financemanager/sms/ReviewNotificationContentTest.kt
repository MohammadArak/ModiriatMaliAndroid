package com.personal.financemanager.sms

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewNotificationContentTest {
    @Test
    fun `private notice contains no financial details or confirmation action`() {
        val content = reviewNotificationContent(tx("خوراک"), showDetails = false)

        assertEquals("تراکنش جدید", content.title)
        assertEquals("برای بررسی تراکنش، برنامه را باز کنید", content.text)
        assertNull(content.confirmLabel)
    }

    private fun tx(suggestion: String?, type: String = "EXPENSE") = TransactionEntity(
        id = "t1", dedupeKey = "k1", type = type, amount = 8_500_000L, amountUnit = "RIAL",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = null,
        sender = "s", rawSms = "", transactionAt = 1L, receivedAt = 1L, category = null,
        subcategory = null, note = null, status = "PENDING", source = "SMS", confidence = 1.0,
        syncStatus = "PENDING", merchantName = "رستوران برگ", counterpartyHint = null, contextKind = null,
        contextAmount = null, contextAmountUnit = null, feeAmount = null, suggestedCategory = suggestion,
        suggestedReason = null, suggestionConfidence = suggestion?.let { 0.92 },
        createdAt = 1L, updatedAt = 1L, deletedAt = null
    )

    @Test
    fun `expense with suggestion offers a one-tap confirm`() {
        val content = reviewNotificationContent(tx("خوراک"))

        assertTrue(content.title.contains("−۸۵۰٬۰۰۰ تومان"))
        assertTrue(content.title.endsWith("رستوران برگ"))
        assertEquals("ملت · پیشنهاد: خوراک (۹۲٪)", content.text)
        assertEquals("تأیید: خوراک", content.confirmLabel)
    }

    @Test
    fun `without a suggestion there is no confirm action`() {
        val content = reviewNotificationContent(tx(null))

        assertNull(content.confirmLabel)
        assertTrue(content.text.contains("دسته را انتخاب کن"))
    }
}
