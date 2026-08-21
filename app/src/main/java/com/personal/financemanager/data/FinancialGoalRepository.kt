package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class FinancialGoalRepository(context: Context) {
    private val db = FinanceDatabase.get(context)
    private val goalDao = db.financialGoalDao()
    private val movementDao = db.goalMovementDao()

    fun observeGoals(): Flow<List<FinancialGoalEntity>> = goalDao.observeActive()
    fun observeMovements(): Flow<List<GoalMovementEntity>> = movementDao.observeActive()

    suspend fun saveGoal(
        id: String?,
        title: String,
        category: String,
        targetAmountToman: Long,
        targetDateAt: Long?,
        priority: String
    ) {
        if (title.isBlank() || targetAmountToman <= 0L) return
        val now = System.currentTimeMillis()
        val existing = id?.let { goalDao.findById(it) }
        goalDao.upsert(
            FinancialGoalEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                title = title.trim(),
                category = category,
                targetAmountToman = targetAmountToman,
                targetDateAt = targetDateAt,
                priority = priority,
                status = existing?.status ?: "ACTIVE",
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
        )
    }

    suspend fun setStatus(id: String, status: String) {
        val existing = goalDao.findById(id) ?: return
        goalDao.upsert(existing.copy(status = status, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteGoal(id: String) {
        val now = System.currentTimeMillis()
        goalDao.markDeleted(id, now)
        movementDao.markGoalMovementsDeleted(id, now)
    }

    suspend fun addMovement(goalId: String, amountToman: Long, note: String?) {
        if (amountToman == 0L) return
        val goal = goalDao.findById(goalId) ?: return
        if (goal.deletedAt != null) return
        if (amountToman < 0L && -amountToman > movementDao.activeBalance(goalId)) return
        val now = System.currentTimeMillis()
        movementDao.upsert(
            GoalMovementEntity(
                id = UUID.randomUUID().toString(),
                goalId = goalId,
                amountToman = amountToman,
                note = note?.trim()?.takeIf { it.isNotBlank() },
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )
        )
    }

    suspend fun deleteMovement(id: String) = movementDao.markDeleted(id, System.currentTimeMillis())
}
