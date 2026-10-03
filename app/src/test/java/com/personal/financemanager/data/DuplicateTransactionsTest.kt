package com.personal.financemanager.data

import org.junit.Assert.*
import org.junit.Test

class DuplicateTransactionsTest {
    private fun first() = financialRow("first").copy(category = "خوراک", balanceAfter = null, balanceUnit = null,
        transactionAt = 1_790_000_000_000L, receivedAt = 1_790_000_023_456L)
    private fun legacy() = first().copy(id = "legacy", dedupeKey = "legacy-key", source = "SMS_IMPORT", transactionAt = first().receivedAt)

    @Test fun legacySentReceivedMismatchIsSuggestedWithoutChangingRows() {
        val rows = listOf(first().copy(note = "یادداشت", tags = "خرید"), legacy())
        val original = rows.toList()
        val report = DuplicateTransactions.review(rows)
        assertEquals(DuplicateEvidence.SENT_RECEIVED_TIME, report.candidates.single().evidence)
        assertEquals(original, rows)
    }
    @Test fun equalRealPurchasesAloneAreNotCandidates() {
        val other = first().copy(id = "other", dedupeKey = "other", transactionAt = first().transactionAt + 1000,
            receivedAt = first().receivedAt + 1000)
        assertTrue(DuplicateTransactions.review(listOf(first(), other)).candidates.isEmpty())
    }
    @Test fun oppositeTransferSidesDifferentAccountsAndUnitsStaySeparate() {
        for (other in listOf(legacy().copy(type = "INCOME"), legacy().copy(accountHint = "5678"),
            legacy().copy(amountUnit = "RIAL"), legacy().copy(sender = "OTHER"))) {
            assertNull(DuplicateTransactions.evidence(first(), other))
        }
    }
    @Test fun sameMessageRequiresCloseTimeAndSameAccount() {
        val one = first().copy(rawSms = "متن مصنوعی خرید")
        assertEquals(DuplicateEvidence.SAME_MESSAGE, DuplicateTransactions.evidence(one, legacy().copy(rawSms = one.rawSms, receivedAt = first().receivedAt + 1)))
        assertNull(DuplicateTransactions.evidence(one, legacy().copy(rawSms = one.rawSms, transactionAt = first().transactionAt + 120_001)))
    }
    @Test fun missingBodyNeedsIndependentEvidence() {
        val other = legacy().copy(receivedAt = first().receivedAt + 1)
        assertNull(DuplicateTransactions.evidence(first(), other))
        assertEquals(DuplicateEvidence.SAME_BALANCE, DuplicateTransactions.evidence(
            first().copy(balanceAfter = 100_000, balanceUnit = "TOMAN"), other.copy(balanceAfter = 100_000, balanceUnit = "TOMAN")))
    }
    @Test fun tombstonesManualRowsMissingAccountsAndUnknownUnitsAreExcluded() {
        for (other in listOf(legacy().copy(deletedAt = 123), legacy().copy(source = "MANUAL"),
            legacy().copy(accountHint = null), legacy().copy(amountUnit = "UNKNOWN"))) {
            assertNull(DuplicateTransactions.evidence(first(), other))
        }
    }
    @Test fun keepBothDecisionExpiresOnEditButNotOnSyncAck() {
        val candidate = DuplicateTransactions.review(listOf(first(), legacy())).candidates.single()
        assertTrue(DuplicateTransactions.review(listOf(first(), legacy()), setOf(candidate.decisionKey)).candidates.isEmpty())
        assertTrue(DuplicateTransactions.review(listOf(first().copy(syncStatus = "SYNCED"), legacy()), setOf(candidate.decisionKey)).candidates.isEmpty())
        assertEquals(1, DuplicateTransactions.review(listOf(first().copy(note = "تازه", updatedAt = first().updatedAt + 1), legacy()), setOf(candidate.decisionKey)).candidates.size)
    }
    @Test fun candidateCapIsExplicitAndDeterministic() {
        val rows = (0..3).map { first().copy(id = "row-$it", dedupeKey = "key-$it", rawSms = "نمونه") }
        val report = DuplicateTransactions.review(rows, maxCandidates = 2)
        assertEquals(2, report.candidates.size)
        assertTrue(report.truncated)
        assertEquals(report, DuplicateTransactions.review(rows.reversed(), maxCandidates = 2))
    }
    @Test fun uniqueNaturalIdentityAndMissingBankDoNotProduceSuggestions() {
        assertNull(DuplicateTransactions.evidence(first(), legacy().copy(dedupeKey = first().dedupeKey)))
        assertNull(DuplicateTransactions.evidence(first(), legacy().copy(bankName = null)))
    }
}
