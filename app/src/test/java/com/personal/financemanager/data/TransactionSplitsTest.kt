package com.personal.financemanager.data

import com.personal.financemanager.sync.mergeRemoteTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionSplitsTest {
    @Test
    fun tagsAreCleanedDedupedAndCapped() {
        assertEquals("سفر مشهد,کار", TransactionTags.encode(listOf(" #سفر   مشهد ", "کار", "سفر مشهد", "")))
        assertEquals(listOf("سفر مشهد", "کار"), TransactionTags.parse("سفر مشهد, کار ,"))
        assertEquals("الف ب", TransactionTags.clean("الف،ب"))
        assertNull(TransactionTags.encode(emptyList()))
        assertEquals(8, TransactionTags.parse(TransactionTags.encode((1..12).map { "t$it" })).size)
    }

    @Test
    fun splitsRoundTripAndMergeDuplicates() {
        val encoded = TransactionSplits.encode(
            listOf(TransactionSplit("خوراک", 30_000), TransactionSplit("خرید", 20_000), TransactionSplit("خوراک", 5_000), TransactionSplit("x", 0))
        )
        assertEquals("خوراک|35000;خرید|20000", encoded)
        assertEquals(listOf(TransactionSplit("خوراک", 35_000), TransactionSplit("خرید", 20_000)), TransactionSplits.parse(encoded))
        assertEquals(emptyList<TransactionSplit>(), TransactionSplits.parse("bad;|;x|-3"))
    }

    @Test
    fun allocationKeepsTheRemainderInTheMainCategoryAndAlwaysAddsUp() {
        assertEquals(
            listOf("خوراک" to 30_000L, "خرید" to 20_000L, "خانه" to 50_000L),
            TransactionSplits.allocate(100_000, "خانه", listOf(TransactionSplit("خوراک", 30_000), TransactionSplit("خرید", 20_000)))
        )
        // Splits larger than the total are scaled down; nothing is invented.
        val scaled = TransactionSplits.allocate(100_000, "خانه", listOf(TransactionSplit("خوراک", 90_000), TransactionSplit("خرید", 60_000)))
        assertEquals(100_000L, scaled.sumOf { it.second })
        assertEquals(listOf("خانه" to 100_000L), TransactionSplits.allocate(100_000, "خانه", emptyList()))
    }

    private fun tx(updatedAt: Long, tags: String?, splits: String?) = TransactionEntity(
        id = "m", dedupeKey = "m", type = "EXPENSE", amount = 1, amountUnit = "TOMAN", balanceAfter = null, balanceUnit = null,
        bankName = null, accountHint = null, sender = "S", rawSms = "raw", transactionAt = 0, receivedAt = 0, category = "c",
        subcategory = null, note = null, status = "CONFIRMED", source = "SMS", confidence = 1.0, syncStatus = "SYNCED",
        merchantName = null, counterpartyHint = null, contextKind = null, contextAmount = null, contextAmountUnit = null,
        feeAmount = null, suggestedCategory = null, suggestedReason = null, suggestionConfidence = null, createdAt = 0,
        updatedAt = updatedAt, deletedAt = null, tags = tags, splits = splits
    )

    @Test
    fun oldServerEchoKeepsLocalTagsButARealRemoteEditWins() {
        val local = tx(100, "سفر", "خوراک|10")
        assertEquals("سفر", mergeRemoteTransaction(tx(100, null, null), local).tags)
        assertEquals("خوراک|10", mergeRemoteTransaction(tx(100, null, null), local).splits)
        assertNull(mergeRemoteTransaction(tx(200, null, null), local).tags)
        assertEquals("کار", mergeRemoteTransaction(tx(200, "کار", null), local).tags)
    }
}
