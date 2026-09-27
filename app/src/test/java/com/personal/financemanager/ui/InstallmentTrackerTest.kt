package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.parser.BankSmsContextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentTrackerTest {
    private val day = 24L * 60L * 60L * 1000L
    private val start = 1_780_000_000_000L
    private var seq = 0

    private fun tx(
        amountToman: Long,
        dayOffset: Int,
        merchant: String? = null,
        category: String? = "اقساط و بدهی",
        contextKind: String? = merchant?.let { "PURCHASE" },
        counterparty: String? = null,
        status: String = "CONFIRMED",
        suggested: String? = null,
        confidence: Double? = null
    ) = TransactionEntity(
        id = "i${seq++}", dedupeKey = "k$seq", type = "EXPENSE", amount = amountToman, amountUnit = "TOMAN",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = "1234", sender = "S", rawSms = "",
        transactionAt = start + dayOffset * day, receivedAt = start, category = category, subcategory = null, note = null,
        status = status, source = "SMS", confidence = 1.0, syncStatus = "LOCAL_ONLY", merchantName = merchant,
        counterpartyHint = counterparty, contextKind = contextKind, contextAmount = null, contextAmountUnit = null,
        feeAmount = null, suggestedCategory = suggested, suggestedReason = null, suggestionConfidence = confidence,
        createdAt = 0, updatedAt = 0, deletedAt = null
    )

    @Test
    fun groupsMonthlyPaymentsAndPredictsTheNextOne() {
        val series = InstallmentTracker.build(
            listOf(tx(932_000, 0, "اسنپ پی"), tx(932_000, 30, "اسنپ پی"), tx(932_000, 61, "اسنپ پی"))
        ).single()
        assertEquals(3, series.paidCount)
        assertEquals(30, series.intervalDays)
        assertEquals(start + 91 * day, series.nextDueAt)
        assertNull(series.remainingCount)
    }

    @Test
    fun samePayeeWithDifferentAmountsIsTwoPlans() {
        val all = InstallmentTracker.build(
            listOf(
                tx(932_000, 0, "اسنپ پی"), tx(932_000, 30, "اسنپ پی"),
                tx(4_310_000, 10, "اسنپ پی"), tx(4_310_000, 40, "اسنپ پی")
            )
        )
        assertEquals(2, all.size)
        assertTrue(all.all { it.paidCount == 2 })
    }

    @Test
    fun userTotalGivesRemainingAndFinishedPlansSortLast() {
        val rows = listOf(tx(500_000, 0, "اسنپ پی"), tx(500_000, 30, "اسنپ پی"), tx(524_100, 0, category = null, contextKind = BankSmsContextParser.KIND_LOAN_REPAYMENT, counterparty = "قرارداد …0012"))
        val first = InstallmentTracker.build(rows)
        val snapp = first.first { it.title == "اسنپ پی" }
        val totals = mapOf(snapp.id to 2)
        val built = InstallmentTracker.build(rows, totals)
        val done = built.first { it.id == snapp.id }
        assertEquals(0, done.remainingCount)
        assertTrue(done.finished)
        assertEquals(done, built.last())
        assertEquals("قسط وام · قرارداد …0012", built.first().title)
    }

    @Test
    fun onlyConfidentPendingSuggestionsCount() {
        assertTrue(InstallmentTracker.isInstallment(tx(1, 0, "اسنپ پی", category = null, status = "PENDING", suggested = "اقساط و بدهی", confidence = 0.9)))
        assertFalse(InstallmentTracker.isInstallment(tx(1, 0, "دیجی پی", category = null, status = "PENDING", suggested = "اقساط و بدهی", confidence = 0.6)))
        assertFalse(InstallmentTracker.isInstallment(tx(1, 0, "اسنپ", category = "حمل‌ونقل")))
    }

    @Test
    fun overdueAfterGracePeriod() {
        val series = InstallmentTracker.build(listOf(tx(100_000, 0, "اسنپ پی"), tx(100_000, 30, "اسنپ پی"))).single()
        assertFalse(series.overdue(start + 62 * day))
        assertTrue(series.overdue(start + 64 * day))
        assertEquals(-4L, series.daysUntilDue(start + 64 * day))
    }

    @Test
    fun remainingDebtCountsAsALiabilityInNetWorth() {
        val summary = WealthAnalytics.build(bankLiquidityToman = 10_000_000, items = emptyList(), installmentDebtToman = 1_500_000)
        assertEquals(1_500_000L, summary.installmentDebtToman)
        assertEquals(8_500_000L, summary.netWorthToman)
        assertTrue(summary.breakdown.any { it.label.contains("اقساط") })
    }
}
