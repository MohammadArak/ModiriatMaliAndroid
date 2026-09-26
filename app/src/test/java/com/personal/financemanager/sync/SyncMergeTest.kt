package com.personal.financemanager.sync

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncMergeTest {
    private fun tx(rawSms: String, sender: String, category: String?) = TransactionEntity(
        id = "t1", dedupeKey = "k1", type = "EXPENSE", amount = 1_000L, amountUnit = "TOMAN",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = null,
        sender = sender, rawSms = rawSms, transactionAt = 1L, receivedAt = 1L, category = category,
        subcategory = null, note = null, status = "CONFIRMED", source = "SMS", confidence = 1.0,
        syncStatus = "SYNCED", merchantName = null, counterpartyHint = null, contextKind = null,
        contextAmount = null, contextAmountUnit = null, feeAmount = null, suggestedCategory = null,
        suggestedReason = null, suggestionConfidence = null, createdAt = 1L, updatedAt = 2L, deletedAt = null
    )

    @Test
    fun `pull keeps the device-only raw SMS and sender but takes server edits`() {
        val local = tx(rawSms = "برداشت ۸۵۰۰۰۰ ریال", sender = "+98700", category = null)
        val remote = tx(rawSms = "", sender = "***700", category = "خوراک")

        val merged = mergeRemoteTransaction(remote, local)

        assertEquals("برداشت ۸۵۰۰۰۰ ریال", merged.rawSms)
        assertEquals("+98700", merged.sender)
        assertEquals("خوراک", merged.category)
    }

    @Test
    fun `new rows from another device are stored as received`() {
        val remote = tx(rawSms = "", sender = "***700", category = "خوراک")

        assertEquals(remote, mergeRemoteTransaction(remote, null))
    }

    @Test
    fun `server text is used when this device kept no raw SMS`() {
        val local = tx(rawSms = "", sender = "", category = null)
        val remote = tx(rawSms = "[redacted]", sender = "***700", category = null)

        val merged = mergeRemoteTransaction(remote, local)

        assertEquals("[redacted]", merged.rawSms)
        assertEquals("***700", merged.sender)
    }

    @Test
    fun `server text obeys the local no-raw-SMS policy`() {
        val remote = tx(rawSms = "[redacted]", sender = "***700", category = null)

        val merged = mergeRemoteTransaction(remote, null) { "" }

        assertEquals("", merged.rawSms)
    }
}
