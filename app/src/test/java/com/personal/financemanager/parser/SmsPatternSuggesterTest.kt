package com.personal.financemanager.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsPatternSuggesterTest {
    @Test
    fun buildsTestableDraftFromRealisticUnknownSample() {
        val sender = "MyBank"
        val body = "بانک جدید برداشت مبلغ 2,500,000 ریال از حساب 123456 مانده 8,000,000"
        val inspection = SmsProcessingInspection(
            outcome = SmsProcessingOutcome.UNRECOGNIZED,
            reason = SmsProcessingReason.BANK_NOT_FOUND,
            typeCandidate = "EXPENSE",
            amountCandidate = 2_500_000L,
            amountUnitCandidate = "RIAL"
        )

        val suggestion = SmsPatternSuggester.fromSample(sender, body, inspection)
        val draft = suggestion.draft

        assertEquals("EXPENSE", draft.action)
        assertEquals("MyBank", draft.senderContains)
        assertEquals("مبلغ", draft.amountMarker)
        assertTrue(draft.requiredTerms.contains("برداشت"))
    }

    @Test
    fun securitySampleSuggestsIgnoreRule() {
        val inspection = SmsProcessingInspection(
            outcome = SmsProcessingOutcome.IGNORED,
            reason = SmsProcessingReason.SECURITY_CODE,
            bankCandidate = "ملت"
        )
        val suggestion = SmsPatternSuggester.fromSample(
            sender = "BankMellat",
            originalBody = "رمز پویا 123456 اعتبار 120 ثانیه",
            inspection = inspection
        )

        assertEquals("IGNORE", suggestion.draft.action)
        assertEquals(null, suggestion.draft.amountMarker)
        assertTrue(suggestion.draft.requiredTerms.contains("رمز پویا"))
    }
}
