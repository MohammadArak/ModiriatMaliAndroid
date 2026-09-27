package com.personal.financemanager.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentRemindersTest {
    private val day = InstallmentSeries.DAY_MS
    private val due = 1_800_000_000_000L

    private fun plan(total: Int? = null, paid: Int = 2) = InstallmentSeries(
        id = "p", title = "اسنپ پی", amountToman = 932_000, paidCount = paid, paidToman = 0,
        firstPaidAt = due - 60 * day, lastPaidAt = due - 30 * day, intervalDays = 30, nextDueAt = due,
        totalCount = total, transactionIds = emptyList()
    )

    private fun at(now: Long, sent: Set<String> = emptySet(), show: Boolean = true) =
        InstallmentReminders.due(listOf(plan()), now, sent, show)

    @Test
    fun stagesAtTwoDaysOnTheDayAndOverdue() {
        assertTrue(at(due - 5 * day).isEmpty())
        assertEquals(ReminderStage.DUE_SOON, at(due - 2 * day).single().stage)
        assertEquals(ReminderStage.DUE_TODAY, at(due + day / 2).single().stage)
        assertEquals(ReminderStage.OVERDUE, at(due + 4 * day).single().stage)
    }

    @Test
    fun eachReminderIsSentOnce() {
        val first = at(due - 2 * day).single()
        assertTrue(at(due - 2 * day, setOf(first.key)).isEmpty())
        // The next stage for the same due date is a different reminder.
        assertEquals(ReminderStage.DUE_TODAY, at(due, setOf(first.key)).single().stage)
    }

    @Test
    fun hiddenAmountsAndFinishedPlans() {
        assertFalse(at(due - day, show = false).single().text.contains("تومان"))
        assertTrue(at(due - day, show = true).single().text.contains("تومان"))
        assertTrue(InstallmentReminders.due(listOf(plan(total = 2, paid = 2)), due, emptySet(), true).isEmpty())
    }
}
