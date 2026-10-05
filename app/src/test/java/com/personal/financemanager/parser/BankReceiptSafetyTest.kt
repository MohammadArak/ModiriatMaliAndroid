package com.personal.financemanager.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Synthetic merchant/operator receipts; no private corpus values or names are included. */
class BankReceiptSafetyTest {
    private fun inspect(sender: String, body: String) =
        SmsProcessingInspector.inspect(sender, body, emptyList())

    @Test
    fun topUpReceiptMentioningItsGatewayBankIsNotABankTransaction() {
        val result = inspect("OPERATOR", "مشترک گرامی\nتراکنش شما با موفقیت انجام شد\nمبلغ پرداختی: 250,000 ریال\nمبلغ شارژ: 220,000 ریال\nاز طریق BankMellat\nموجودی اصلی: 800,000")
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, result.outcome)
        assertEquals(SmsProcessingReason.BANK_NOT_FOUND, result.reason)
        assertNull(result.parsedTransaction)
    }

    @Test
    fun billReceiptMentioningBankInMiddleDoesNotAddASecondExpense() {
        val result = inspect("SERVICE", "مشترک گرامی\nپرداخت هزینه بسته اینترنت با موفقیت انجام شد\nهزینه: 350,000 ریال از بانک ملت\nشماره پیگیری: 987654321")
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, result.outcome)
        assertNull(result.parsedTransaction)
    }

    @Test
    fun bankNameInMerchantLinkDoesNotIdentifySender() {
        val result = inspect("SHOP", "پرداخت مبلغ 400,000 ریال انجام شد\nhttps://example.invalid/mellat/receipt")
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, result.outcome)
        assertNull(result.parsedTransaction)
    }

    @Test
    fun recognizedBankSenderKeepsGenericTransactions() {
        val result = inspect("Saman", "برداشت مبلغ 400,000 ریال\nمانده: 1,600,000 ریال")
        assertEquals(SmsProcessingOutcome.TRANSACTION, result.outcome)
        assertEquals("سامان", result.parsedTransaction?.bankName)
        assertEquals(400_000L, result.parsedTransaction?.amount)
    }

    @Test
    fun numericSenderWithExplicitBankHeaderKeepsGenericTransactions() {
        val result = inspect("30001234", "* بانک سامان *\nبرداشت مبلغ 400,000 ریال\nمانده: 1,600,000 ریال")
        assertEquals(SmsProcessingOutcome.TRANSACTION, result.outcome)
        assertEquals("سامان", result.parsedTransaction?.bankName)
    }

    @Test
    fun bankAliasEmbeddedInFirstWordDoesNotMatchHeader() {
        assertNull(BankDetector.detectTransactionBank("SHOP", "samanstore پرداخت مبلغ 400,000 ریال"))
    }

    @Test
    fun mellatAndMehrStructuredLedgerMessagesKeepTheirDedicatedParser() {
        val mellat = inspect("30001234", "حساب 8500000000000011\nبرداشت 400,000\nمانده 1,600,000\n05/07/11-11:30")
        val mehr = inspect("30005678", "300100200300\n400,000-\n1405/7/11-11:30\nمانده:1,600,000")
        assertEquals(SmsProcessingOutcome.TRANSACTION, mellat.outcome)
        assertEquals(SmsProcessingOutcome.TRANSACTION, mehr.outcome)
    }
}
