package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TagReportTest {
    private fun tx(id: String, type: String, amount: Long, tags: String?, at: Long, category: String = "خوراک", splits: String? = null, contextKind: String? = null) =
        TransactionEntity(
            id = id, dedupeKey = id, type = type, amount = amount, amountUnit = "TOMAN", balanceAfter = null, balanceUnit = null,
            bankName = "ملت", accountHint = "1", sender = "S", rawSms = "", transactionAt = at, receivedAt = at, category = category,
            subcategory = null, note = null, status = "CONFIRMED", source = "SMS", confidence = 1.0, syncStatus = "SYNCED",
            merchantName = null, counterpartyHint = null, contextKind = contextKind, contextAmount = null, contextAmountUnit = null,
            feeAmount = null, suggestedCategory = null, suggestedReason = null, suggestionConfidence = null, createdAt = at,
            updatedAt = at, deletedAt = null, tags = tags, splits = splits
        )

    @Test
    fun totalsPerTagWithCategoryBreakdown() {
        val report = TagReport.build(
            listOf(
                tx("a", "EXPENSE", 1_000_000, "سفر مشهد", 10, category = "حمل‌ونقل"),
                tx("b", "EXPENSE", 600_000, "سفر مشهد,کار", 20, category = "خانه", splits = "خوراک|200000"),
                tx("c", "INCOME", 300_000, "کار", 30, category = "حقوق"),
                tx("d", "EXPENSE", 999, "سفر مشهد", 40, category = "انتقال", contextKind = "TRANSFER"),
                tx("e", "EXPENSE", 5, null, 50)
            )
        )
        val trip = report.single { it.tag == "سفر مشهد" }
        assertEquals(1_600_000L, trip.expenseToman)
        assertEquals(2, trip.transactionCount)
        assertEquals("حمل‌ونقل" to 1_000_000L, trip.topCategories.first())
        assertEquals(200_000L, trip.topCategories.first { it.first == "خوراک" }.second)
        val work = report.single { it.tag == "کار" }
        assertEquals(300_000L, work.incomeToman)
        assertEquals(listOf("کار", "سفر مشهد"), report.map { it.tag })
    }
}
