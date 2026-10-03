package com.personal.financemanager.sms

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SmsImportPreviewTest {
    private val message = InboxSms(1, "Bank Mellat", "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14",
        1_790_000_023_456L, 1_790_000_000_000L)
    private suspend fun report(rows: List<InboxSms>, known: Set<String> = emptySet(), truncated: Boolean = false) =
        SmsImportPreview.report(rows, emptyList(), known, 30, truncated)

    @Test fun previewCountsNewAndRepeatedBatchEntriesWithoutMutatingKnownKeys() = runBlocking {
        val known = emptySet<String>()
        val result = report(listOf(message, message.copy(id = 2)), known)
        assertEquals(2, result.recognizedTransactions)
        assertEquals(1, result.newTransactions)
        assertEquals(1, result.duplicateTransactions)
        assertTrue(known.isEmpty())
        assertEquals(listOf(1L, 2L), result.samples.map { it.inboxId })
    }
    @Test fun legacyOrSentIdentityIncludesDeletedRecords() = runBlocking {
        for (key in SmsIdentity.transactionKeys(message.sender, message.body, message.timestamp, message.receivedAt)) {
            assertEquals(0, report(listOf(message), setOf(key)).newTransactions)
        }
    }
    @Test fun twoRealEqualPurchasesAtDifferentTimesRemainNew() = runBlocking {
        val other = message.copy(id = 2, sentAt = message.timestamp + 1000, receivedAt = message.receivedAt + 1000)
        assertEquals(2, report(listOf(message, other)).newTransactions)
        assertEquals(2, report(listOf(message, other.copy(receivedAt = message.receivedAt))).newTransactions)
    }
    @Test fun receiptAndOrdinaryMessageAreNeverCountedAsNewTransactions() = runBlocking {
        val receipt = message.copy(sender = "SERVICE", body = "رسید خرید سرویس\nدرگاه بانک ملت\nمبلغ 850,000 ریال")
        val ordinary = message.copy(id = 3, sender = "FRIEND", body = "سلام")
        val result = report(listOf(receipt, ordinary))
        assertEquals(0, result.newTransactions)
        assertEquals(2, result.scanned)
    }
    @Test fun changedSelectionAndTruncationRequireFreshPreview() = runBlocking {
        val report = report(listOf(message))
        val plan = SmsImportPlan(listOf(message), emptyList(), report, 1, 2, 20_000)
        assertTrue(plan.stillMatches(listOf(message), emptyList(), false))
        assertFalse(plan.stillMatches(listOf(message.copy(body = "تغییر")), emptyList(), false))
        assertFalse(plan.stillMatches(emptyList(), emptyList(), false))
        assertFalse(plan.stillMatches(listOf(message), emptyList(), true))
    }
    @Test fun cancellationIsObservedDuringReadOnlyClassification() = runBlocking {
        var checkpoints = 0
        try {
            SmsImportPreview.report(listOf(message, message.copy(id = 2)), emptyList(), emptySet(), 30, false) {
                if (++checkpoints == 2) throw CancellationException("synthetic cancel")
            }
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { assertEquals(2, checkpoints) }
    }
    @Test fun samplesCanBeDisabledAndTruncationIsExplicit() = runBlocking {
        val result = SmsImportPreview.report(listOf(message), emptyList(), emptySet(), 7, true, maxSamples = 0)
        assertTrue(result.samples.isEmpty())
        assertTrue(result.truncated)
        assertEquals(7, result.daysBack)
        val receipt = message.copy(id = 2, sender = "SERVICE", body = "رسید خرید سرویس\nدرگاه بانک ملت\nمبلغ 850,000 ریال")
        val limited = SmsImportPreview.report(listOf(message, receipt), emptyList(), emptySet(), 30, false, maxSamples = 1)
        assertEquals(2L, limited.samples.single().inboxId)
    }
}
