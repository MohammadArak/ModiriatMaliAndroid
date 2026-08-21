package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.ui.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserSafetyTest {
    @Test
    fun genericParserRejectsFinancialLookingMessageWithoutRecognizedBank() {
        val parsed = GenericBankSmsParser.parse(
            sender = "SHOP",
            originalBody = "پرداخت مبلغ 500,000 ریال با موفقیت انجام شد"
        )
        assertNull(parsed)
    }

    @Test
    fun unknownCurrencyIsNeverAssumedToBeToman() {
        assertEquals(0L, MoneyFormatter.toToman(900_000L, "UNKNOWN"))
        assertTrue(MoneyFormatter.display(900_000L, "UNKNOWN").contains("واحد نامشخص"))
    }

    @Test
    fun customPatternSupportsPipeSeparatedRequiredTerms() {
        val pattern = SmsPatternEntity(
            id = "p1",
            name = "ملت سفارشی",
            bankName = "ملت",
            enabled = true,
            priority = 10,
            action = "EXPENSE",
            senderContains = "BankMellat",
            requiredTerms = "برداشت|مانده",
            amountMarker = "مبلغ",
            balanceMarker = "مانده",
            accountMarker = null,
            amountUnit = "RIAL",
            createdAt = 1L,
            updatedAt = 1L
        )
        val decision = CustomSmsPatternParser.evaluate(
            sender = "BankMellat",
            originalBody = "برداشت مبلغ: 500,000 ریال مانده: 4,500,000",
            patterns = listOf(pattern)
        )
        assertTrue(decision is PatternDecision.Transaction)
    }
}
