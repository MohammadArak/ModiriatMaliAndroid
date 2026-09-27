package com.personal.financemanager.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartTransactionClassifierTest {
    private fun category(merchant: String) = SmartTransactionClassifier.classify("PURCHASE", merchant, null)?.category

    @Test
    fun snappPayIsInstalmentsNotTransport() {
        assertEquals(SmartTransactionClassifier.CATEGORY_INSTALLMENTS, category("اسنپ پی"))
        assertEquals(SmartTransactionClassifier.CATEGORY_INSTALLMENTS, category("اسنپ پي"))
        assertEquals(SmartTransactionClassifier.CATEGORY_INSTALLMENTS, category("اسنپ‌پی"))
        assertEquals("حمل‌ونقل", category("اسنپ"))
        assertEquals("خوراک", category("اسنپ فود"))
    }

    @Test
    fun ambiguousWalletsStayBelowQuickConfirm() {
        val digipay = SmartTransactionClassifier.classify("PURCHASE", "دیجی پی", null)!!
        assertEquals(SmartTransactionClassifier.CATEGORY_INSTALLMENTS, digipay.category)
        assertTrue(digipay.confidence < 0.8)
    }

    @Test
    fun wordRulesDoNotMatchInsideOtherWords() {
        assertNull(category("آپارتمان سازی نمونه"))
        assertEquals("خرید", category("ترب"))
        assertEquals(SmartTransactionClassifier.CATEGORY_INSTALLMENTS, category("ترب پی"))
    }

    @Test
    fun unknownMerchantAsksInsteadOfGuessing() {
        assertNull(category("نوآوران نمونه"))
        assertNull(SmartTransactionClassifier.classify("PURCHASE", "  ", null))
    }

    @Test
    fun commonMerchantsFromARealInbox() {
        assertEquals("قبوض و ارتباطات", category("ارتباط زیر ساخت مبین"))
        assertEquals("قبوض و ارتباطات", category("شاتل خاورمیانه"))
        assertEquals("قبوض و ارتباطات", category("همراه کسب و کارهای هوشمند"))
        assertEquals("درمان", category("داروخانه دکتر نمونه"))
        assertEquals("حمل‌ونقل", category("جرائم راهنمایی و ران"))
        assertEquals("سرمایه‌گذاری", category("کارگزاری مفید"))
    }

    @Test
    fun loanKindsHaveFixedCategories() {
        assertEquals(
            SmartTransactionClassifier.CATEGORY_INSTALLMENTS,
            SmartTransactionClassifier.classify(BankSmsContextParser.KIND_LOAN_REPAYMENT, null, "قرارداد …0012")?.category
        )
        assertEquals(
            SmartTransactionClassifier.CATEGORY_LOAN_RECEIVED,
            SmartTransactionClassifier.classify(BankSmsContextParser.KIND_LOAN_DISBURSEMENT, null, null)?.category
        )
    }
}
