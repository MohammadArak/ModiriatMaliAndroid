package com.personal.financemanager.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Message shapes taken from a real inbox, with every number replaced. They pin down
 * cases that used to be lost or double counted.
 */
class RealWorldSmsShapesTest {
    private fun inspect(sender: String, body: String) = SmsProcessingInspector.inspect(sender, body, emptyList())

    @Test
    fun mehrIranBalanceSmsWithBidiControlsIsATransaction() {
        val debit = inspect("B.QMEHRIRAN", "‪300100200300‬\n1,250,000-\n1405/3/26-20:21\nمانده:4,750,000")
        assertEquals(SmsProcessingOutcome.TRANSACTION, debit.outcome)
        assertEquals("EXPENSE", debit.parsedTransaction?.type)
        assertEquals(1_250_000L, debit.parsedTransaction?.amount)
        assertEquals(4_750_000L, debit.parsedTransaction?.balanceAfter)

        val credit = inspect("B.QMEHRIRAN", "‪300100200300‬ \n6,000,000+\n1405/3/29-7:57\nمانده:10,000,000")
        assertEquals("INCOME", credit.parsedTransaction?.type)
    }

    @Test
    fun mellatServicePaymentIsAContextWithMerchant() {
        val result = inspect("Bank Mellat", "پرداخت\nجرائم راهنمایی و ران\nمبلغ 2,000,000\nرمز پویا 12345")
        assertEquals(SmsProcessingOutcome.CONTEXT, result.outcome)
        assertEquals("جرائم راهنمایی و ران", result.parsedContext?.merchantName)
        assertEquals(2_000_000L, result.parsedContext?.amount)
    }

    @Test
    fun loanRepaymentNoticeLabelsTheWithdrawalInsteadOfDuplicatingIt() {
        val result = inspect(
            "Bank Mellat",
            "بانک ملت\nمشتری گرامی، پرداخت بدهی ش.ق 1400000000000012 بمبلغ 4,000,000 ریال از محل حساب بشماره 8500000000000011 انجام شد.\n1405/05/04 19:42"
        )
        assertEquals(SmsProcessingOutcome.CONTEXT, result.outcome)
        assertEquals(BankSmsContextParser.KIND_LOAN_REPAYMENT, result.parsedContext?.kind)
        assertEquals(4_000_000L, result.parsedContext?.amount)
        assertEquals("قرارداد …0012", result.parsedContext?.counterpartyHint)
    }

    @Test
    fun loanDepositNoticeIsAContextNotSecondIncome() {
        val result = inspect(
            "Bank Mellat",
            "دیما\nکاربر عزیز؛\nتسهیلات درخواستی شما به شماره 1400000000000034 به مبلغ 20,000,000 ریال به حساب 8500000000000011 شما واریز شد.\n1405/07/02-11:08"
        )
        assertEquals(SmsProcessingOutcome.CONTEXT, result.outcome)
        assertEquals(BankSmsContextParser.KIND_LOAN_DISBURSEMENT, result.parsedContext?.kind)
    }

    @Test
    fun loanApprovalNoticesAreIgnored() {
        listOf("ثبت قرارداد شد", "تصویب شد").forEach { tail ->
            val result = inspect(
                "Bank Mellat",
                "مشتری گرامی\nتسهیلات/تعهدات درخواستی شما به شماره 1400000000000034 به مبلغ 20,000,000 ریال $tail\n1405/07/01-22:39"
            )
            assertEquals(tail, SmsProcessingOutcome.IGNORED, result.outcome)
        }
    }

    @Test
    fun subsidyNoticeGetsItsCategoryFromTheBody() {
        val body = "بانک ملت\nواریز یارانه\nبه حساب 8500000000000011\nمبلغ 3,000,000 ریال\n1405/03/31"
        assertEquals(SmartTransactionClassifier.CATEGORY_SUBSIDY, SmartTransactionClassifier.classifyBody("INCOME", body)?.category)
        assertNull(SmartTransactionClassifier.classifyBody("INCOME", "واریز 1,000,000"))
    }
}
