package com.personal.financemanager.ui

import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceSmsLabLogicTest {
    @Test
    fun maskingHidesLongNumbersButKeepsMessageStructure() {
        val masked = maskSensitiveSms("برداشت 500000 ریال از کارت 6037991234567890")

        assertFalse(masked.contains("6037991234567890"))
        assertFalse(masked.contains("500000"))
        assertTrue(masked.contains("برداشت"))
        assertTrue(masked.contains("ریال"))
    }


    @Test
    fun maskingHidesGroupedPersianAmounts() {
        val masked = maskSensitiveSms("مبلغ ۴,۵۰۰,۰۰۰ ریال؛ مانده 12٬345٬678")

        assertFalse(masked.contains("۴,۵۰۰,۰۰۰"))
        assertFalse(masked.contains("12٬345٬678"))
        assertTrue(masked.contains("مبلغ"))
        assertTrue(masked.contains("مانده"))
    }


    @Test
    fun maskingHidesShortOtpCodesInSecurityMessages() {
        val masked = maskSensitiveSms("رمز پویا 4821 برای خرید اینترنتی؛ اعتبار 120 ثانیه")

        assertFalse(masked.contains("4821"))
        assertTrue(masked.contains("رمز پویا"))
    }

    @Test
    fun unrecognizedFilterOnlyShowsUnrecognizedSamples() {
        assertTrue(sampleMatchesFilter(SmsProcessingOutcome.UNRECOGNIZED, SmsLabSampleFilter.UNRECOGNIZED))
        assertFalse(sampleMatchesFilter(SmsProcessingOutcome.IGNORED, SmsLabSampleFilter.UNRECOGNIZED))
    }

    @Test
    fun missingAmountHasActionableGuidance() {
        val guidance = smsReasonGuidance(SmsProcessingReason.AMOUNT_NOT_FOUND)
        assertTrue(guidance.contains("کلمه"))
        assertTrue(guidance.contains("مبلغ"))
    }
}
