package com.personal.financemanager.ui

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.parser.GenericBankSmsParser
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class CategorySlice(val name: String, val amountToman: Long)
data class DayPoint(val label: String, val expenseToman: Long, val incomeToman: Long)
data class FinanceInsight(val title: String, val body: String, val tone: InsightTone)
enum class InsightTone { GOOD, WARNING, INFO }

data class BudgetProgress(
    val category: String,
    val spentToman: Long,
    val limitToman: Long,
    val ratio: Double,
    val remainingToman: Long
)

data class ForecastSummary(
    val spentSoFarToman: Long,
    val projectedMonthExpenseToman: Long,
    val expectedRecurringToman: Long,
    val remainingProjectedToman: Long,
    val daysElapsed: Int,
    val daysInMonth: Int,
    val confidence: Double
)

data class RecurringExpensePrediction(
    val identity: String,
    val category: String?,
    val averageAmountToman: Long,
    val occurrenceCount: Int,
    val cadenceDays: Int,
    val nextExpectedAt: Long,
    val daysUntilNext: Long,
    val confidence: Double
)

data class AnomalyExpense(
    val transactionId: String,
    val identity: String,
    val category: String?,
    val amountToman: Long,
    val baselineToman: Long,
    val multiplier: Double,
    val transactionAt: Long
)

data class FinanceSnapshot(
    val incomeToman: Long,
    val expenseToman: Long,
    val netToman: Long,
    val savingsRate: Double,
    val categories: List<CategorySlice>,
    val days: List<DayPoint>,
    val budgets: List<BudgetProgress>,
    val forecast: ForecastSummary,
    val recurringExpenses: List<RecurringExpensePrediction>,
    val anomalies: List<AnomalyExpense>,
    val insights: List<FinanceInsight>
)

private data class RecurringInternal(
    val key: String,
    val prediction: RecurringExpensePrediction,
    val stableTransactionIds: Set<String>
)

object FinanceAnalytics {
    fun build(
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): FinanceSnapshot {
        val real = transactions.filter {
            !it.source.startsWith("DEMO") && it.status == "CONFIRMED"
        }
        val now = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
        val monthStartZoned = now.withDayOfMonth(1).toLocalDate().atStartOfDay(now.zone)
        val monthEndZoned = monthStartZoned.plusMonths(1)
        val monthStart = monthStartZoned.toInstant().toEpochMilli()
        val monthEnd = monthEndZoned.toInstant().toEpochMilli()
        val month = real.filter { it.transactionAt in monthStart until monthEnd }

        val income = month
            .filter { it.type == "INCOME" }
            .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
        val expense = month
            .filter { it.type == "EXPENSE" }
            .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
        val net = income - expense
        val savingsRate = if (income > 0) {
            (net.toDouble() / income.toDouble() * 100.0).coerceIn(-999.0, 100.0)
        } else {
            0.0
        }

        val categories = month
            .filter { it.type == "EXPENSE" }
            .groupBy { it.category ?: it.suggestedCategory ?: "بدون دسته" }
            .map { (name, rows) ->
                CategorySlice(
                    name,
                    rows.sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                )
            }
            .sortedByDescending { it.amountToman }

        val spentByCategory = categories.associate { it.name to it.amountToman }
        val budgetProgress = budgets
            .filter { it.enabled && it.monthlyLimitToman > 0L && it.deletedAt == null }
            .map { budget ->
                val spent = spentByCategory[budget.category] ?: 0L
                BudgetProgress(
                    category = budget.category,
                    spentToman = spent,
                    limitToman = budget.monthlyLimitToman,
                    ratio = spent.toDouble() / budget.monthlyLimitToman.toDouble(),
                    remainingToman = budget.monthlyLimitToman - spent
                )
            }
            .sortedByDescending { it.ratio }

        val days = (6 downTo 0).map { offset ->
            val date = now.toLocalDate().minusDays(offset.toLong())
            val start = date.atStartOfDay(now.zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
            val rows = real.filter { it.transactionAt in start until end }
            DayPoint(
                label = MoneyFormatter.toPersianDigits(date.dayOfMonth.toString()),
                expenseToman = rows
                    .filter { it.type == "EXPENSE" }
                    .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) },
                incomeToman = rows
                    .filter { it.type == "INCOME" }
                    .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
            )
        }

        val recurringInternal = detectRecurring(real, nowMillis, monthEnd)
        val recurring = recurringInternal.map { it.prediction }
            .sortedWith(compareBy<RecurringExpensePrediction> { it.nextExpectedAt }.thenByDescending { it.confidence })
        val forecast = buildForecast(
            month = month,
            monthExpense = expense,
            recurring = recurringInternal,
            nowMillis = nowMillis,
            monthEnd = monthEnd,
            daysElapsed = now.dayOfMonth,
            daysInMonth = now.toLocalDate().lengthOfMonth()
        )
        val anomalies = detectAnomalies(real, monthStart, nowMillis)

        val insights = mutableListOf<FinanceInsight>()

        anomalies.firstOrNull()?.let { anomaly ->
            insights += FinanceInsight(
                title = "خرج غیرعادی در ${anomaly.identity}",
                body = "${MoneyFormatter.fullToman(anomaly.amountToman)} خرج شده؛ حدود ${MoneyFormatter.oneDecimal(anomaly.multiplier)} برابر الگوی معمول ${MoneyFormatter.fullToman(anomaly.baselineToman)} است.",
                tone = InsightTone.WARNING
            )
        }

        recurring.firstOrNull { it.daysUntilNext in 0..7 }?.let { item ->
            insights += FinanceInsight(
                title = "پرداخت تکرارشونده نزدیک",
                body = "احتمالاً تا ${relativeDays(item.daysUntilNext)} حدود ${MoneyFormatter.fullToman(item.averageAmountToman)} برای ${item.identity} پرداخت می‌کنی.",
                tone = InsightTone.INFO
            )
        }

        if (forecast.daysElapsed >= 4 && forecast.projectedMonthExpenseToman > 0L) {
            val remaining = forecast.remainingProjectedToman.coerceAtLeast(0L)
            val forecastBody = if (remaining > 0L) {
                "با روند فعلی، هزینه ماه حدود ${MoneyFormatter.fullToman(forecast.projectedMonthExpenseToman)} می‌شود؛ تقریباً ${MoneyFormatter.fullToman(remaining)} دیگر تا پایان ماه محتمل است."
            } else {
                "برآورد فعلی هزینه ماه حدود ${MoneyFormatter.fullToman(forecast.projectedMonthExpenseToman)} است."
            }
            insights += FinanceInsight(
                title = "پیش‌بینی پایان ماه",
                body = forecastBody,
                tone = InsightTone.INFO
            )
        }

        budgetProgress.firstOrNull { it.ratio >= 1.0 }?.let { budget ->
            insights += FinanceInsight(
                title = "بودجه ${budget.category} رد شد",
                body = "این ماه ${MoneyFormatter.compactToman(budget.spentToman)} تومان خرج کرده‌ای؛ سقف این دسته ${MoneyFormatter.compactToman(budget.limitToman)} تومان بوده است.",
                tone = InsightTone.WARNING
            )
        }

        budgetProgress.firstOrNull { it.ratio in 0.85..0.999999 }?.let { budget ->
            insights += FinanceInsight(
                title = "نزدیک سقف بودجه ${budget.category}",
                body = "${MoneyFormatter.percent(budget.ratio * 100.0)} از بودجه مصرف شده و حدود ${MoneyFormatter.compactToman(budget.remainingToman.coerceAtLeast(0L))} تومان باقی مانده است.",
                tone = InsightTone.WARNING
            )
        }

        if (income > 0) {
            when {
                savingsRate >= 30 -> insights += FinanceInsight(
                    "پس‌انداز خوب",
                    "این ماه ${MoneyFormatter.percent(savingsRate)} از درآمدت را نگه داشته‌ای.",
                    InsightTone.GOOD
                )
                savingsRate in 0.0..15.0 -> insights += FinanceInsight(
                    "حاشیه پس‌انداز کم",
                    "نرخ پس‌اندازت این ماه ${MoneyFormatter.percent(savingsRate)} است؛ هزینه‌های قابل کاهش را بررسی کن.",
                    InsightTone.WARNING
                )
                savingsRate < 0 -> insights += FinanceInsight(
                    "هزینه بیشتر از درآمد",
                    "هزینه‌های این ماه از درآمد ثبت‌شده بیشتر شده است.",
                    InsightTone.WARNING
                )
            }
        }

        categories.firstOrNull()?.let { top ->
            val share = if (expense > 0) {
                top.amountToman.toDouble() / expense * 100.0
            } else {
                0.0
            }
            insights += FinanceInsight(
                "بیشترین هزینه: ${top.name}",
                "حدود ${MoneyFormatter.percent(share)} از هزینه این ماه در این دسته بوده است.",
                InsightTone.INFO
            )
        }

        val today = now.toInstant().toEpochMilli()
        val last7Start = now.minusDays(7).toInstant().toEpochMilli()
        val prev7Start = now.minusDays(14).toInstant().toEpochMilli()
        val last7 = real
            .filter { it.type == "EXPENSE" && it.transactionAt in last7Start..today }
            .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
        val prev7 = real
            .filter { it.type == "EXPENSE" && it.transactionAt in prev7Start until last7Start }
            .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }

        if (prev7 > 0) {
            val delta = (last7 - prev7).toDouble() / prev7 * 100.0
            if (delta >= 20) {
                insights += FinanceInsight(
                    "افزایش خرج هفتگی",
                    "هزینه ۷ روز اخیر حدود ${MoneyFormatter.percent(delta)} بیشتر از ۷ روز قبل بوده است.",
                    InsightTone.WARNING
                )
            }
            if (delta <= -20) {
                insights += FinanceInsight(
                    "کاهش خرج هفتگی",
                    "هزینه ۷ روز اخیر حدود ${MoneyFormatter.percent(-delta)} کمتر از ۷ روز قبل بوده است.",
                    InsightTone.GOOD
                )
            }
        }

        val pending = transactions.count { it.status == "PENDING" }
        if (pending > 0) {
            insights += FinanceInsight(
                "${MoneyFormatter.toPersianDigits(pending.toString())} تراکنش نیازمند بررسی",
                "برای دقیق شدن نمودار و پیشنهادها، دلیل و دسته این تراکنش‌ها را تأیید کن.",
                InsightTone.INFO
            )
        }

        return FinanceSnapshot(
            incomeToman = income,
            expenseToman = expense,
            netToman = net,
            savingsRate = savingsRate,
            categories = categories,
            days = days,
            budgets = budgetProgress,
            forecast = forecast,
            recurringExpenses = recurring.take(8),
            anomalies = anomalies.take(5),
            insights = insights.distinctBy { it.title }.take(7)
        )
    }

    private fun detectRecurring(
        transactions: List<TransactionEntity>,
        nowMillis: Long,
        monthEnd: Long
    ): List<RecurringInternal> {
        val historyStart = nowMillis - 220L * DAY_MILLIS
        return transactions
            .asSequence()
            .filter { it.type == "EXPENSE" && it.transactionAt >= historyStart && it.transactionAt <= nowMillis }
            .mapNotNull { tx -> identityKey(tx)?.let { key -> key to tx } }
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (key, rawRows) ->
                val rows = rawRows.sortedBy { it.transactionAt }
                if (rows.size < 2) return@mapNotNull null

                val intervals = rows.zipWithNext()
                    .map { (a, b) -> ChronoUnit.DAYS.between(
                        Instant.ofEpochMilli(a.transactionAt).atZone(ZoneId.systemDefault()).toLocalDate(),
                        Instant.ofEpochMilli(b.transactionAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    ).toInt() }
                    .filter { it >= 4 }
                if (intervals.isEmpty()) return@mapNotNull null

                val cadence = intervals.medianInt()
                val cadenceTolerance = cadenceTolerance(cadence) ?: return@mapNotNull null
                val intervalConsistency = intervals.count { abs(it - cadence) <= cadenceTolerance }.toDouble() / intervals.size
                if (intervalConsistency < if (rows.size == 2) 1.0 else 0.60) return@mapNotNull null

                val amounts = rows.map { MoneyFormatter.toToman(it.amount, it.amountUnit) }.filter { it > 0L }
                if (amounts.size < 2) return@mapNotNull null
                val medianAmount = amounts.medianLong().coerceAtLeast(1L)
                val amountTolerance = max(30_000L, (medianAmount * 0.28).toLong())
                val stableRows = rows.filter {
                    abs(MoneyFormatter.toToman(it.amount, it.amountUnit) - medianAmount) <= amountTolerance
                }
                val amountConsistency = stableRows.size.toDouble() / rows.size
                if (amountConsistency < 0.55) return@mapNotNull null

                val stableAmounts = stableRows.map { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                val average = stableAmounts.average().toLong().coerceAtLeast(1L)
                val lastAt = stableRows.maxOfOrNull { it.transactionAt } ?: rows.last().transactionAt
                var nextAt = lastAt + cadence * DAY_MILLIS
                var guard = 0
                while (nextAt < nowMillis - DAY_MILLIS && guard < 8) {
                    nextAt += cadence * DAY_MILLIS
                    guard++
                }
                if (nextAt > monthEnd + 45L * DAY_MILLIS) return@mapNotNull null

                val confirmationsScore = min(0.16, (rows.size - 2).coerceAtLeast(0) * 0.04)
                val confidence = (0.62 + confirmationsScore + intervalConsistency * 0.10 + amountConsistency * 0.10)
                    .coerceIn(0.68, 0.98)
                val category = stableRows
                    .mapNotNull { it.category ?: it.suggestedCategory }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                val label = identityLabel(stableRows.last())
                val daysUntil = ChronoUnit.DAYS.between(
                    Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate(),
                    Instant.ofEpochMilli(nextAt).atZone(ZoneId.systemDefault()).toLocalDate()
                )

                RecurringInternal(
                    key = key,
                    prediction = RecurringExpensePrediction(
                        identity = label,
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

    private fun buildForecast(
        month: List<TransactionEntity>,
        monthExpense: Long,
        recurring: List<RecurringInternal>,
        nowMillis: Long,
        monthEnd: Long,
        daysElapsed: Int,
        daysInMonth: Int
    ): ForecastSummary {
        val recurringIds = recurring.flatMap { it.stableTransactionIds }.toSet()
        val recurringSpent = month
            .filter { it.type == "EXPENSE" && it.id in recurringIds }
            .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
        val variableSpent = (monthExpense - recurringSpent).coerceAtLeast(0L)
        val projectedVariable = when {
            daysElapsed <= 2 -> variableSpent
            else -> (variableSpent.toDouble() / daysElapsed * daysInMonth).toLong()
        }
        val expectedRecurring = recurring
            .filter { it.prediction.nextExpectedAt in nowMillis until monthEnd }
            .sumOf { it.prediction.averageAmountToman }
        val projected = (recurringSpent + projectedVariable + expectedRecurring)
            .coerceAtLeast(monthExpense)
        val transactionCount = month.count { it.type == "EXPENSE" }
        val coverage = (daysElapsed.toDouble() / daysInMonth.toDouble()).coerceIn(0.0, 1.0)
        val sampleScore = (transactionCount / 20.0).coerceIn(0.0, 1.0)
        val confidence = (0.35 + coverage * 0.35 + sampleScore * 0.20 + if (recurring.isNotEmpty()) 0.08 else 0.0)
            .coerceIn(0.35, 0.95)

        return ForecastSummary(
            spentSoFarToman = monthExpense,
            projectedMonthExpenseToman = projected,
            expectedRecurringToman = expectedRecurring,
            remainingProjectedToman = (projected - monthExpense).coerceAtLeast(0L),
            daysElapsed = daysElapsed,
            daysInMonth = daysInMonth,
            confidence = confidence
        )
    }

    private fun detectAnomalies(
        transactions: List<TransactionEntity>,
        monthStart: Long,
        nowMillis: Long
    ): List<AnomalyExpense> {
        val historyStart = nowMillis - 240L * DAY_MILLIS
        val expenses = transactions
            .filter { it.type == "EXPENSE" && it.transactionAt >= historyStart && it.transactionAt <= nowMillis }
            .sortedBy { it.transactionAt }
        val currentMonth = expenses.filter { it.transactionAt >= monthStart }
        val result = mutableListOf<AnomalyExpense>()

        for (tx in currentMonth) {
            val amount = MoneyFormatter.toToman(tx.amount, tx.amountUnit)
            if (amount < 250_000L) continue
            val key = identityKey(tx)
            var baseline: Long? = null
            var thresholdMultiplier = 2.2

            if (key != null) {
                val peers = expenses
                    .filter { it.transactionAt < tx.transactionAt && identityKey(it) == key }
                    .takeLast(12)
                    .map { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                    .filter { it > 0L }
                if (peers.size >= 2) baseline = peers.medianLong()
            }

            if (baseline == null) {
                val category = tx.category ?: tx.suggestedCategory
                if (!category.isNullOrBlank()) {
                    val peers = expenses
                        .filter {
                            it.transactionAt < tx.transactionAt &&
                                (it.category ?: it.suggestedCategory) == category
                        }
                        .takeLast(24)
                        .map { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                        .filter { it > 0L }
                    if (peers.size >= 6) {
                        baseline = peers.medianLong()
                        thresholdMultiplier = 3.0
                    }
                }
            }

            val base = baseline?.coerceAtLeast(1L) ?: continue
            val multiplier = amount.toDouble() / base.toDouble()
            val absoluteJump = amount - base
            if (multiplier >= thresholdMultiplier && absoluteJump >= 400_000L) {
                result += AnomalyExpense(
                    transactionId = tx.id,
                    identity = identityLabel(tx),
                    category = tx.category ?: tx.suggestedCategory,
                    amountToman = amount,
                    baselineToman = base,
                    multiplier = multiplier,
                    transactionAt = tx.transactionAt
                )
            }
        }

        return result.sortedWith(
            compareByDescending<AnomalyExpense> { it.transactionAt }
                .thenByDescending { it.multiplier }
        )
    }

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

    private fun normalize(value: String?): String = GenericBankSmsParser.normalizeText(value.orEmpty())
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
        return if (sorted.size % 2 == 1) sorted[middle]
        else ((sorted[middle - 1] + sorted[middle]) / 2L)
    }

    private fun List<Int>.medianInt(): Int {
        if (isEmpty()) return 0
        val sorted = sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle]
        else ((sorted[middle - 1] + sorted[middle]) / 2)
    }

    private const val DAY_MILLIS = 86_400_000L
}
