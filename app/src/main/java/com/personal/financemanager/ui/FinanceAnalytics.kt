package com.personal.financemanager.ui

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransferCategories
import com.personal.financemanager.data.TransactionSplits
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.parser.GenericBankSmsParser
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

internal data class CategorySlice(
    val name: String,
    val amountToman: Long,
    val previousAmountToman: Long = 0L,
    val transactionCount: Int = 0,
    val averageAmountToman: Long = 0L,
    val sharePercent: Double = 0.0,
    val changePercent: Double? = null
)

internal data class DayPoint(val label: String, val expenseToman: Long, val incomeToman: Long)
internal data class FinanceInsight(val title: String, val body: String, val tone: InsightTone)
internal enum class InsightTone { GOOD, WARNING, INFO }

internal enum class BudgetHealth { ON_TRACK, WATCH, EXCEEDED }

internal data class BudgetProgress(
    val category: String,
    val spentToman: Long,
    val limitToman: Long,
    val ratio: Double,
    val remainingToman: Long,
    val projectedToman: Long = spentToman,
    val projectedRatio: Double = ratio,
    val health: BudgetHealth = BudgetHealth.ON_TRACK,
    val recommendedLimitToman: Long = limitToman
)

internal data class BudgetOverview(
    val totalLimitToman: Long,
    val spentToman: Long,
    val remainingToman: Long,
    val projectedToman: Long,
    val projectedOverrunToman: Long,
    val activeCount: Int,
    val onTrackCount: Int,
    val watchCount: Int,
    val exceededCount: Int
)

internal data class BudgetSuggestion(
    val category: String,
    val recommendedLimitToman: Long,
    val averageMonthlyExpenseToman: Long,
    val currentProjectedToman: Long,
    val monthsObserved: Int,
    val basisLabel: String
)

internal data class MonthSummary(
    val label: String,
    val startAt: Long,
    val endAt: Long,
    val incomeToman: Long,
    val expenseToman: Long,
    val netToman: Long,
    val savingsRate: Double,
    val transactionCount: Int,
    val pendingCount: Int
)

internal data class MetricDelta(
    val currentToman: Long,
    val previousToman: Long,
    val deltaToman: Long,
    val changePercent: Double?
)

internal data class MonthComparison(
    val current: MonthSummary,
    val previous: MonthSummary,
    val income: MetricDelta,
    val expense: MetricDelta,
    val net: MetricDelta,
    val currentComparableExpenseToman: Long,
    val previousComparableExpenseToman: Long,
    val expensePaceChangePercent: Double?
)

internal data class MonthlyTrendPoint(
    val label: String,
    val incomeToman: Long,
    val expenseToman: Long,
    val netToman: Long,
    val isCurrent: Boolean
)

internal data class ForecastSummary(
    val spentSoFarToman: Long,
    val incomeSoFarToman: Long,
    val projectedMonthExpenseToman: Long,
    val projectedMonthNetToman: Long,
    val lowEstimateToman: Long,
    val highEstimateToman: Long,
    val expectedRecurringToman: Long,
    val remainingProjectedToman: Long,
    val previousMonthExpenseToman: Long,
    val historicalBaselineToman: Long,
    val paceChangePercent: Double?,
    val dailyAverageExpenseToman: Long,
    val projectedBudgetOverrunToman: Long,
    val daysElapsed: Int,
    val daysRemaining: Int,
    val daysInMonth: Int,
    val confidence: Double
)

internal data class RecurringExpensePrediction(
    val identity: String,
    val category: String?,
    val averageAmountToman: Long,
    val occurrenceCount: Int,
    val cadenceDays: Int,
    val nextExpectedAt: Long,
    val daysUntilNext: Long,
    val confidence: Double
)

internal enum class AnomalySeverity { MEDIUM, HIGH }

internal data class AnomalyExpense(
    val transactionId: String,
    val identity: String,
    val category: String?,
    val amountToman: Long,
    val baselineToman: Long,
    val multiplier: Double,
    val transactionAt: Long,
    val severity: AnomalySeverity = AnomalySeverity.MEDIUM,
    val reason: String = ""
)

internal data class FinanceSnapshot(
    val incomeToman: Long,
    val expenseToman: Long,
    val netToman: Long,
    val savingsRate: Double,
    val categories: List<CategorySlice>,
    val days: List<DayPoint>,
    val budgets: List<BudgetProgress>,
    val budgetOverview: BudgetOverview,
    val budgetSuggestions: List<BudgetSuggestion>,
    val comparison: MonthComparison,
    val monthlyTrend: List<MonthlyTrendPoint>,
    val forecast: ForecastSummary,
    val recurringExpenses: List<RecurringExpensePrediction>,
    val anomalies: List<AnomalyExpense>,
    val accounts: List<AccountSummary>,
    val totalLiquidityToman: Long,
    val internalTransfers: List<InternalTransferMatch>,
    val wealth: WealthSummary,
    val insights: List<FinanceInsight>,
    val pace: SpendingPace? = null,
    val topPayees: List<PayeeTotal> = emptyList(),
    val reportScope: FinanceReportScope = FinanceReportScope.ALL_RECORDED,
    val pendingReviewCount: Int = comparison.current.pendingCount
)

/**
 * Month-to-date spending as a running total per day, beside last month's full curve:
 * the "am I spending faster than last month?" chart. Index 0 is the first of the month.
 */
internal data class SpendingPace(
    val daysInMonth: Int,
    val current: List<Long>,
    val previous: List<Long>
)

/** Where this month's money went, by merchant or transfer destination. */
internal data class PayeeTotal(val name: String, val amountToman: Long, val count: Int)

private data class RecurringInternal(
    val key: String,
    val prediction: RecurringExpensePrediction,
    val stableTransactionIds: Set<String>
)

private data class MonthPeriod(
    val range: PersianMonthRange,
    val startAt: Long,
    val endAt: Long,
    val rows: List<TransactionEntity>,
    val summary: MonthSummary
)

internal object FinanceAnalytics {
    fun build(
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity> = emptyList(),
        wealthItems: List<WealthItemEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        installmentTotals: Map<String, Int> = emptyMap(),
        installmentBindings: Map<String, String> = emptyMap(),
        reportScope: FinanceReportScope = FinanceReportScope.ALL_RECORDED
    ): FinanceSnapshot {
        val zone = ZoneId.systemDefault()
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val rawReal = transactions.filter { !it.source.startsWith("DEMO") }
        val accountAnalysis = AccountAnalytics.build(rawReal, nowMillis)
        val installmentDebt = InstallmentTracker.build(rawReal, installmentTotals, installmentBindings)
            .filterNot { it.finished }
            .sumOf { it.remainingToman ?: 0L }
        val wealth = WealthAnalytics.build(accountAnalysis.totalLiquidityToman, wealthItems, installmentDebt)
        val reportRows = rawReal.filter(reportScope::includes)
        val reportingMatches = if (reportScope == FinanceReportScope.ALL_RECORDED) accountAnalysis.internalTransfers
            else AccountAnalytics.build(reportRows, nowMillis).internalTransfers
        val real = TransferReporting.rows(reportRows, reportingMatches)

        val currentRange = PersianDateFormatter.monthRange(now.toLocalDate())
        val previousRange = PersianDateFormatter.monthRange(currentRange.startInclusive.minusDays(1))
        val current = buildPeriod(real, currentRange, zone)
        val previous = buildPeriod(real, previousRange, zone)
        val month = current.rows
        val income = current.summary.incomeToman
        val expense = current.summary.expenseToman
        val net = current.summary.netToman
        val savingsRate = current.summary.savingsRate
        val daysElapsed = PersianDateFormatter.jalaliDayOfMonth(now.toLocalDate())
            .coerceIn(1, currentRange.lengthInDays)

        val previousComparableEnd = previousRange.startInclusive
            .plusDays(min(daysElapsed, previousRange.lengthInDays).toLong())
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        val currentComparableExpense = month
            .asSequence()
            .filter { it.type == "EXPENSE" && it.transactionAt <= nowMillis }
            .sumOf(::amountToman)
        val previousComparableExpense = previous.rows
            .asSequence()
            .filter { it.type == "EXPENSE" && it.transactionAt < previousComparableEnd }
            .sumOf(::amountToman)
        val comparison = MonthComparison(
            current = current.summary,
            previous = previous.summary,
            income = metricDelta(income, previous.summary.incomeToman),
            expense = metricDelta(expense, previous.summary.expenseToman),
            net = metricDelta(net, previous.summary.netToman),
            currentComparableExpenseToman = currentComparableExpense,
            previousComparableExpenseToman = previousComparableExpense,
            expensePaceChangePercent = percentChange(currentComparableExpense, previousComparableExpense)
        )

        val previousExpenseByCategory = expenseByCategory(previous.rows)
        val currentExpenseRows = month.filter { it.type == "EXPENSE" && amountToman(it) > 0L }
        // A split transaction contributes each part to its own category.
        val categories = currentExpenseRows
            .flatMap { tx -> categoryParts(tx).map { (name, part) -> name to part } }
            .groupBy({ it.first }, { it.second })
            .map { (name, parts) ->
                val amount = parts.sum()
                val oldAmount = previousExpenseByCategory[name] ?: 0L
                CategorySlice(
                    name = name,
                    amountToman = amount,
                    previousAmountToman = oldAmount,
                    transactionCount = parts.size,
                    averageAmountToman = if (parts.isEmpty()) 0L else amount / parts.size,
                    sharePercent = if (expense > 0L) amount.toDouble() / expense * 100.0 else 0.0,
                    changePercent = percentChange(amount, oldAmount)
                )
            }
            .sortedByDescending { it.amountToman }

        val pace = SpendingPace(
            daysInMonth = currentRange.lengthInDays,
            current = cumulativeExpenseByDay(month, currentRange, daysElapsed, zone),
            previous = cumulativeExpenseByDay(previous.rows, previousRange, previousRange.lengthInDays, zone)
        )
        val topPayees = currentExpenseRows
            .mapNotNull { tx ->
                val name = tx.merchantName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: tx.counterpartyHint?.trim()?.takeIf { it.isNotEmpty() }
                name?.let { it to amountToman(tx) }
            }
            .groupBy({ it.first }, { it.second })
            .map { (name, amounts) -> PayeeTotal(name, amounts.sum(), amounts.size) }
            .sortedByDescending { it.amountToman }
            .take(5)

        val days = (6 downTo 0).map { offset ->
            val date = now.toLocalDate().minusDays(offset.toLong())
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val rows = real.filter { it.transactionAt in start until end }
            DayPoint(
                label = MoneyFormatter.toPersianDigits(PersianDateFormatter.jalaliDayOfMonth(date).toString()),
                expenseToman = rows.filter { it.type == "EXPENSE" }.sumOf(::amountToman),
                incomeToman = rows.filter(::countsAsIncome).sumOf(::amountToman)
            )
        }

        val trendPeriods = monthRangesEndingAt(currentRange, 6)
        val monthlyTrend = trendPeriods.mapIndexed { index, range ->
            val period = buildPeriod(real, range, zone)
            MonthlyTrendPoint(
                label = period.summary.label,
                incomeToman = period.summary.incomeToman,
                expenseToman = period.summary.expenseToman,
                netToman = period.summary.netToman,
                isCurrent = index == trendPeriods.lastIndex
            )
        }

        val recurringInternal = detectRecurring(real, nowMillis, current.endAt)
        val recurring = recurringInternal
            .map { it.prediction }
            .sortedWith(compareBy<RecurringExpensePrediction> { it.nextExpectedAt }.thenByDescending { it.confidence })

        val historyPeriods = monthRangesEndingAt(previousRange, 3)
        val historyCategoryMaps = historyPeriods.map { range ->
            expenseByCategory(buildPeriod(real, range, zone).rows)
        }
        val historyExpenseTotals = historyPeriods.map { range ->
            buildPeriod(real, range, zone).summary.expenseToman
        }

        val spentByCategory = categories.associate { it.name to it.amountToman }
        val budgetProgress = budgets
            .filter { it.enabled && it.monthlyLimitToman > 0L && it.deletedAt == null }
            .map { budget ->
                val spent = spentByCategory[budget.category] ?: 0L
                val projected = projectCategoryExpense(
                    category = budget.category,
                    currentRows = currentExpenseRows,
                    recurring = recurringInternal,
                    nowMillis = nowMillis,
                    monthEnd = current.endAt,
                    daysElapsed = daysElapsed,
                    daysInMonth = currentRange.lengthInDays,
                    historyCategoryMaps = historyCategoryMaps
                ).coerceAtLeast(spent)
                val ratio = spent.toDouble() / budget.monthlyLimitToman.toDouble()
                val projectedRatio = projected.toDouble() / budget.monthlyLimitToman.toDouble()
                val health = when {
                    ratio >= 1.0 || projectedRatio >= 1.0 -> BudgetHealth.EXCEEDED
                    ratio >= 0.85 || projectedRatio >= 0.90 -> BudgetHealth.WATCH
                    else -> BudgetHealth.ON_TRACK
                }
                BudgetProgress(
                    category = budget.category,
                    spentToman = spent,
                    limitToman = budget.monthlyLimitToman,
                    ratio = ratio,
                    remainingToman = budget.monthlyLimitToman - spent,
                    projectedToman = projected,
                    projectedRatio = projectedRatio,
                    health = health,
                    recommendedLimitToman = roundBudget(max(projected, budget.monthlyLimitToman))
                )
            }
            .sortedWith(compareByDescending<BudgetProgress> { it.health.ordinal }.thenByDescending { it.projectedRatio })

        val budgetOverview = BudgetOverview(
            totalLimitToman = budgetProgress.sumOf { it.limitToman },
            spentToman = budgetProgress.sumOf { it.spentToman },
            remainingToman = budgetProgress.sumOf { it.remainingToman }.coerceAtLeast(0L),
            projectedToman = budgetProgress.sumOf { it.projectedToman },
            projectedOverrunToman = budgetProgress.sumOf { (it.projectedToman - it.limitToman).coerceAtLeast(0L) },
            activeCount = budgetProgress.size,
            onTrackCount = budgetProgress.count { it.health == BudgetHealth.ON_TRACK },
            watchCount = budgetProgress.count { it.health == BudgetHealth.WATCH },
            exceededCount = budgetProgress.count { it.health == BudgetHealth.EXCEEDED }
        )

        // Keep a soft-deleted category suppressed from suggestions. The user can still
        // recreate it explicitly, but deleting a budget must not make the same suggestion
        // reappear immediately.
        val existingBudgetCategories = budgets
            .map { it.category }
            .toSet()
        val candidateCategories = (spentByCategory.keys + historyCategoryMaps.flatMap { it.keys })
            .filterNot { it == "انتقال" || it == "بدون دسته" }
            .distinct()
        val budgetSuggestions = candidateCategories.mapNotNull { category ->
            if (category in existingBudgetCategories) return@mapNotNull null
            val historyValues = historyCategoryMaps.map { it[category] ?: 0L }
            val observed = historyValues.count { it > 0L }
            val historicalAverage = if (historyValues.isEmpty()) 0L else historyValues.average().roundToLong()
            val projected = projectCategoryExpense(
                category = category,
                currentRows = currentExpenseRows,
                recurring = recurringInternal,
                nowMillis = nowMillis,
                monthEnd = current.endAt,
                daysElapsed = daysElapsed,
                daysInMonth = currentRange.lengthInDays,
                historyCategoryMaps = historyCategoryMaps
            )
            val base = max(projected, historicalAverage)
            if (base < MIN_BUDGET_SUGGESTION_TOMAN) return@mapNotNull null
            val basis = when {
                observed >= 2 && projected > historicalAverage * 1.20 -> "روند این ماه و سابقه قبلی"
                observed >= 2 -> "میانگین سه ماه گذشته"
                else -> "روند ماه جاری"
            }
            BudgetSuggestion(
                category = category,
                recommendedLimitToman = roundBudget((base * 1.10).roundToLong()),
                averageMonthlyExpenseToman = historicalAverage,
                currentProjectedToman = projected,
                monthsObserved = observed,
                basisLabel = basis
            )
        }.sortedByDescending { it.recommendedLimitToman }.take(5)

        val forecast = buildForecast(
            month = month,
            monthIncome = income,
            monthExpense = expense,
            recurring = recurringInternal,
            nowMillis = nowMillis,
            monthEnd = current.endAt,
            daysElapsed = daysElapsed,
            daysInMonth = currentRange.lengthInDays,
            historyExpenseTotals = historyExpenseTotals,
            previousMonthExpense = previous.summary.expenseToman,
            paceChangePercent = comparison.expensePaceChangePercent,
            projectedBudgetOverrun = budgetOverview.projectedOverrunToman
        )
        val anomalies = detectAnomalies(real, current.startAt, nowMillis)
        val insights = buildInsights(
            transactions = transactions,
            accountAnalysis = accountAnalysis.copy(internalTransfers = reportingMatches),
            wealth = wealth,
            categories = categories,
            budgetProgress = budgetProgress,
            comparison = comparison,
            forecast = forecast,
            recurring = recurring,
            anomalies = anomalies,
            income = income,
            expense = expense,
            savingsRate = savingsRate
        )

        return FinanceSnapshot(
            incomeToman = income,
            expenseToman = expense,
            netToman = net,
            savingsRate = savingsRate,
            categories = categories,
            days = days,
            pace = pace,
            topPayees = topPayees,
            budgets = budgetProgress,
            budgetOverview = budgetOverview,
            budgetSuggestions = budgetSuggestions,
            comparison = comparison,
            monthlyTrend = monthlyTrend,
            forecast = forecast,
            recurringExpenses = recurring.take(8),
            anomalies = anomalies.take(6),
            accounts = accountAnalysis.accounts,
            totalLiquidityToman = accountAnalysis.totalLiquidityToman,
            internalTransfers = reportingMatches.take(20),
            wealth = wealth,
            insights = insights,
            reportScope = reportScope,
            pendingReviewCount = rawReal.count { tx ->
                tx.deletedAt == null && tx.status == "PENDING" &&
                    tx.transactionAt in current.startAt until current.endAt
            }
        )
    }

    private fun buildPeriod(
        transactions: List<TransactionEntity>,
        range: PersianMonthRange,
        zone: ZoneId
    ): MonthPeriod {
        val start = range.startInclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = range.endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = transactions.filter { it.transactionAt in start until end }
        val income = rows.filter(::countsAsIncome).sumOf(::amountToman)
        val expense = rows.filter { it.type == "EXPENSE" }.sumOf(::amountToman)
        val net = income - expense
        val savingsRate = if (income > 0L) {
            (net.toDouble() / income.toDouble() * 100.0).coerceIn(-999.0, 100.0)
        } else 0.0
        return MonthPeriod(
            range = range,
            startAt = start,
            endAt = end,
            rows = rows,
            summary = MonthSummary(
                label = PersianDateFormatter.monthLabel(range.startInclusive),
                startAt = start,
                endAt = end,
                incomeToman = income,
                expenseToman = expense,
                netToman = net,
                savingsRate = savingsRate,
                transactionCount = rows.count { amountToman(it) > 0L && it.type in setOf("INCOME", "EXPENSE") },
                pendingCount = rows.count { it.status == "PENDING" }
            )
        )
    }

    private fun cumulativeExpenseByDay(
        rows: List<TransactionEntity>,
        range: PersianMonthRange,
        dayCount: Int,
        zone: ZoneId
    ): List<Long> {
        val perDay = LongArray(dayCount.coerceAtLeast(0))
        rows.filter { it.type == "EXPENSE" }.forEach { tx ->
            val date = Instant.ofEpochMilli(tx.transactionAt).atZone(zone).toLocalDate()
            val index = ChronoUnit.DAYS.between(range.startInclusive, date).toInt()
            if (index in perDay.indices) perDay[index] += amountToman(tx)
        }
        var running = 0L
        return perDay.map { running += it; running }
    }

    private fun monthRangesEndingAt(lastRange: PersianMonthRange, count: Int): List<PersianMonthRange> {
        val result = mutableListOf<PersianMonthRange>()
        var range = lastRange
        repeat(count.coerceAtLeast(0)) {
            result += range
            range = PersianDateFormatter.monthRange(range.startInclusive.minusDays(1))
        }
        return result.asReversed()
    }

    private fun projectCategoryExpense(
        category: String,
        currentRows: List<TransactionEntity>,
        recurring: List<RecurringInternal>,
        nowMillis: Long,
        monthEnd: Long,
        daysElapsed: Int,
        daysInMonth: Int,
        historyCategoryMaps: List<Map<String, Long>>
    ): Long {
        val rows = currentRows.filter { effectiveCategory(it) == category }
        val spent = rows.sumOf(::amountToman)
        val recurringIds = recurring
            .filter { it.prediction.category == category }
            .flatMap { it.stableTransactionIds }
            .toSet()
        val recurringSpent = rows.filter { it.id in recurringIds }.sumOf(::amountToman)
        val variableSpent = (spent - recurringSpent).coerceAtLeast(0L)
        val paceProjection = if (daysElapsed <= 2) {
            variableSpent
        } else {
            (variableSpent.toDouble() / daysElapsed.toDouble() * daysInMonth.toDouble()).roundToLong()
        }
        val expectedRecurring = recurring
            .filter { it.prediction.category == category && it.prediction.nextExpectedAt in nowMillis until monthEnd }
            .sumOf { it.prediction.averageAmountToman }
        val currentProjection = recurringSpent + paceProjection + expectedRecurring
        val historyAverage = if (historyCategoryMaps.isEmpty()) 0L else {
            historyCategoryMaps.map { it[category] ?: 0L }.average().roundToLong()
        }
        val historyWeight = when {
            historyAverage <= 0L -> 0.0
            daysElapsed <= 5 -> 0.55
            daysElapsed <= 10 -> 0.35
            else -> 0.15
        }
        return (currentProjection * (1.0 - historyWeight) + historyAverage * historyWeight)
            .roundToLong()
            .coerceAtLeast(spent)
    }

    private fun buildForecast(
        month: List<TransactionEntity>,
        monthIncome: Long,
        monthExpense: Long,
        recurring: List<RecurringInternal>,
        nowMillis: Long,
        monthEnd: Long,
        daysElapsed: Int,
        daysInMonth: Int,
        historyExpenseTotals: List<Long>,
        previousMonthExpense: Long,
        paceChangePercent: Double?,
        projectedBudgetOverrun: Long
    ): ForecastSummary {
        val recurringIds = recurring.flatMap { it.stableTransactionIds }.toSet()
        val recurringSpent = month
            .filter { it.type == "EXPENSE" && it.id in recurringIds }
            .sumOf(::amountToman)
        val variableSpent = (monthExpense - recurringSpent).coerceAtLeast(0L)
        val projectedVariable = if (daysElapsed <= 2) {
            variableSpent
        } else {
            (variableSpent.toDouble() / daysElapsed.toDouble() * daysInMonth.toDouble()).roundToLong()
        }
        val expectedRecurring = recurring
            .filter { it.prediction.nextExpectedAt in nowMillis until monthEnd }
            .sumOf { it.prediction.averageAmountToman }
        val paceProjection = recurringSpent + projectedVariable + expectedRecurring
        val validHistory = historyExpenseTotals.filter { it > 0L }
        val historicalBaseline = validHistory.medianLong()
        val historyWeight = when {
            historicalBaseline <= 0L -> 0.0
            daysElapsed <= 4 -> 0.45
            daysElapsed <= 8 -> 0.30
            daysElapsed <= 14 -> 0.15
            else -> 0.0
        }
        val projected = (
            paceProjection * (1.0 - historyWeight) + historicalBaseline * historyWeight
        ).roundToLong().coerceAtLeast(monthExpense)
        val coverage = (daysElapsed.toDouble() / daysInMonth.toDouble()).coerceIn(0.0, 1.0)
        val sampleScore = (month.count { it.type == "EXPENSE" && amountToman(it) > 0L } / 20.0)
            .coerceIn(0.0, 1.0)
        val historyScore = (validHistory.size / 3.0).coerceIn(0.0, 1.0)
        val confidence = (
            0.32 + coverage * 0.32 + sampleScore * 0.18 + historyScore * 0.10 +
                if (recurring.isNotEmpty()) 0.06 else 0.0
        ).coerceIn(0.35, 0.95)
        val marginRate = 0.07 + (1.0 - confidence) * 0.30
        val low = (projected * (1.0 - marginRate)).roundToLong().coerceAtLeast(monthExpense)
        val high = (projected * (1.0 + marginRate)).roundToLong().coerceAtLeast(projected)
        return ForecastSummary(
            spentSoFarToman = monthExpense,
            incomeSoFarToman = monthIncome,
            projectedMonthExpenseToman = projected,
            projectedMonthNetToman = monthIncome - projected,
            lowEstimateToman = low,
            highEstimateToman = high,
            expectedRecurringToman = expectedRecurring,
            remainingProjectedToman = (projected - monthExpense).coerceAtLeast(0L),
            previousMonthExpenseToman = previousMonthExpense,
            historicalBaselineToman = historicalBaseline,
            paceChangePercent = paceChangePercent,
            dailyAverageExpenseToman = if (daysElapsed > 0) monthExpense / daysElapsed else 0L,
            projectedBudgetOverrunToman = projectedBudgetOverrun,
            daysElapsed = daysElapsed,
            daysRemaining = (daysInMonth - daysElapsed).coerceAtLeast(0),
            daysInMonth = daysInMonth,
            confidence = confidence
        )
    }

    private fun detectRecurring(
        transactions: List<TransactionEntity>,
        nowMillis: Long,
        monthEnd: Long
    ): List<RecurringInternal> {
        val historyStart = nowMillis - 220L * DAY_MILLIS
        return transactions.asSequence()
            .filter {
                it.type == "EXPENSE" &&
                    amountToman(it) > 0L &&
                    it.transactionAt >= historyStart &&
                    it.transactionAt <= nowMillis
            }
            .mapNotNull { tx -> identityKey(tx)?.let { key -> key to tx } }
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (key, rawRows) ->
                val rows = rawRows.sortedBy { it.transactionAt }
                if (rows.size < 2) return@mapNotNull null
                val intervals = rows.zipWithNext().map { (a, b) ->
                    ChronoUnit.DAYS.between(
                        Instant.ofEpochMilli(a.transactionAt).atZone(ZoneId.systemDefault()).toLocalDate(),
                        Instant.ofEpochMilli(b.transactionAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    ).toInt()
                }.filter { it >= 4 }
                if (intervals.isEmpty()) return@mapNotNull null
                val cadence = intervals.medianInt()
                val tolerance = cadenceTolerance(cadence) ?: return@mapNotNull null
                val intervalConsistency = intervals.count { abs(it - cadence) <= tolerance }.toDouble() / intervals.size
                if (intervalConsistency < if (rows.size == 2) 1.0 else 0.60) return@mapNotNull null
                val amounts = rows.map(::amountToman).filter { it > 0L }
                if (amounts.size < 2) return@mapNotNull null
                val medianAmount = amounts.medianLong().coerceAtLeast(1L)
                val amountTolerance = max(30_000L, (medianAmount * 0.28).toLong())
                val stableRows = rows.filter { abs(amountToman(it) - medianAmount) <= amountTolerance }
                val amountConsistency = stableRows.size.toDouble() / rows.size
                if (amountConsistency < 0.55) return@mapNotNull null
                val average = stableRows.map(::amountToman).average().roundToLong().coerceAtLeast(1L)
                val lastAt = stableRows.maxOfOrNull { it.transactionAt } ?: rows.last().transactionAt
                var nextAt = lastAt + cadence * DAY_MILLIS
                var guard = 0
                while (nextAt < nowMillis - DAY_MILLIS && guard < 8) {
                    nextAt += cadence * DAY_MILLIS
                    guard++
                }
                if (nextAt > monthEnd + 45L * DAY_MILLIS) return@mapNotNull null
                val confidence = (
                    0.62 + min(0.16, (rows.size - 2).coerceAtLeast(0) * 0.04) +
                        intervalConsistency * 0.10 + amountConsistency * 0.10
                ).coerceIn(0.68, 0.98)
                val category = stableRows
                    .map { effectiveCategory(it) }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                val daysUntil = ChronoUnit.DAYS.between(
                    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
                    Instant.ofEpochMilli(nextAt).atZone(ZoneId.systemDefault()).toLocalDate()
                )
                RecurringInternal(
                    key = key,
                    prediction = RecurringExpensePrediction(
                        identity = identityLabel(stableRows.last()),
                        category = category,
                        averageAmountToman = average,
                        occurrenceCount = stableRows.size,
                        cadenceDays = cadence,
                        nextExpectedAt = nextAt,
                        daysUntilNext = daysUntil,
                        confidence = confidence
                    ),
                    stableTransactionIds = stableRows.map { it.id }.toSet()
                )
            }
    }

    private fun detectAnomalies(
        transactions: List<TransactionEntity>,
        monthStart: Long,
        nowMillis: Long
    ): List<AnomalyExpense> {
        val expenses = transactions
            .filter {
                it.type == "EXPENSE" &&
                    amountToman(it) > 0L &&
                    it.transactionAt >= nowMillis - 240L * DAY_MILLIS &&
                    it.transactionAt <= nowMillis
            }
            .sortedBy { it.transactionAt }
        // Only strictly earlier timestamps are evidence. Publish each timestamp batch
        // after evaluating it, and retain just the same 12/24 peers as before.
        val merchantHistory = mutableMapOf<String, ArrayDeque<Long>>()
        val categoryHistory = mutableMapOf<String, ArrayDeque<Long>>()
        val result = mutableListOf<AnomalyExpense>()
        var index = 0
        while (index < expenses.size) {
            var end = index + 1
            while (end < expenses.size && expenses[end].transactionAt == expenses[index].transactionAt) end++
            val batch = expenses.subList(index, end).map { tx ->
                Triple(tx, identityKey(tx), effectiveCategory(tx))
            }
            for ((tx, key, category) in batch) {
                if (tx.transactionAt < monthStart) continue
                val amount = amountToman(tx)
                if (amount < 250_000L) continue
                var baseline: Long? = null
                var threshold = 2.2
                var baselineKind = "سابقه همین پذیرنده"
                val merchantPeers = key?.let { merchantHistory[it] }
                if (merchantPeers != null && merchantPeers.size >= 2) baseline = merchantPeers.toList().medianLong()
                if (baseline == null) {
                    val peers = categoryHistory[category]
                    if (peers != null && peers.size >= 6) {
                        baseline = peers.toList().medianLong()
                        threshold = 3.0
                        baselineKind = "میانه دسته $category"
                    }
                }
                val base = baseline?.coerceAtLeast(1L) ?: continue
                val multiplier = amount.toDouble() / base
                val difference = amount - base
                if (multiplier >= threshold && difference >= 400_000L) {
                    val severity = if (multiplier >= 4.0 || difference >= 2_000_000L) {
                        AnomalySeverity.HIGH
                    } else {
                        AnomalySeverity.MEDIUM
                    }
                    result += AnomalyExpense(
                        transactionId = tx.id,
                        identity = identityLabel(tx),
                        category = effectiveCategory(tx),
                        amountToman = amount,
                        baselineToman = base,
                        multiplier = multiplier,
                        transactionAt = tx.transactionAt,
                        severity = severity,
                        reason = "$baselineKind حدود ${MoneyFormatter.fullToman(base)} بوده است"
                    )
                }
            }
            for ((tx, key, category) in batch) {
                val amount = amountToman(tx)
                key?.let {
                    val peers = merchantHistory.getOrPut(it) { ArrayDeque() }
                    peers.addLast(amount)
                    if (peers.size > 12) peers.removeFirst()
                }
                val peers = categoryHistory.getOrPut(category) { ArrayDeque() }
                peers.addLast(amount)
                if (peers.size > 24) peers.removeFirst()
            }
            index = end
        }
        return result.sortedWith(
            compareByDescending<AnomalyExpense> { it.severity.ordinal }
                .thenByDescending { it.transactionAt }
                .thenByDescending { it.multiplier }
        )
    }

    private fun buildInsights(
        transactions: List<TransactionEntity>,
        accountAnalysis: AccountAnalysis,
        wealth: WealthSummary,
        categories: List<CategorySlice>,
        budgetProgress: List<BudgetProgress>,
        comparison: MonthComparison,
        forecast: ForecastSummary,
        recurring: List<RecurringExpensePrediction>,
        anomalies: List<AnomalyExpense>,
        income: Long,
        expense: Long,
        savingsRate: Double
    ): List<FinanceInsight> {
        val insights = mutableListOf<FinanceInsight>()
        if (wealth.grossAssetsToman > 0L) {
            when {
                wealth.debtToAssetsRatio >= 0.50 -> insights += FinanceInsight(
                    "نسبت بدهی بالاست",
                    "حدود ${MoneyFormatter.percent(wealth.debtToAssetsRatio * 100.0)} از دارایی‌هایت معادل بدهی ثبت‌شده است؛ کاهش بدهی می‌تواند ریسک مالی را کمتر کند.",
                    InsightTone.WARNING
                )
                wealth.debtToAssetsRatio in 0.25..0.499999 -> insights += FinanceInsight(
                    "بدهی را زیر نظر داشته باش",
                    "نسبت بدهی به دارایی حدود ${MoneyFormatter.percent(wealth.debtToAssetsRatio * 100.0)} است.",
                    InsightTone.INFO
                )
            }
        }
        if (wealth.receivablesToman > wealth.bankLiquidityToman && wealth.receivablesToman > 0L) {
            insights += FinanceInsight(
                "طلب‌ها از نقدینگی بیشترند",
                "${MoneyFormatter.fullToman(wealth.receivablesToman)} طلب ثبت شده؛ وصول بخشی از آن می‌تواند نقدینگی در دسترس را بهتر کند.",
                InsightTone.INFO
            )
        }
        if (accountAnalysis.internalTransfers.isNotEmpty()) {
            insights += FinanceInsight(
                "انتقال داخلی شناسایی شد",
                "اصل ${MoneyFormatter.toPersianDigits(accountAnalysis.internalTransfers.size.toString())} جابه‌جایی بین حساب‌های خودت از درآمد و هزینه حذف شده؛ کارمزد در هزینه‌ها حساب می‌شود.",
                InsightTone.GOOD
            )
        }
        anomalies.firstOrNull()?.let { anomaly ->
            insights += FinanceInsight(
                "خرج غیرعادی در ${anomaly.identity}",
                "${MoneyFormatter.fullToman(anomaly.amountToman)} خرج شده؛ حدود ${MoneyFormatter.oneDecimal(anomaly.multiplier)} برابر الگوی معمول است.",
                InsightTone.WARNING
            )
        }
        recurring.firstOrNull { it.daysUntilNext in 0..7 }?.let { item ->
            insights += FinanceInsight(
                "پرداخت تکرارشونده نزدیک",
                "احتمالاً تا ${relativeDays(item.daysUntilNext)} حدود ${MoneyFormatter.fullToman(item.averageAmountToman)} برای ${item.identity} پرداخت می‌کنی.",
                InsightTone.INFO
            )
        }
        comparison.expensePaceChangePercent?.let { delta ->
            when {
                delta >= 20.0 -> insights += FinanceInsight(
                    "سرعت خرج بیشتر شده",
                    "تا همین روز از ماه، هزینه‌ها ${MoneyFormatter.percent(delta)} بیشتر از ماه قبل است.",
                    InsightTone.WARNING
                )
                delta <= -20.0 -> insights += FinanceInsight(
                    "سرعت خرج کمتر شده",
                    "تا همین روز از ماه، هزینه‌ها ${MoneyFormatter.percent(abs(delta))} کمتر از ماه قبل است.",
                    InsightTone.GOOD
                )
            }
        }
        if (forecast.daysElapsed >= 4 && forecast.projectedMonthExpenseToman > 0L) {
            val remaining = forecast.remainingProjectedToman.coerceAtLeast(0L)
            val body = if (remaining > 0L) {
                "با روند فعلی، هزینه ماه حدود ${MoneyFormatter.fullToman(forecast.projectedMonthExpenseToman)} می‌شود؛ تقریباً ${MoneyFormatter.fullToman(remaining)} دیگر تا پایان ماه محتمل است."
            } else {
                "برآورد فعلی هزینه ماه حدود ${MoneyFormatter.fullToman(forecast.projectedMonthExpenseToman)} است."
            }
            insights += FinanceInsight("پیش‌بینی پایان ماه", body, InsightTone.INFO)
        }
        budgetProgress.firstOrNull { it.health == BudgetHealth.EXCEEDED }?.let { budget ->
            insights += FinanceInsight(
                "بودجه ${budget.category} در خطر عبور است",
                "خرج فعلی ${MoneyFormatter.compactToman(budget.spentToman)} و پیش‌بینی پایان ماه ${MoneyFormatter.compactToman(budget.projectedToman)} تومان است؛ سقف ${MoneyFormatter.compactToman(budget.limitToman)} تومان تعیین شده.",
                InsightTone.WARNING
            )
        }
        budgetProgress.firstOrNull { it.health == BudgetHealth.WATCH }?.let { budget ->
            insights += FinanceInsight(
                "بودجه ${budget.category} نیازمند توجه است",
                "با روند فعلی حدود ${MoneyFormatter.percent(budget.projectedRatio * 100.0)} از سقف این دسته مصرف می‌شود.",
                InsightTone.WARNING
            )
        }
        if (income > 0L) {
            when {
                savingsRate >= 30.0 -> insights += FinanceInsight(
                    "پس‌انداز خوب",
                    "این ماه ${MoneyFormatter.percent(savingsRate)} از درآمدت را نگه داشته‌ای.",
                    InsightTone.GOOD
                )
                savingsRate in 0.0..15.0 -> insights += FinanceInsight(
                    "حاشیه پس‌انداز کم",
                    "نرخ پس‌اندازت این ماه ${MoneyFormatter.percent(savingsRate)} است؛ هزینه‌های قابل کاهش را بررسی کن.",
                    InsightTone.WARNING
                )
                savingsRate < 0.0 -> insights += FinanceInsight(
                    "هزینه بیشتر از درآمد",
                    "هزینه‌های این ماه از درآمد ثبت‌شده بیشتر شده است.",
                    InsightTone.WARNING
                )
            }
        }
        categories.firstOrNull()?.let { top ->
            insights += FinanceInsight(
                "بیشترین هزینه: ${top.name}",
                "حدود ${MoneyFormatter.percent(top.sharePercent)} از هزینه این ماه در این دسته بوده است.",
                InsightTone.INFO
            )
        }
        val pending = transactions.count { it.status == "PENDING" && it.deletedAt == null }
        if (pending > 0) {
            insights += FinanceInsight(
                "${MoneyFormatter.toPersianDigits(pending.toString())} تراکنش نیازمند بررسی",
                "برای دقیق شدن نمودار، مقایسه ماه‌ها و پیشنهاد بودجه، دسته این تراکنش‌ها را تأیید کن.",
                InsightTone.INFO
            )
        }
        if (expense == 0L && income == 0L) {
            insights += FinanceInsight(
                "گزارش هنوز خالی است",
                "با ورود پیامک‌های بانکی یا ثبت چند تراکنش، روندها و پیشنهادها فعال می‌شوند.",
                InsightTone.INFO
            )
        }
        return insights.distinctBy { it.title }.take(10)
    }

    private fun metricDelta(current: Long, previous: Long): MetricDelta = MetricDelta(
        currentToman = current,
        previousToman = previous,
        deltaToman = current - previous,
        changePercent = percentChange(current, previous)
    )

    private fun percentChange(current: Long, previous: Long): Double? = when {
        previous > 0L -> (current - previous).toDouble() / previous.toDouble() * 100.0
        current == 0L -> 0.0
        else -> null
    }

    private fun roundBudget(value: Long): Long {
        if (value <= 0L) return 0L
        return ((value + BUDGET_ROUNDING_TOMAN - 1L) / BUDGET_ROUNDING_TOMAN) * BUDGET_ROUNDING_TOMAN
    }

    private fun amountToman(tx: TransactionEntity): Long = MoneyFormatter.toToman(tx.amount, tx.amountUnit)

    /** The transaction's amount divided between its split categories and its own. */
    private fun categoryParts(tx: TransactionEntity): List<Pair<String, Long>> =
        TransactionSplits.allocate(amountToman(tx), effectiveCategory(tx), TransactionSplits.parse(tx.splits))

    private fun expenseByCategory(rows: List<TransactionEntity>): Map<String, Long> =
        rows.asSequence()
            .filter { it.type == "EXPENSE" }
            .flatMap { categoryParts(it).asSequence() }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, parts) -> parts.sum() }

    private fun effectiveCategory(tx: TransactionEntity): String =
        tx.category?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.suggestedCategory?.trim()?.takeIf { it.isNotEmpty() }
            ?: "بدون دسته"

    private fun identityKey(tx: TransactionEntity): String? = when {
        !tx.merchantName.isNullOrBlank() -> "M:${normalize(tx.merchantName)}"
        !tx.counterpartyHint.isNullOrBlank() -> "C:${normalize(tx.counterpartyHint)}"
        !tx.note.isNullOrBlank() -> "N:${normalize(tx.note)}"
        else -> null
    }

    private fun identityLabel(tx: TransactionEntity): String =
        tx.merchantName?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.counterpartyHint?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.note?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.category
            ?: tx.suggestedCategory
            ?: "تراکنش"

    private fun normalize(value: String?): String = GenericBankSmsParser
        .normalizeText(value.orEmpty())
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun cadenceTolerance(cadence: Int): Int? = when (cadence) {
        in 6..8 -> 2
        in 12..16 -> 3
        in 25..35 -> 6
        else -> null
    }

    private fun relativeDays(days: Long): String = when {
        days <= 0 -> "امروز"
        days == 1L -> "فردا"
        else -> "${MoneyFormatter.toPersianDigits(days.toString())} روز آینده"
    }

    private fun List<Long>.medianLong(): Long {
        if (isEmpty()) return 0L
        val sorted = sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2L
    }

    private fun List<Int>.medianInt(): Int {
        if (isEmpty()) return 0
        val sorted = sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2
    }

    private const val DAY_MILLIS = 86_400_000L
    private const val BUDGET_ROUNDING_TOMAN = 50_000L
    private const val MIN_BUDGET_SUGGESTION_TOMAN = 200_000L
}
