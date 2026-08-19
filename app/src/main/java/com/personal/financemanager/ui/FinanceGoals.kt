package com.personal.financemanager.ui

import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class GoalProgress(
    val goal: FinancialGoalEntity,
    val savedToman: Long,
    val remainingToman: Long,
    val progress: Double,
    val monthsRemaining: Int?,
    val requiredMonthlyToman: Long,
    val isCompleted: Boolean
)

data class GoalPortfolio(
    val goals: List<GoalProgress>,
    val totalTargetsToman: Long,
    val totalSavedToman: Long,
    val nextGoal: GoalProgress?,
    val insights: List<FinanceInsight>
)

object GoalAnalytics {
    fun build(
        goals: List<FinancialGoalEntity>,
        movements: List<GoalMovementEntity>,
        monthlyIncomeToman: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): GoalPortfolio {
        val activeGoals = goals.filter { it.deletedAt == null }
        val activeMovements = movements.filter { it.deletedAt == null }
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

        val progress = activeGoals.map { goal ->
            val saved = activeMovements.filter { it.goalId == goal.id }.sumOf { it.amountToman }.coerceAtLeast(0L)
            val remaining = (goal.targetAmountToman - saved).coerceAtLeast(0L)
            val ratio = if (goal.targetAmountToman > 0) saved.toDouble() / goal.targetAmountToman else 0.0
            val months = goal.targetDateAt?.let {
                val target = Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                if (!target.isAfter(today)) 0 else ChronoUnit.MONTHS.between(today.withDayOfMonth(1), target.withDayOfMonth(1)).toInt().coerceAtLeast(1)
            }
            val requiredMonthly = when {
                remaining == 0L -> 0L
                months == null -> 0L
                months <= 0 -> remaining
                else -> ceil(remaining.toDouble() / months.toDouble()).toLong()
            }
            GoalProgress(
                goal = goal,
                savedToman = saved,
                remainingToman = remaining,
                progress = ratio.coerceAtLeast(0.0),
                monthsRemaining = months,
                requiredMonthlyToman = requiredMonthly,
                isCompleted = remaining == 0L || goal.status == "COMPLETED"
            )
        }.sortedWith(
            compareBy<GoalProgress> { it.isCompleted }
                .thenByDescending { priorityScore(it.goal.priority) }
                .thenBy { it.goal.targetDateAt ?: Long.MAX_VALUE }
        )

        val insights = mutableListOf<FinanceInsight>()
        progress.firstOrNull { !it.isCompleted && it.requiredMonthlyToman > 0 }?.let { goal ->
            val rate = if (monthlyIncomeToman > 0) goal.requiredMonthlyToman.toDouble() / monthlyIncomeToman else 0.0
            val tone = if (monthlyIncomeToman > 0 && rate > 0.5) InsightTone.WARNING else InsightTone.INFO
            insights += FinanceInsight(
                "برنامه هدف: ${goal.goal.title}",
                "برای رسیدن به هدف، ماهانه حدود ${MoneyFormatter.fullToman(goal.requiredMonthlyToman)} کنار بگذار${if (goal.monthsRemaining != null) " (${MoneyFormatter.toPersianDigits(goal.monthsRemaining.toString())} ماه باقی مانده)" else ""}.",
                tone
            )
        }
        progress.firstOrNull { it.progress >= 0.75 && !it.isCompleted }?.let { goal ->
            insights += FinanceInsight(
                "نزدیک هدف ${goal.goal.title}",
                "${MoneyFormatter.percent(goal.progress * 100)} مسیر تکمیل شده و ${MoneyFormatter.fullToman(goal.remainingToman)} باقی مانده است.",
                InsightTone.GOOD
            )
        }
        progress.firstOrNull { it.isCompleted }?.let { goal ->
            insights += FinanceInsight(
                "هدف ${goal.goal.title} تکمیل شده",
                "صندوق این هدف به مبلغ ${MoneyFormatter.fullToman(goal.savedToman)} رسیده است.",
                InsightTone.GOOD
            )
        }

        return GoalPortfolio(
            goals = progress,
            totalTargetsToman = progress.sumOf { it.goal.targetAmountToman },
            totalSavedToman = progress.sumOf { it.savedToman },
            nextGoal = progress.firstOrNull { !it.isCompleted },
            insights = insights.take(3)
        )
    }

    private fun priorityScore(value: String) = when (value) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }
}
