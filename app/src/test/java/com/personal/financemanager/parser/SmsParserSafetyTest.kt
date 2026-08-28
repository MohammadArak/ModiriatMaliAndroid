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
    fun genericParserRejectsOtpEvenFromRecognizedBank() {
        val parsed = GenericBankSmsParser.parse(
            sender = "Saman",
            originalBody = "رمز پویا خرید مبلغ 500,000 ریال، اعتبار 120 ثانیه"
        )
        assertNull(parsed)
    }

    @Test
    fun unknownCurrencyIsNeverAssumedToBeToman() {
        assertEquals(0L, MoneyFormatter.toToman(900_000L, "UNKNOWN"))
        assertTrue(MoneyFormatter.display(900_000L, "UNKNOWN").contains("واحد نامشخص"))
    }

    @Test
    fun emptyCustomMatcherNeverMatchesEverySms() {
        val pattern = SmsPatternEntity(
            id = "empty",
            name = "الگوی ناقص",
            bankName = "بانک",
            enabled = true,
            priority = 100,
            action = "IGNORE",
            senderContains = null,
            requiredTerms = "",
            amountMarker = null,
            balanceMarker = null,
            accountMarker = null,
            amountUnit = "RIAL",
            createdAt = 1L,
            updatedAt = 1L
        )

        assertNull(CustomSmsPatternParser.evaluate("ANY", "کد ورود 1234", listOf(pattern)))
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
