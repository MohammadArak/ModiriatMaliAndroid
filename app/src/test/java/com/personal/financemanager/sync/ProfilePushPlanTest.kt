package com.personal.financemanager.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePushPlanTest {
    @Test
    fun `large profiles are split under the server batch limit`() {
        val rows = (1L..1_234L).toList()

        val batches = planProfileBatches(ProfileKind.GOAL_MOVEMENTS, rows, { it }, pushedThrough = 0L)

        assertEquals(4, batches.size)
        assertTrue(batches.all { it.rows.size <= 500 })
        assertEquals(1_234, batches.sumOf { it.rows.size })
    }

    @Test
    fun `only rows changed after the watermark are pushed`() {
        val batches = planProfileBatches(ProfileKind.BUDGETS, listOf(5L, 10L, 15L, 20L), { it }, pushedThrough = 10L)

        assertEquals(listOf(15L, 20L), batches.flatMap { it.rows })
    }

    @Test
    fun `nothing is sent when nothing changed`() {
        assertTrue(planProfileBatches(ProfileKind.BUDGETS, listOf(1L, 2L), { it }, pushedThrough = 2L).isEmpty())
    }
}
