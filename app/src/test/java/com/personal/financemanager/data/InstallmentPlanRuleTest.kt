package com.personal.financemanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentPlanRuleTest {
    @Test fun ambiguousLegacyTotalRequiresUserChoiceEvenIfOneLoanDisappears() {
        val old = rule(InstallmentPlanRule.MATCH_TYPE, "M:اسنپ پی#500", 12).copy(reason = InstallmentPlanRule.REVIEW_REASON)
        assertTrue(InstallmentPlanRule.totals(listOf(old)).isEmpty())
        assertEquals(mapOf("M:اسنپ پی#500" to 12), InstallmentPlanRule.legacyTotals(listOf(old)))
    }
    @Test fun membershipsAreHiddenMetadataAndNotPlanTotals() {
        val binding = rule(InstallmentPlanRule.PAYMENT_MATCH_TYPE, "sms-key", 12).copy(reason = "PLAN:stable")
        assertTrue(InstallmentPlanRule.isPlan(binding))
        assertTrue(InstallmentPlanRule.totals(listOf(binding)).isEmpty())
        assertEquals(mapOf("sms-key" to "PLAN:stable"), InstallmentPlanRule.bindings(listOf(binding)))
        assertTrue(InstallmentPlanRule.bindings(listOf(binding.copy(deletedAt = 1))).isEmpty())
        assertNull(UserCategoryRule.from(binding))
    }
    private fun rule(type: String, value: String, confirmations: Int, deletedAt: Long? = null) =
        LearningRuleEntity("id-$value", type, value, "t", "c", null, confirmations, 0, 1.0, 0, 0, deletedAt)

    @Test
    fun totalsComeOnlyFromLivePlanRows() {
        val totals = InstallmentPlanRule.totals(
            listOf(
                rule(InstallmentPlanRule.MATCH_TYPE, "M:اسنپ پی#932", 4),
                rule(InstallmentPlanRule.MATCH_TYPE, "old", 6, deletedAt = 10),
                rule("MERCHANT", "اسنپ", 3)
            )
        )
        assertEquals(mapOf("M:اسنپ پی#932" to 4), totals)
        assertTrue(InstallmentPlanRule.isPlan(rule(InstallmentPlanRule.MATCH_TYPE, "x", 1)))
        // Plan rows never turn into user category rules.
        assertNull(UserCategoryRule.from(rule(InstallmentPlanRule.MATCH_TYPE, "x", 1)))
    }
}
