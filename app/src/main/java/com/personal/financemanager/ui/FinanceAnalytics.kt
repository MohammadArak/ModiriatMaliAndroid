package com.personal.financemanager.ui

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.TransactionEntity
import java.time.Instant
import java.time.ZoneId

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

data class FinanceSnapshot(
    val incomeToman: Long,
    val expenseToman: Long,
    val netToman: Long,
    val savingsRate: Double,
    val categories: List<CategorySlice>,
    val days: List<DayPoint>,
    val budgets: List<BudgetProgress>,
    val insights: List<FinanceInsight>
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
        val monthStart = now.withDayOfMonth(1)
            .toLocalDate()
            .atStartOfDay(now.zone)
            .toInstant()
            .toEpochMilli()
        val month = real.filter { it.transactionAt >= monthStart }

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
            .filter { it.enabled && it.monthlyLimitToman > 0L }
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

        val insights = mutableListOf<FinanceInsight>()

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
            insights = insights.distinctBy { it.title }.take(5)
        )
    }
}
