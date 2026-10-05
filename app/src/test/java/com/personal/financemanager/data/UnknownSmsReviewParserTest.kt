package com.personal.financemanager.data

import com.personal.financemanager.parser.SmsProcessingInspector
import com.personal.financemanager.parser.SmsProcessingOutcome
import org.junit.Assert.*
import org.junit.Test

class UnknownSmsReviewParserTest {
    private val body = "بانک ملت\nمبلغ 850,000 ریال\nحساب 1234567890\nشناسه پیگیری 123456"
    @Test fun syntheticReviewExampleIsInitiallyUnknown() {
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, SmsProcessingInspector.inspect("Bank Mellat", body, emptyList()).outcome)
    }
    @Test fun explicitlySavedPatternRecognizesTheSameExampleWithoutChangingParserRules() {
        val pattern = SmsPatternEntity("synthetic-review", "نمونهٔ مصنوعی", "ملت", true,
            1000, "EXPENSE", "Mellat", "شناسه پیگیری", "مبلغ", null, "حساب", "RIAL", 1, 1)
        val result = SmsProcessingInspector.inspect("Bank Mellat", body, listOf(pattern))
        assertEquals(SmsProcessingOutcome.TRANSACTION, result.outcome)
        assertEquals(850_000L, result.parsedTransaction?.amount)
    }
}
