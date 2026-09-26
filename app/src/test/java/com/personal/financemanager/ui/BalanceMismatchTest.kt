package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceMismatchTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun tx(
        id: String,
        type: String,
        amount: Long,
        hoursAgo: Long,
        balance: Long? = null,
        fee: Long? = null,
        account: String = "1234"
    ) = TransactionEntity(
        id = id, dedupeKey = id, type = type, amount = amount, amountUnit = "TOMAN",
        balanceAfter = balance, balanceUnit = balance?.let { "TOMAN" }, bankName = "ملت",
        accountHint = account, sender = "S", rawSms = "", transactionAt = now - hoursAgo * hour,
        receivedAt = now - hoursAgo * hour, category = null, subcategory = null, note = null,
        status = "CONFIRMED", source = "SMS", confidence = 1.0, syncStatus = "LOCAL_ONLY",
        merchantName = null, counterpartyHint = null, contextKind = null, contextAmount = null,
        contextAmountUnit = null, feeAmount = fee, suggestedCategory = null, suggestedReason = null,
        suggestionConfidence = null, createdAt = 0, updatedAt = 0, deletedAt = null
    )

    @Test
    fun consistentHistoryHasNoMismatch() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("b", "EXPENSE", 200_000, 8),
            tx("c", "EXPENSE", 300_000, 5, balance = 4_500_000)
        )
        assertTrue(BalanceMismatchDetector.detect(rows, now).isEmpty())
    }

    @Test
    fun missingSmsIsFlaggedWithDifference() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("c", "EXPENSE", 300_000, 5, balance = 4_200_000)
        )
        val result = BalanceMismatchDetector.detect(rows, now).single()
        assertEquals(-500_000L, result.differenceToman)
        assertEquals(4_700_000L, result.expectedBalanceToman)
    }

    @Test
    fun separatelyReportedFeeIsAccepted() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("b", "EXPENSE", 1_000_000, 5, balance = 3_985_000, fee = 15_000)
        )
        assertTrue(BalanceMismatchDetector.detect(rows, now).isEmpty())
    }

    @Test
    fun ambiguousTransferSkipsTheGap() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("b", "TRANSFER", 700_000, 5, balance = 4_300_000)
        )
        assertTrue(BalanceMismatchDetector.detect(rows, now).isEmpty())
    }

    @Test
    fun laterConsistentBalanceClearsOlderMismatch() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("b", "EXPENSE", 100_000, 8, balance = 4_000_000),
            tx("c", "EXPENSE", 100_000, 5, balance = 3_900_000)
        )
        assertTrue(BalanceMismatchDetector.detect(rows, now).isEmpty())
    }

    @Test
    fun smallRoundingStaysQuietAndAccountsAreSeparate() {
        val rows = listOf(
            tx("a", "INCOME", 1_000_000, 10, balance = 5_000_000),
            tx("b", "EXPENSE", 100_000, 5, balance = 4_900_500),
            tx("x", "INCOME", 100, 9, balance = 100_000, account = "9999")
        )
        assertTrue(BalanceMismatchDetector.detect(rows, now).isEmpty())
    }
}
