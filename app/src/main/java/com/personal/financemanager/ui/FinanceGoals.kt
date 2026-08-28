package com.personal.financemanager.ui

import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

internal enum class GoalTimelineState {
    COMPLETED,
    PAUSED,
    OVERDUE,
    DUE_SOON,
    ON_TRACK,
    NO_DEADLINE
}

internal enum class GoalListFilter(val label: String) {
    ACTIVE("فعال"),
    OVERDUE("سررسید گذشته"),
    PAUSED("متوقف"),
    COMPLETED("تکمیل‌شده"),
    ALL("همه")
}

internal fun filterGoals(
    goals: List<GoalProgress>,
    filter: GoalListFilter
): List<GoalProgress> = goals.filter { progress ->
    when (filter) {
        GoalListFilter.ACTIVE -> !progress.isCompleted && progress.goal.status != "PAUSED"
        GoalListFilter.OVERDUE -> progress.timelineState == GoalTimelineState.OVERDUE
        GoalListFilter.PAUSED -> progress.goal.status == "PAUSED" && !progress.isCompleted
        GoalListFilter.COMPLETED -> progress.isCompleted
        GoalListFilter.ALL -> true
    }
}

internal data class GoalProgress(
    val goal: FinancialGoalEntity,
    val savedToman: Long,
    val fundedTargetToman: Long,
    val remainingToman: Long,
    val progress: Double,
    val daysRemaining: Long?,
    val monthsRemaining: Int?,
    val requiredMonthlyToman: Long,
    val averageMonthlyContributionToman: Long,
    val projectedCompletionAt: Long?,
    val movementCount: Int,
    val lastMovementAt: Long?,
    val timelineState: GoalTimelineState,
    val isOnTrack: Boolean,
    val isCompleted: Boolean
)

internal data class GoalPortfolio(
    val goals: List<GoalProgress>,
    val totalTargetsToman: Long,
    val totalSavedToman: Long,
    val totalFundedTargetToman: Long,
    val totalRemainingToman: Long,
    val activeCount: Int,
    val completedCount: Int,
    val pausedCount: Int,
    val overdueCount: Int,
    val nextGoal: GoalProgress?,
    val dueGoal: GoalProgress?,
    val insights: List<FinanceInsight>
)

internal object GoalAnalytics {
    fun build(
        goals: List<FinancialGoalEntity>,
        movements: List<GoalMovementEntity>,
        monthlyIncomeToman: Long = 0L,
        nowMillis: Long = System.currentTimeMillis()
    ): GoalPortfolio {
        val activeGoals = goals.filter { it.deletedAt == null }
        val activeMovements = movements.filter { it.deletedAt == null }
        val movementsByGoal = activeMovements.groupBy { it.goalId }
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

        val progress = activeGoals.map { goal ->
            buildProgress(
                goal = goal,
                movements = movementsByGoal[goal.id].orEmpty(),
                today = today,
                zone = zone
            )
        }.sortedWith(
            compareBy<GoalProgress> { goalSortRank(it) }
                .thenByDescending { priorityScore(it.goal.priority) }
                .thenBy { it.goal.targetDateAt ?: Long.MAX_VALUE }
                .thenByDescending { it.goal.updatedAt }
        )

        val active = progress.filter { !it.isCompleted && it.goal.status != "PAUSED" }
        val insights = buildInsights(progress, active, monthlyIncomeToman)

        return GoalPortfolio(
            goals = progress,
            totalTargetsToman = progress.sumOf { it.goal.targetAmountToman },
            totalSavedToman = progress.sumOf { it.savedToman },
            totalFundedTargetToman = progress.sumOf { it.fundedTargetToman },
            totalRemainingToman = progress.sumOf { it.remainingToman },
            activeCount = active.size,
            completedCount = progress.count { it.isCompleted },
            pausedCount = progress.count { it.goal.status == "PAUSED" && !it.isCompleted },
            overdueCount = progress.count { it.timelineState == GoalTimelineState.OVERDUE },
            nextGoal = active.firstOrNull(),
            dueGoal = active
                .filter { it.goal.targetDateAt != null }
                .minByOrNull { it.goal.targetDateAt ?: Long.MAX_VALUE },
            insights = insights.take(4)
        )
    }

    private fun buildProgress(
        goal: FinancialGoalEntity,
        movements: List<GoalMovementEntity>,
        today: LocalDate,
        zone: ZoneId
    ): GoalProgress {
        val saved = movements.sumOf { it.amountToman }.coerceAtLeast(0L)
        val remaining = (goal.targetAmountToman - saved).coerceAtLeast(0L)
        val ratio = if (goal.targetAmountToman > 0L) {
            saved.toDouble() / goal.targetAmountToman.toDouble()
        } else {
            0.0
        }
        val isCompleted = remaining == 0L
        val targetDate = goal.targetDateAt?.let {
            Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
        }
        val daysRemaining = targetDate?.let { ChronoUnit.DAYS.between(today, it) }
        val monthsRemaining = daysRemaining?.let { days ->
            when {
                days <= 0L -> 0
                else -> ceil(days.toDouble() / 30.4375).toInt().coerceAtLeast(1)
            }
        }
        val requiredMonthly = when {
            isCompleted -> 0L
            monthsRemaining == null -> 0L
            monthsRemaining <= 0 -> remaining
            else -> ceil(remaining.toDouble() / monthsRemaining.toDouble()).toLong()
        }

        val averageMonthly = averageMonthlyContribution(movements, today, zone)
        val projectedCompletion = when {
            isCompleted -> movements.maxOfOrNull { it.occurredAt } ?: goal.targetDateAt
            averageMonthly <= 0L || remaining <= 0L -> null
            else -> {
                val monthsNeeded = ceil(remaining.toDouble() / averageMonthly.toDouble())
                    .toLong()
                    .coerceAtLeast(1L)
                today.plusMonths(monthsNeeded)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli()
            }
        }
        val timelineState = when {
            isCompleted -> GoalTimelineState.COMPLETED
            goal.status == "PAUSED" -> GoalTimelineState.PAUSED
            targetDate == null -> GoalTimelineState.NO_DEADLINE
            daysRemaining != null && daysRemaining < 0L -> GoalTimelineState.OVERDUE
            daysRemaining != null && daysRemaining <= 30L -> GoalTimelineState.DUE_SOON
            else -> GoalTimelineState.ON_TRACK
        }
        val isOnTrack = when {
            isCompleted -> true
            goal.status == "PAUSED" -> false
            targetDate == null -> averageMonthly > 0L
            requiredMonthly <= 0L -> true
            else -> averageMonthly >= requiredMonthly
        }

        return GoalProgress(
            goal = goal,
            savedToman = saved,
            fundedTargetToman = saved.coerceAtMost(goal.targetAmountToman),
            remainingToman = remaining,
            progress = ratio.coerceIn(0.0, 1.0),
            daysRemaining = daysRemaining,
            monthsRemaining = monthsRemaining,
            requiredMonthlyToman = requiredMonthly,
            averageMonthlyContributionToman = averageMonthly,
            projectedCompletionAt = projectedCompletion,
            movementCount = movements.size,
            lastMovementAt = movements.maxOfOrNull { it.occurredAt },
            timelineState = timelineState,
            isOnTrack = isOnTrack,
            isCompleted = isCompleted
        )
    }

    private fun averageMonthlyContribution(
        movements: List<GoalMovementEntity>,
        today: LocalDate,
        zone: ZoneId
    ): Long {
        if (movements.isEmpty()) return 0L
        val firstDate = movements.minOf { movement ->
            Instant.ofEpochMilli(movement.occurredAt).atZone(zone).toLocalDate()
        }
        val monthsObserved = (
            ChronoUnit.MONTHS.between(
                firstDate.withDayOfMonth(1),
                today.withDayOfMonth(1)
            ) + 1L
        ).coerceAtLeast(1L)
        return movements.sumOf { it.amountToman }.coerceAtLeast(0L) / monthsObserved
    }

    private fun buildInsights(
        all: List<GoalProgress>,
        active: List<GoalProgress>,
        monthlyIncomeToman: Long
    ): List<FinanceInsight> {
        val insights = mutableListOf<FinanceInsight>()

        active.firstOrNull { it.timelineState == GoalTimelineState.OVERDUE }?.let { goal ->
            insights += FinanceInsight(
                "موعد ${goal.goal.title} گذشته",
                "هنوز ${MoneyFormatter.fullToman(goal.remainingToman)} تا تکمیل هدف باقی مانده است؛ موعد را اصلاح کن یا برنامه پس‌انداز را به‌روزرسانی کن.",
                InsightTone.WARNING
            )
        }
        active.firstOrNull { it.timelineState == GoalTimelineState.DUE_SOON }?.let { goal ->
            insights += FinanceInsight(
                "موعد ${goal.goal.title} نزدیک است",
                "${goalDaysLabel(goal.daysRemaining)} تا موعد باقی مانده و ${MoneyFormatter.fullToman(goal.remainingToman)} دیگر نیاز است.",
                InsightTone.WARNING
            )
        }
        active.firstOrNull { it.requiredMonthlyToman > 0L }?.let { goal ->
            val rate = if (monthlyIncomeToman > 0L) {
                goal.requiredMonthlyToman.toDouble() / monthlyIncomeToman.toDouble()
            } else {
                0.0
            }
            val tone = if (monthlyIncomeToman > 0L && rate > 0.5) {
                InsightTone.WARNING
            } else {
                InsightTone.INFO
            }
            insights += FinanceInsight(
                "برنامه هدف: ${goal.goal.title}",
                "برای رسیدن به هدف، ماهانه حدود ${MoneyFormatter.fullToman(goal.requiredMonthlyToman)} کنار بگذار${goal.monthsRemaining?.let { " (${MoneyFormatter.toPersianDigits(it.toString())} ماه باقی مانده)" }.orEmpty()}.",
                tone
            )
        }
        active.firstOrNull { it.progress >= 0.75 }?.let { goal ->
            insights += FinanceInsight(
                "نزدیک هدف ${goal.goal.title}",
                "${MoneyFormatter.percent(goal.progress * 100)} مسیر تکمیل شده و ${MoneyFormatter.fullToman(goal.remainingToman)} باقی مانده است.",
                InsightTone.GOOD
            )
        }
        all.firstOrNull { it.isCompleted }?.let { goal ->
            insights += FinanceInsight(
                "هدف ${goal.goal.title} تکمیل شده",
                "صندوق این هدف به مبلغ ${MoneyFormatter.fullToman(goal.savedToman)} رسیده است.",
                InsightTone.GOOD
            )
        }
        return insights.distinctBy { it.title }
    }

    private fun goalSortRank(progress: GoalProgress): Int = when (progress.timelineState) {
        GoalTimelineState.OVERDUE -> 0
        GoalTimelineState.DUE_SOON -> 1
        GoalTimelineState.ON_TRACK,
        GoalTimelineState.NO_DEADLINE -> 2
        GoalTimelineState.PAUSED -> 3
        GoalTimelineState.COMPLETED -> 4
    }

    private fun priorityScore(value: String): Int = when (value) {
        "HIGH" -> 3
        "MEDIUM" -> 2
        else -> 1
    }
}

internal fun goalDaysLabel(daysRemaining: Long?): String = when {
    daysRemaining == null -> "بدون موعد"
    daysRemaining < 0L -> "${MoneyFormatter.toPersianDigits((-daysRemaining).toString())} روز از موعد گذشته"
    daysRemaining == 0L -> "امروز"
    daysRemaining == 1L -> "یک روز"
    else -> "${MoneyFormatter.toPersianDigits(daysRemaining.toString())} روز"
}
