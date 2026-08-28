package com.personal.financemanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsPatternValidationTest {
    @Test
    fun requiresAtLeastOneSafeMatcher() {
        assertEquals(
            "حداقل فرستنده یا یک عبارت ضروری را وارد کن",
            SmsPatternValidation.error(
                name = "الگو",
                bankName = "بانک",
                action = "IGNORE",
                senderContains = null,
                requiredTerms = "  | ، ",
                amountMarker = null,
                amountUnit = "RIAL"
            )
        )
    }

    @Test
    fun acceptsSenderOnlyIgnoreRule() {
        assertNull(
            SmsPatternValidation.error(
                name = "تبلیغات بانک",
                bankName = "بانک",
                action = "IGNORE",
                senderContains = "BANK",
                requiredTerms = "",
                amountMarker = null,
                amountUnit = "RIAL"
            )
        )
    }

    @Test
    fun transactionRuleRequiresAmountMarker() {
        assertEquals(
            "برای تراکنش، کلمه قبل مبلغ لازم است",
            SmsPatternValidation.error(
                name = "برداشت",
                bankName = "بانک",
                action = "EXPENSE",
                senderContains = "BANK",
                requiredTerms = "برداشت",
                amountMarker = null,
                amountUnit = "RIAL"
            )
        )
    }
}
