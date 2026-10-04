package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class FinancialGoalRepository internal constructor(private val db: FinanceDatabase) {
    constructor(context: Context) : this(FinanceDatabase.get(context))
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
    ): FinancialGoalEntity? {
        if (title.isBlank() || targetAmountToman <= 0L) return null
        val safePriority = priority.takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM"
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = id?.let { goalDao.findById(it) }
            val goalId = existing?.id ?: UUID.randomUUID().toString()
            val saved = if (existing == null) 0L else movementDao.activeBalance(goalId).coerceAtLeast(0L)
            val goal = FinancialGoalEntity(
                id = goalId,
                title = title.trim(),
                category = category.trim().ifBlank { "سایر" },
                targetAmountToman = targetAmountToman,
                targetDateAt = targetDateAt,
                priority = safePriority,
                status = derivedStatus(saved, targetAmountToman, existing?.status),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
            goalDao.upsert(goal)
            db.recordSyncDispatchIntent()
            goal
        }
    }

    suspend fun setStatus(id: String, status: String): FinancialGoalEntity? {
        if (status !in setOf("ACTIVE", "COMPLETED", "PAUSED")) return null
        return db.withTransaction {
            val existing = goalDao.findById(id) ?: return@withTransaction null
            if (existing.deletedAt != null) return@withTransaction null
            val balance = movementDao.activeBalance(id).coerceAtLeast(0L)
            val safeStatus = when {
                balance >= existing.targetAmountToman -> "COMPLETED"
                status == "COMPLETED" -> "ACTIVE"
                else -> status
            }
            val updated = existing.copy(status = safeStatus, updatedAt = System.currentTimeMillis())
            goalDao.upsert(updated)
            db.recordSyncDispatchIntent()
            updated
        }
    }

    suspend fun restoreGoalSnapshot(snapshot: FinancialGoalEntity): FinancialGoalEntity? = db.withTransaction {
        val current = goalDao.findById(snapshot.id) ?: return@withTransaction null
        if (current.deletedAt != null) return@withTransaction null
        val now = System.currentTimeMillis()
        val balance = movementDao.activeBalance(snapshot.id).coerceAtLeast(0L)
        val restored = snapshot.copy(
            status = derivedStatus(balance, snapshot.targetAmountToman, snapshot.status),
            updatedAt = now,
            deletedAt = null
        )
        goalDao.upsert(restored)
        db.recordSyncDispatchIntent()
        restored
    }

    suspend fun deleteGoal(id: String) = db.withTransaction {
        val now = System.currentTimeMillis()
        val goals = goalDao.markDeleted(id, now)
        val movements = movementDao.markGoalMovementsDeleted(id, now)
        db.recordSyncDispatchIntent(goals > 0 || movements > 0)
    }

    suspend fun restoreDeletedGoal(
        snapshot: FinancialGoalEntity,
        movementSnapshots: List<GoalMovementEntity>
    ): FinancialGoalEntity = db.withTransaction {
        val now = System.currentTimeMillis()
        val provisional = snapshot.copy(updatedAt = now, deletedAt = null)
        goalDao.upsert(provisional)
        movementSnapshots
            .filter { it.goalId == snapshot.id }
            .forEach { movement ->
                movementDao.upsert(movement.copy(updatedAt = now, deletedAt = null))
            }
        val balance = movementDao.activeBalance(snapshot.id).coerceAtLeast(0L)
        val restored = provisional.copy(
            status = derivedStatus(balance, provisional.targetAmountToman, provisional.status),
            updatedAt = now
        )
        goalDao.upsert(restored)
        db.recordSyncDispatchIntent()
        restored
    }

    suspend fun addMovement(
        goalId: String,
        amountToman: Long,
        note: String?
    ): GoalMovementEntity? {
        if (amountToman == 0L) return null
        return db.withTransaction {
            val goal = goalDao.findById(goalId) ?: return@withTransaction null
            if (goal.deletedAt != null) return@withTransaction null

            val currentBalance = movementDao.activeBalance(goalId)
            val nextBalance = currentBalance + amountToman
            if (nextBalance < 0L) return@withTransaction null

            val now = System.currentTimeMillis()
            val movement = GoalMovementEntity(
                id = UUID.randomUUID().toString(),
                goalId = goalId,
                amountToman = amountToman,
                note = note?.trim()?.takeIf { it.isNotBlank() },
                occurredAt = now,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )
            movementDao.upsert(movement)

            val nextStatus = derivedStatus(nextBalance, goal.targetAmountToman, goal.status)
            if (goal.status != nextStatus) {
                goalDao.upsert(goal.copy(status = nextStatus, updatedAt = now))
            }
            db.recordSyncDispatchIntent()
            movement
        }
    }

    suspend fun deleteMovement(id: String): GoalMovementEntity? = db.withTransaction {
        val movement = movementDao.findById(id) ?: return@withTransaction null
        if (movement.deletedAt != null) return@withTransaction null
        val now = System.currentTimeMillis()
        movementDao.markDeleted(id, now)
        refreshGoalStatus(movement.goalId, now)
        db.recordSyncDispatchIntent()
        movement
    }

    suspend fun restoreMovement(snapshot: GoalMovementEntity): GoalMovementEntity? = db.withTransaction {
        val goal = goalDao.findById(snapshot.goalId) ?: return@withTransaction null
        if (goal.deletedAt != null) return@withTransaction null
        val currentBalance = movementDao.activeBalance(snapshot.goalId)
        if (currentBalance + snapshot.amountToman < 0L) return@withTransaction null

        val now = System.currentTimeMillis()
        val restored = snapshot.copy(updatedAt = now, deletedAt = null)
        movementDao.upsert(restored)
        refreshGoalStatus(snapshot.goalId, now)
        db.recordSyncDispatchIntent()
        restored
    }

    private suspend fun refreshGoalStatus(goalId: String, now: Long) {
        val goal = goalDao.findById(goalId) ?: return
        val balance = movementDao.activeBalance(goal.id).coerceAtLeast(0L)
        val status = derivedStatus(balance, goal.targetAmountToman, goal.status)
        if (goal.status != status) {
            goalDao.upsert(goal.copy(status = status, updatedAt = now))
        }
    }

    private fun derivedStatus(balance: Long, target: Long, previousStatus: String?): String = when {
        balance >= target -> "COMPLETED"
        previousStatus == "PAUSED" -> "PAUSED"
        else -> "ACTIVE"
    }
}
