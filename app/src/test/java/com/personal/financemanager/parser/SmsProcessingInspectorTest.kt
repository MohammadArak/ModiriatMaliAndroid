package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsProcessingInspectorTest {
    @Test
    fun reportsMissingBankInsteadOfSilentNull() {
        val result = SmsProcessingInspector.inspect(
            sender = "SHOP",
            originalBody = "پرداخت مبلغ 500,000 ریال با موفقیت انجام شد",
            patterns = emptyList()
        )

        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, result.outcome)
        assertEquals(SmsProcessingReason.BANK_NOT_FOUND, result.reason)
        assertEquals("EXPENSE", result.typeCandidate)
        assertEquals(500_000L, result.amountCandidate)
    }

    @Test
    fun securityMessageIsIntentionallyIgnored() {
        val result = SmsProcessingInspector.inspect(
            sender = "Saman",
            originalBody = "رمز پویا خرید مبلغ 500,000 ریال، اعتبار 120 ثانیه",
            patterns = emptyList()
        )

        assertEquals(SmsProcessingOutcome.IGNORED, result.outcome)
        assertEquals(SmsProcessingReason.SECURITY_CODE, result.reason)
        assertNull(result.parsedTransaction)
    }

    @Test
    fun detailedCustomPatternReturnsMatchedPattern() {
        val pattern = SmsPatternEntity(
            id = "custom-1",
            name = "نمونه ملت",
            bankName = "ملت",
            enabled = true,
            priority = 100,
            action = "EXPENSE",
            senderContains = "BankMellat",
            requiredTerms = "برداشت | مانده",
            amountMarker = "مبلغ",
            balanceMarker = "مانده",
            accountMarker = "حساب",
            amountUnit = "RIAL",
            createdAt = 1L,
            updatedAt = 1L
        )

        val result = SmsProcessingInspector.inspect(
            sender = "BankMellat",
            originalBody = "حساب 123456 برداشت مبلغ 500,000 ریال مانده 4,500,000",
            patterns = listOf(pattern)
        )

        assertEquals(SmsProcessingOutcome.TRANSACTION, result.outcome)
        assertEquals(SmsProcessingReason.CUSTOM_PATTERN, result.reason)
        assertEquals("custom-1", result.matchedPatternId)
        assertTrue(result.parsedTransaction?.amount == 500_000L)
    }
    @Test
    fun broadCustomPatternCannotTurnOtpIntoTransaction() {
        val pattern = SmsPatternEntity(
            id = "unsafe-pattern",
            name = "الگوی گسترده",
            bankName = "ملت",
            enabled = true,
            priority = 100,
            action = "EXPENSE",
            senderContains = "BankMellat",
            requiredTerms = "مبلغ",
            amountMarker = "مبلغ",
            balanceMarker = null,
            accountMarker = null,
            amountUnit = "RIAL",
            createdAt = 1L,
            updatedAt = 1L
        )

        val result = SmsProcessingInspector.inspect(
            sender = "BankMellat",
            originalBody = "رمز پویا خرید مبلغ 500,000 ریال، اعتبار 120 ثانیه",
            patterns = listOf(pattern)
        )

        assertEquals(SmsProcessingOutcome.IGNORED, result.outcome)
        assertEquals(SmsProcessingReason.SECURITY_CODE, result.reason)
        assertNull(result.parsedTransaction)
    }

    @Test
    fun personalCardNotificationIsNotReportedAsFinancial() {
        val result = SmsProcessingInspector.inspect(
            sender = "GOV",
            originalBody = "کارت ملی شما با شماره 1234567890 آماده تحویل است",
            patterns = emptyList()
        )

        assertEquals(SmsProcessingOutcome.NOT_FINANCIAL, result.outcome)
        assertEquals(SmsProcessingReason.NO_MATCH, result.reason)
        assertNull(result.parsedTransaction)
    }

}
