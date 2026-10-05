package com.personal.financemanager.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialNotificationPolicyTest {
    @Test
    fun `only unlocked visible settings allow details and direct confirmation`() {
        assertTrue(FinancialNotificationPolicy.showDetails(false, false))
        assertFalse(FinancialNotificationPolicy.showDetails(true, false))
        assertFalse(FinancialNotificationPolicy.showDetails(false, true))
        assertFalse(FinancialNotificationPolicy.showDetails(true, true))
    }
}
