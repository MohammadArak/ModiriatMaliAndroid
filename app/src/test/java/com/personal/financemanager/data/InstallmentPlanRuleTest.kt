package com.personal.financemanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentPlanRuleTest {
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
