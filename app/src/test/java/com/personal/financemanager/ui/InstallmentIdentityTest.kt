package com.personal.financemanager.ui

import com.personal.financemanager.data.financialRow
import org.junit.Assert.*
import org.junit.Test

class InstallmentIdentityTest {
    private fun payment(id: String, amount: Long = 500_000, day: Int = 0) =
        financialRow(id, amount, 1_790_000_000_000L + day * 86_400_000L).copy(merchantName = "اسنپ پی")
    private fun bindings(rows: List<com.personal.financemanager.data.TransactionEntity>, id: String) = rows.associate { it.dedupeKey to id }

    @Test fun newPaymentDoesNotDetachTwelveInstalmentTotal() {
        val initial = listOf(payment("b"), payment("c", day = 30))
        val id = InstallmentTracker.build(initial).single().id
        val result = InstallmentTracker.build(initial + payment("d", 510_000, 60), mapOf(id to 12), bindings(initial, id)).single()
        assertEquals(id, result.id)
        assertEquals(12, result.totalCount)
        assertEquals(9, result.remainingCount)
        assertEquals(503_333L, result.amountToman)
    }
    @Test fun earlierHistoryAndServerIdMergeDoNotChangeIdentity() {
        val tx = payment("z", day = 30)
        val id = InstallmentTracker.build(listOf(tx)).single().id
        val result = InstallmentTracker.build(listOf(tx.copy(id = "server-id"), payment("a")), mapOf(id to 12), bindings(listOf(tx), id)).single()
        assertEquals(id, result.id)
        assertEquals(12, result.totalCount)
    }
    @Test fun editedAmountAndRemovedAnchorKeepOtherMembership() {
        val rows = listOf(payment("a"), payment("b", day = 30))
        val id = InstallmentTracker.build(rows).single().id
        val edited = InstallmentTracker.build(listOf(rows[1].copy(amount = 650_000)), mapOf(id to 12), bindings(rows, id)).single()
        assertEquals(id, edited.id)
        assertEquals(12, edited.totalCount)
    }
    @Test fun oldDriftingAmountKeyMigratesUnambiguously() {
        val rows = listOf(payment("a"), payment("b", day = 30), payment("c", 510_000, 60))
        val result = InstallmentTracker.build(rows, mapOf("M:اسنپ پی#500" to 12)).single()
        assertEquals(12, result.totalCount)
        assertEquals("M:اسنپ پی#500" to 12, InstallmentTracker.legacyAssignments(rows, listOf(result), mapOf("M:اسنپ پی#500" to 12))[result.id])
    }
    @Test fun legacyTotalIsNotAssignedToTwoSimilarLoans() {
        val rows = listOf(payment("a"), payment("b"))
        val result = InstallmentTracker.build(rows, mapOf("M:اسنپ پی#500" to 12), mapOf(rows[0].dedupeKey to "PLAN:one", rows[1].dedupeKey to "PLAN:two"))
        assertEquals(2, result.size)
        assertTrue(result.all { it.totalCount == null })
    }
    @Test fun ambiguousNewPaymentDoesNotMergeExplicitlySeparatedLoans() {
        val rows = listOf(payment("a"), payment("b", day = 1), payment("c", day = 30))
        val result = InstallmentTracker.build(rows, mapOf("PLAN:one" to 12, "PLAN:two" to 4),
            mapOf(rows[0].dedupeKey to "PLAN:one", rows[1].dedupeKey to "PLAN:two"))
        assertEquals(3, result.size)
        assertEquals(1, result.first { it.id == "PLAN:one" }.paidCount)
        assertEquals(1, result.first { it.id == "PLAN:two" }.paidCount)
        val moved = InstallmentTracker.build(rows, mapOf("PLAN:one" to 12, "PLAN:two" to 4),
            mapOf(rows[0].dedupeKey to "PLAN:one", rows[1].dedupeKey to "PLAN:two", rows[2].dedupeKey to "PLAN:two"))
        assertEquals(2, moved.size)
        assertEquals(2, moved.first { it.id == "PLAN:two" }.paidCount)
    }
    @Test fun twoLegacyKeysForOnePlanRemainAvailableForReview() {
        val rows = listOf(payment("a"))
        assertNull(InstallmentTracker.build(rows, mapOf("M:اسنپ پی#500" to 12, "M:اسنپ پی#501" to 24)).single().totalCount)
    }
}
