package com.personal.financemanager.ui

import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GoalAnalyticsTest {
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 8, 27)
    private val now = atStart(today)

    @Test
    fun progressAndMonthlyPlanAreCalculated() {
        val target = atStart(today.plusMonths(6))
        val goal = goal("g1", "ماشین", 180_000_000L, target, priority = "HIGH")
        val movements = listOf(
            movement("m1", "g1", 40_000_000L, now),
            movement("m2", "g1", 5_000_000L, now)
        )

        val result = GoalAnalytics.build(
            goals = listOf(goal),
            movements = movements,
            monthlyIncomeToman = 80_000_000L,
            nowMillis = now
        ).goals.single()

        assertEquals(45_000_000L, result.savedToman)
        assertEquals(135_000_000L, result.remainingToman)
        assertTrue(result.requiredMonthlyToman > 0L)
        assertTrue(result.progress in 0.24..0.26)
        assertEquals(GoalTimelineState.ON_TRACK, result.timelineState)
    }

    @Test
    fun withdrawalsReduceBalanceAndAverageMonthlyPace() {
        val firstMonth = atStart(today.minusMonths(1))
        val goal = goal("g1", "اضطراری", 50_000_000L, atStart(today.plusMonths(8)))
        val movements = listOf(
            movement("m1", "g1", 20_000_000L, firstMonth),
            movement("m2", "g1", -4_000_000L, now)
        )

        val result = GoalAnalytics.build(listOf(goal), movements, nowMillis = now).goals.single()

        assertEquals(16_000_000L, result.savedToman)
        assertEquals(8_000_000L, result.averageMonthlyContributionToman)
        assertTrue(result.projectedCompletionAt != null)
    }

    @Test
    fun deadlinesAreClassifiedAndSortedByUrgency() {
        val goals = listOf(
            goal("future", "آینده", 10_000_000L, atStart(today.plusMonths(4))),
            goal("soon", "نزدیک", 10_000_000L, atStart(today.plusDays(10))),
            goal("overdue", "گذشته", 10_000_000L, atStart(today.minusDays(2)), priority = "HIGH")
        )

        val portfolio = GoalAnalytics.build(goals, emptyList(), nowMillis = now)

        assertEquals(listOf("overdue", "soon", "future"), portfolio.goals.map { it.goal.id })
        assertEquals(GoalTimelineState.OVERDUE, portfolio.goals[0].timelineState)
        assertEquals(GoalTimelineState.DUE_SOON, portfolio.goals[1].timelineState)
        assertEquals(GoalTimelineState.ON_TRACK, portfolio.goals[2].timelineState)
        assertEquals(1, portfolio.overdueCount)
        assertEquals("overdue", portfolio.dueGoal?.goal?.id)
    }

    @Test
    fun completedProgressIsCappedAndUsesLatestMovementAsCompletionDate() {
        val completionAt = atStart(today.minusDays(1))
        val goal = goal("g1", "سفر", 10_000_000L, null)
        val movements = listOf(
            movement("m1", "g1", 12_000_000L, completionAt)
        )

        val result = GoalAnalytics.build(listOf(goal), movements, nowMillis = now).goals.single()

        assertTrue(result.isCompleted)
        assertEquals(0L, result.remainingToman)
        assertEquals(10_000_000L, result.fundedTargetToman)
        assertEquals(1.0, result.progress, 0.0)
        assertEquals(completionAt, result.projectedCompletionAt)
    }

    @Test
    fun pausedAndCompletedGoalsAreExcludedFromActiveFilter() {
        val goals = listOf(
            goal("active", "فعال", 10_000_000L, null),
            goal("paused", "متوقف", 10_000_000L, null, status = "PAUSED"),
            goal("completed", "تکمیل", 1_000_000L, null)
        )
        val movements = listOf(movement("m1", "completed", 1_000_000L, now))
        val portfolio = GoalAnalytics.build(goals, movements, nowMillis = now)

        assertEquals(listOf("active"), filterGoals(portfolio.goals, GoalListFilter.ACTIVE).map { it.goal.id })
        assertEquals(listOf("paused"), filterGoals(portfolio.goals, GoalListFilter.PAUSED).map { it.goal.id })
        assertEquals(listOf("completed"), filterGoals(portfolio.goals, GoalListFilter.COMPLETED).map { it.goal.id })
        assertEquals(1, portfolio.activeCount)
        assertEquals(1, portfolio.pausedCount)
        assertEquals(1, portfolio.completedCount)
        assertFalse(portfolio.goals.first { it.goal.id == "paused" }.isOnTrack)
    }

    @Test
    fun dayLabelsCoverTodayFutureAndOverdue() {
        assertEquals("امروز", goalDaysLabel(0L))
        assertEquals("یک روز", goalDaysLabel(1L))
        assertTrue(goalDaysLabel(-2L).contains("۲"))
        assertTrue(goalDaysLabel(12L).contains("۱۲"))
    }

    private fun goal(
        id: String,
        title: String,
        target: Long,
        targetDateAt: Long?,
        priority: String = "MEDIUM",
        status: String = "ACTIVE"
    ) = FinancialGoalEntity(
        id = id,
        title = title,
        category = "سایر",
        targetAmountToman = target,
        targetDateAt = targetDateAt,
        priority = priority,
        status = status,
        createdAt = now,
        updatedAt = now,
        deletedAt = null
    )

    private fun movement(
        id: String,
        goalId: String,
        amount: Long,
        occurredAt: Long
    ) = GoalMovementEntity(
        id = id,
        goalId = goalId,
        amountToman = amount,
        note = null,
        occurredAt = occurredAt,
        createdAt = occurredAt,
        updatedAt = occurredAt,
        deletedAt = null
    )

    private fun atStart(date: LocalDate): Long = date
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()
}
