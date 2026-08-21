package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceAnalyticsTest {
    private val zone = ZoneId.systemDefault()
    private val now = LocalDate.of(2026, 8, 20)
        .atTime(12, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun detectsStableMonthlyRecurringExpense() {
        val rows = listOf(
            expense("r1", 500_000, "مبین نت", now - 60L * DAY),
            expense("r2", 510_000, "مبین نت", now - 30L * DAY),
            expense("today", 505_000, "مبین نت", now)
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = now)
        val recurring = snapshot.recurringExpenses.firstOrNull { it.identity.contains("مبین") }

        assertTrue(recurring != null)
        assertTrue(recurring!!.cadenceDays in 25..35)
        assertTrue(recurring.averageAmountToman in 490_000L..520_000L)
        assertTrue(recurring.confidence >= 0.75)
    }

    @Test
    fun flagsLargeMerchantExpenseAsAnomaly() {
        val rows = listOf(
            expense("a1", 110_000, "اسنپ", now - 70L * DAY),
            expense("a2", 120_000, "اسنپ", now - 45L * DAY),
            expense("a3", 100_000, "اسنپ", now - 20L * DAY),
            expense("big", 1_200_000, "اسنپ", now - DAY)
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = now)
        val anomaly = snapshot.anomalies.firstOrNull { it.transactionId == "big" }

        assertTrue(anomaly != null)
        assertTrue(anomaly!!.multiplier >= 5.0)
        assertTrue(anomaly.baselineToman in 100_000L..120_000L)
    }

    @Test
    fun forecastNeverDropsBelowAlreadySpentAmount() {
        val rows = listOf(
            expense("f1", 2_000_000, "فروشگاه", now - 5L * DAY),
            expense("f2", 1_000_000, "فروشگاه دوم", now - 2L * DAY)
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = now)

        assertEquals(3_000_000L, snapshot.expenseToman)
        assertTrue(snapshot.forecast.projectedMonthExpenseToman >= snapshot.expenseToman)
        assertTrue(snapshot.forecast.confidence in 0.35..0.95)
    }

    private fun expense(
        id: String,
        amountToman: Long,
        merchant: String,
        at: Long
    ): TransactionEntity = TransactionEntity(
        id = id,
        dedupeKey = "dedupe-$id",
        type = "EXPENSE",
        amount = amountToman,
        amountUnit = "TOMAN",
        balanceAfter = null,
        balanceUnit = null,
        bankName = "ملت",
        accountHint = null,
        sender = "BANK",
        rawSms = "test-$id",
        transactionAt = at,
        receivedAt = at,
        category = "خرید",
        subcategory = null,
        note = null,
        status = "CONFIRMED",
        source = "SMS",
        confidence = 1.0,
        syncStatus = "SYNCED",
        merchantName = merchant,
        counterpartyHint = null,
        contextKind = "PURCHASE",
        contextAmount = amountToman,
        contextAmountUnit = "TOMAN",
        feeAmount = null,
        suggestedCategory = "خرید",
        suggestedReason = "خرید از $merchant",
        suggestionConfidence = 0.9,
        createdAt = at,
        updatedAt = at,
        deletedAt = null
    )

    companion object {
        private const val DAY = 86_400_000L
    }
}
