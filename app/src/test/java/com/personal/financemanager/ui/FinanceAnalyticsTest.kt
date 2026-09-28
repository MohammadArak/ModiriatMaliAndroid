package com.personal.financemanager.ui

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransferCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FinanceAnalyticsTest {
    private val zone = ZoneId.systemDefault()
    private val nowDate = LocalDate.of(2026, 8, 20)
    private val now = at(nowDate)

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
        assertEquals(AnomalySeverity.HIGH, anomaly.severity)
        assertTrue(anomaly.reason.isNotBlank())
    }

    @Test
    fun monthlyTotalsFollowPersianCalendarBoundaries() {
        val insidePersianMonth = at(LocalDate.of(2026, 7, 25))
        val beforePersianMonth = at(LocalDate.of(2026, 7, 22))

        val snapshot = FinanceAnalytics.build(
            listOf(
                expense("inside", 700_000, "فروشگاه", insidePersianMonth),
                expense("outside", 900_000, "فروشگاه", beforePersianMonth)
            ),
            nowMillis = now
        )

        assertEquals(700_000L, snapshot.expenseToman)
    }

    @Test
    fun comparesPersianMonthsAndBuildsCategoryDelta() {
        val currentRange = PersianDateFormatter.monthRange(nowDate)
        val previousRange = PersianDateFormatter.monthRange(currentRange.startInclusive.minusDays(1))
        val rows = listOf(
            expense(
                id = "current-food",
                amountToman = 2_000_000,
                merchant = "سوپرمارکت",
                at = at(currentRange.startInclusive.plusDays(4)),
                category = "خوراک"
            ),
            expense(
                id = "previous-food",
                amountToman = 1_000_000,
                merchant = "سوپرمارکت",
                at = at(previousRange.startInclusive.plusDays(4)),
                category = "خوراک"
            )
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = now)
        val category = snapshot.categories.single { it.name == "خوراک" }

        assertEquals(2_000_000L, snapshot.comparison.current.expenseToman)
        assertEquals(1_000_000L, snapshot.comparison.previous.expenseToman)
        assertEquals(2_000_000L, category.amountToman)
        assertEquals(1_000_000L, category.previousAmountToman)
        assertEquals(100.0, category.changePercent!!, 0.001)
        assertEquals(snapshot.comparison.current.label, snapshot.monthlyTrend.last().label)
        assertTrue(snapshot.monthlyTrend.last().isCurrent)
        assertEquals(6, snapshot.monthlyTrend.size)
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
        assertTrue(snapshot.forecast.lowEstimateToman >= snapshot.expenseToman)
        assertTrue(snapshot.forecast.highEstimateToman >= snapshot.forecast.projectedMonthExpenseToman)
        assertTrue(snapshot.forecast.confidence in 0.35..0.95)
    }

    @Test
    fun budgetProjectionWarnsBeforeActualLimitIsExceeded() {
        val range = PersianDateFormatter.monthRange(nowDate)
        val earlyDate = range.startInclusive.plusDays(9)
        val earlyNow = at(earlyDate)
        val rows = listOf(
            expense("food-1", 900_000, "فروشگاه", at(range.startInclusive.plusDays(1)), "خوراک"),
            expense("food-2", 600_000, "فروشگاه", at(range.startInclusive.plusDays(7)), "خوراک")
        )
        val budget = BudgetEntity(
            category = "خوراک",
            monthlyLimitToman = 2_000_000,
            enabled = true,
            createdAt = earlyNow,
            updatedAt = earlyNow,
            deletedAt = null
        )

        val snapshot = FinanceAnalytics.build(rows, listOf(budget), nowMillis = earlyNow)
        val progress = snapshot.budgets.single()

        assertEquals(1_500_000L, progress.spentToman)
        assertTrue(progress.ratio < 1.0)
        assertTrue(progress.projectedToman > progress.limitToman)
        assertEquals(BudgetHealth.EXCEEDED, progress.health)
        assertTrue(snapshot.budgetOverview.projectedOverrunToman > 0L)
    }

    @Test
    fun suggestsBudgetFromThreeCompletedPersianMonths() {
        val currentRange = PersianDateFormatter.monthRange(nowDate)
        val completedRanges = mutableListOf<PersianMonthRange>()
        var cursor = PersianDateFormatter.monthRange(currentRange.startInclusive.minusDays(1))
        repeat(3) {
            completedRanges += cursor
            cursor = PersianDateFormatter.monthRange(cursor.startInclusive.minusDays(1))
        }
        val rows = completedRanges.mapIndexed { index, range ->
            expense(
                id = "history-$index",
                amountToman = 1_000_000L + index * 100_000L,
                merchant = "رستوران",
                at = at(range.startInclusive.plusDays(5)),
                category = "خوراک"
            )
        } + expense(
            id = "current",
            amountToman = 500_000L,
            merchant = "رستوران",
            at = at(currentRange.startInclusive.plusDays(3)),
            category = "خوراک"
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = now)
        val suggestion = snapshot.budgetSuggestions.firstOrNull { it.category == "خوراک" }

        assertNotNull(suggestion)
        assertTrue(suggestion!!.monthsObserved >= 2)
        assertTrue(suggestion.averageMonthlyExpenseToman >= 900_000L)
        assertTrue(suggestion.recommendedLimitToman >= suggestion.averageMonthlyExpenseToman)
        assertEquals(0L, suggestion.recommendedLimitToman % 50_000L)
    }

    @Test
    fun deletedBudgetCategoryDoesNotImmediatelyReturnAsSuggestion() {
        val currentRange = PersianDateFormatter.monthRange(nowDate)
        val rows = listOf(
            expense(
                id = "current-food",
                amountToman = 1_200_000L,
                merchant = "رستوران",
                at = at(currentRange.startInclusive.plusDays(3)),
                category = "خوراک"
            )
        )
        val deletedBudget = BudgetEntity(
            category = "خوراک",
            monthlyLimitToman = 2_000_000L,
            enabled = true,
            createdAt = now - DAY,
            updatedAt = now,
            deletedAt = now
        )

        val snapshot = FinanceAnalytics.build(rows, listOf(deletedBudget), nowMillis = now)

        assertTrue(snapshot.budgets.isEmpty())
        assertTrue(snapshot.budgetSuggestions.none { it.category == "خوراک" })
    }

    @Test
    fun comparisonUsesSameElapsedPersianDaysForExpensePace() {
        val currentRange = PersianDateFormatter.monthRange(nowDate)
        val previousRange = PersianDateFormatter.monthRange(currentRange.startInclusive.minusDays(1))
        val rows = listOf(
            expense("current", 2_000_000L, "فروشگاه", at(currentRange.startInclusive.plusDays(3))),
            expense("previous", 1_000_000L, "فروشگاه", at(previousRange.startInclusive.plusDays(3))),
            expense(
                "previous-late",
                10_000_000L,
                "فروشگاه",
                at(previousRange.endExclusive.minusDays(1))
            )
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = at(currentRange.startInclusive.plusDays(9)))

        assertEquals(2_000_000L, snapshot.comparison.currentComparableExpenseToman)
        assertEquals(1_000_000L, snapshot.comparison.previousComparableExpenseToman)
        assertEquals(100.0, snapshot.comparison.expensePaceChangePercent!!, 0.001)
    }

    @Test
    fun unknownAmountUnitDoesNotPolluteReports() {
        val row = expense("unknown", 9_000_000L, "نامشخص", now).copy(amountUnit = "UNKNOWN")

        val snapshot = FinanceAnalytics.build(listOf(row), nowMillis = now)

        assertEquals(0L, snapshot.expenseToman)
        assertTrue(snapshot.categories.isEmpty())
        assertEquals(0L, snapshot.forecast.spentSoFarToman)
    }

    @Test
    fun ownAccountTransfersStayOutOfExpenseButPaymentsCount() {
        val own = expense("own", 2_000_000, "", now - DAY, TransferCategories.OWN_OUT)
            .copy(merchantName = null, contextKind = "TRANSFER", counterpartyHint = "حساب پس‌انداز")
        val paid = expense("paid", 300_000, "", now - DAY, "خرید")
            .copy(merchantName = null, contextKind = "TRANSFER", counterpartyHint = "فروشگاه")
        val legacy = expense("legacy", 100_000, "", now - DAY, TransferCategories.LEGACY)
            .copy(merchantName = null, contextKind = "TRANSFER", counterpartyHint = "کسی")

        val snapshot = FinanceAnalytics.build(listOf(own, paid, legacy), nowMillis = now)

        // The own-account move is neither income nor expense; the payment counts as shopping,
        // and a row confirmed before 2.6.0 keeps counting as expense.
        assertEquals(400_000L, snapshot.expenseToman)
        assertTrue(isTransferTransaction(own))
        assertTrue(!isTransferTransaction(paid))
        assertTrue(isTransferTransaction(legacy))
        assertEquals(listOf(TransferCategories.OWN_OUT) + FinanceCategories.filter { it != "انتقال" }, CategoryCatalog.forTransaction(own))
    }

    @Test
    fun paceIsARunningTotalAndPayeesAreRankedByAmount() {
        val range = PersianDateFormatter.monthRange(nowDate)
        val rows = listOf(
            expense("p1", 100_000, "نانوایی", at(range.startInclusive)),
            expense("p2", 300_000, "فروشگاه", at(range.startInclusive.plusDays(1))),
            expense("p3", 50_000, "نانوایی", at(range.startInclusive.plusDays(1)))
        )

        val snapshot = FinanceAnalytics.build(rows, nowMillis = at(range.startInclusive.plusDays(2)))
        val pace = snapshot.pace!!

        assertEquals(listOf(100_000L, 450_000L, 450_000L), pace.current)
        assertEquals(range.lengthInDays, pace.daysInMonth)
        assertEquals(listOf("فروشگاه", "نانوایی"), snapshot.topPayees.map { it.name })
        assertEquals(2, snapshot.topPayees[1].count)
    }

    private fun at(date: LocalDate): Long = date
        .atTime(12, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    private fun expense(
        id: String,
        amountToman: Long,
        merchant: String,
        at: Long,
        category: String = "خرید"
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
        category = category,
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
        suggestedCategory = category,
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
