package com.personal.financemanager.data

import org.junit.Assert.*
import org.junit.Test

class SmsContextMatchingTest {
    @Test fun attachedRowCannotStealTheNextContext() {
        val attached = financialRow("old").copy(contextKind = "PURCHASE", merchantName = "اولی")
        val free = financialRow("new", at = attached.transactionAt + 60_000L)
        assertEquals(free, SmsContextMatching.uniqueTransaction(listOf(attached, free), contextRow("second")))
    }
    @Test fun closestTimestampIsNotEvidenceForTwoAccounts() {
        val a = financialRow("a")
        val b = financialRow("b", at = a.transactionAt + 60_000L).copy(accountHint = "5678")
        assertNull(SmsContextMatching.uniqueTransaction(listOf(a, b), contextRow("c")))
    }
    @Test fun twoMerchantNoticesRemainUnpairedInEitherOrder() {
        val tx = financialRow("a")
        val contexts = listOf(contextRow("a"), contextRow("b", at = tx.transactionAt + 30_000L))
        assertNull(SmsContextMatching.uniqueContext(tx, contexts))
        assertNull(SmsContextMatching.uniqueContext(tx, contexts.reversed()))
    }
    @Test fun compatiblePairIsIndependentOfArrivalOrderAndUnits() {
        val tx = financialRow("a")
        val ctx = contextRow("a", amount = tx.amount * 10).copy(amountUnit = "RIAL")
        assertEquals(tx, SmsContextMatching.uniqueTransaction(listOf(tx), ctx))
        assertEquals(ctx, SmsContextMatching.uniqueContext(tx, listOf(ctx)))
    }
    @Test fun deletedEditedAndMatchedRowsAreProtected() {
        val tx = financialRow("a")
        val ctx = contextRow("a")
        assertFalse(SmsContextMatching.compatible(tx.copy(deletedAt = 1), ctx))
        assertFalse(SmsContextMatching.compatible(tx.copy(merchantName = "ویرایش دستی"), ctx))
        assertFalse(SmsContextMatching.compatible(tx, ctx.copy(matchedTransactionId = "a")))
    }
    @Test fun transfersAllowDebitFeeButNeverNegativeFee() {
        val tx = financialRow("a", 501_000)
        val ctx = contextRow("a").copy(kind = "TRANSFER")
        assertTrue(SmsContextMatching.compatible(tx, ctx))
        assertFalse(SmsContextMatching.compatible(tx.copy(amount = 499_000), ctx))
    }
    @Test fun loanDepositCanArriveHoursLaterButPurchaseCannot() {
        val tx = financialRow("a").copy(type = "INCOME")
        val ctx = contextRow("a", at = tx.transactionAt + 24 * 60 * 60_000L).copy(kind = "LOAN_DISBURSEMENT")
        assertTrue(SmsContextMatching.compatible(tx, ctx))
        assertFalse(SmsContextMatching.compatible(tx.copy(type = "EXPENSE"), ctx.copy(kind = "PURCHASE")))
    }
    @Test fun overflowAndUnknownUnitsNeverMatch() {
        val ctx = contextRow("a")
        assertFalse(SmsContextMatching.compatible(financialRow("a", Long.MAX_VALUE), ctx))
        assertFalse(SmsContextMatching.compatible(financialRow("a").copy(amountUnit = "UNKNOWN"), ctx))
        assertFalse(SmsContextMatching.compatible(financialRow("a", at = Long.MIN_VALUE), ctx.copy(smsTimestamp = Long.MAX_VALUE)))
    }
}
