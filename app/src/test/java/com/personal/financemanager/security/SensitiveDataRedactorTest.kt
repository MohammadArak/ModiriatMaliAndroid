
package com.personal.financemanager.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveDataRedactorTest {
    @Test fun otpMessageIsRemoved() {
        assertEquals("[security message removed]", SensitiveDataRedactor.redactForSync("رمز پویا 123456 تا دو دقیقه معتبر است"))
    }

    @Test fun cardAndAmountAreNotExposed() {
        val result = SensitiveDataRedactor.redactForSync("برداشت مبلغ 12,500,000 ریال از کارت 6037991234567890")
        assertFalse(result.contains("12,500,000"))
        assertFalse(result.contains("6037991234567890"))
        assertTrue(result.contains("7890"))
    }

    @Test fun numericSenderIsMasked() {
        assertEquals("***456", SensitiveDataRedactor.redactSender("3000123456"))
    }
}
