package com.personal.financemanager.data

import com.personal.financemanager.ui.parseToman
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserCategoryRuleTest {
    private fun tx(amountToman: Long, merchant: String?, contextKind: String? = "PURCHASE", unit: String = "TOMAN") = TransactionEntity(
        id = "u", dedupeKey = "u", type = "EXPENSE", amount = if (unit == "RIAL") amountToman * 10 else amountToman, amountUnit = unit,
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = "1", sender = "S", rawSms = "",
        transactionAt = 0, receivedAt = 0, category = null, subcategory = null, note = null, status = "PENDING",
        source = "SMS", confidence = 1.0, syncStatus = "LOCAL_ONLY", merchantName = merchant, counterpartyHint = null,
        contextKind = contextKind, contextAmount = null, contextAmountUnit = null, feeAmount = null,
        suggestedCategory = null, suggestedReason = null, suggestionConfidence = null, createdAt = 0, updatedAt = 0, deletedAt = null
    )

    private fun rule(merchant: String, min: Long?, max: Long?, category: String, id: String = merchant + min + max) =
        UserCategoryRule.from(
            LearningRuleEntity(id, UserCategoryRule.MATCH_TYPE, UserCategoryRule.encode(merchant, min, max), "label", category, null, 0, 0, 0.99, 0, 0, null)
        )!!

    @Test
    fun roundTripsThroughTheLearningRuleRow() {
        val r = rule("اسنپ", 400_000, null, "اقساط و بدهی")
        assertEquals("اسنپ", r.merchantContains)
        assertEquals(400_000L, r.minToman)
        assertNull(r.maxToman)
    }

    @Test
    fun amountRangeSplitsOneMerchant() {
        val rules = listOf(rule("اسنپ", 400_000, null, "اقساط و بدهی"), rule("اسنپ", null, null, "حمل‌ونقل"))
        assertEquals("اقساط و بدهی", UserCategoryRule.firstMatch(rules, tx(500_000, "اسنپ"))?.category)
        assertEquals("حمل‌ونقل", UserCategoryRule.firstMatch(rules, tx(90_000, "اسنپ"))?.category)
        assertEquals("اقساط و بدهی", UserCategoryRule.firstMatch(rules, tx(500_000, "اسنپ پی", unit = "RIAL"))?.category)
        assertNull(UserCategoryRule.firstMatch(rules, tx(500_000, "دیجی کالا")))
    }

    @Test
    fun appliesToTransfersButNeverToDeletedRules() {
        // A transfer to a known destination can be filed by rule, e.g. always "my own account".
        val r = rule("اسنپ", null, null, "حمل‌ونقل")
        assertTrue(r.matches(tx(10_000, "اسنپ", contextKind = "TRANSFER")))
        val deleted = LearningRuleEntity("d", UserCategoryRule.MATCH_TYPE, UserCategoryRule.encode("x", null, null), "l", "c", null, 0, 0, 1.0, 0, 0, 5)
        assertNull(UserCategoryRule.from(deleted))
        assertTrue(r.matches(tx(10_000, "اسنپ")))
    }

    @Test
    fun parsesAmountsInAnyDigitScript() {
        assertEquals(400_000L, parseToman("۴۰۰٬۰۰۰"))
        assertEquals(1_250L, parseToman("1,250"))
        assertNull(parseToman("  "))
    }
}
