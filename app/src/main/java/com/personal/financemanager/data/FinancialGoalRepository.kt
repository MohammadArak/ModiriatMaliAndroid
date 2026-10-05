package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import java.math.BigInteger
import java.util.UUID

class FinancialGoalRepository internal constructor(private val db: FinanceDatabase) {
    constructor(context: Context) : this(FinanceDatabase.get(context))
    private val goalDao = db.financialGoalDao()
    private val movementDao = db.goalMovementDao()

    fun observeGoals(): Flow<List<FinancialGoalEntity>> = goalDao.observeActive()
    fun observeMovements(): Flow<List<GoalMovementEntity>> = movementDao.observeActive()

    suspend fun saveGoal(id: String?, title: String, category: String, targetAmountToman: Long,
        targetDateAt: Long?, priority: String): FinancialGoalEntity? {
        if (title.isBlank() || targetAmountToman <= 0L) return null
        return db.withTransaction {
            val existing = id?.let { goalDao.findById(it) }
            if (id != null && (existing == null || existing.deletedAt != null)) return@withTransaction null
            val now = nextRevision(existing?.updatedAt) ?: return@withTransaction null
            val saved = if (existing == null) 0L else balance(movementDao.getForGoal(existing.id))
                ?: return@withTransaction null
            val goal = FinancialGoalEntity(existing?.id ?: UUID.randomUUID().toString(), title.trim(),
                category.trim().ifBlank { "سایر" }, targetAmountToman, targetDateAt,
                priority.takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM",
                derivedStatus(saved, targetAmountToman, existing?.status), existing?.createdAt ?: now, now, null)
            goalDao.upsert(goal)
            db.recordSyncDispatchIntent()
            goal
        }
    }

    suspend fun setStatus(id: String, status: String): FinancialGoalEntity? {
        if (status !in setOf("ACTIVE", "COMPLETED", "PAUSED")) return null
        return db.withTransaction {
            val goal = goalDao.findById(id) ?: return@withTransaction null
            if (goal.deletedAt != null) return@withTransaction null
            val now = nextRevision(goal.updatedAt) ?: return@withTransaction null
            val saved = balance(movementDao.getForGoal(id)) ?: return@withTransaction null
            val updated = goal.copy(status = derivedStatus(saved, goal.targetAmountToman, status), updatedAt = now)
            goalDao.upsert(updated)
            db.recordSyncDispatchIntent()
            updated
        }
    }

    suspend fun deleteGoal(id: String): FinancialGoalEntity? = db.withTransaction {
        val goal = goalDao.findById(id) ?: return@withTransaction null
        if (goal.deletedAt != null) return@withTransaction null
        val children = movementDao.getForGoal(id).filter { it.deletedAt == null }
        val now = nextRevision(goal.updatedAt) ?: return@withTransaction null
        // Preflight every changed child before writing anything.
        val deleted = children.map { child ->
            val revision = nextRevision(child.updatedAt) ?: return@withTransaction null
            child.copy(updatedAt = revision, deletedAt = revision)
        }
        goalDao.upsert(goal.copy(updatedAt = now, deletedAt = now))
        deleted.forEach { movementDao.upsert(it) }
        db.recordSyncDispatchIntent()
        goal
    }

    suspend fun addMovement(goalId: String, amountToman: Long, note: String?): GoalMovementEntity? {
        if (amountToman == 0L) return null
        return db.withTransaction {
            val goal = goalDao.findById(goalId) ?: return@withTransaction null
            if (goal.deletedAt != null) return@withTransaction null
            val currentBalance = balance(movementDao.getForGoal(goalId)) ?: return@withTransaction null
            val nextBalance = try { Math.addExact(currentBalance, amountToman) }
                catch (_: ArithmeticException) { return@withTransaction null }
            if (nextBalance < 0L) return@withTransaction null
            val now = nextRevision(goal.updatedAt) ?: return@withTransaction null
            val movement = GoalMovementEntity(UUID.randomUUID().toString(), goalId, amountToman,
                note?.trim()?.takeIf { it.isNotBlank() }, now, now, now, null)
            movementDao.upsert(movement)
            // Any local child mutation advances its parent, even without a status change.
            goalDao.upsert(goal.copy(status = derivedStatus(nextBalance, goal.targetAmountToman, goal.status), updatedAt = now))
            db.recordSyncDispatchIntent()
            movement
        }
    }

    suspend fun deleteMovement(id: String): GoalMovementEntity? = db.withTransaction {
        val movement = movementDao.findById(id) ?: return@withTransaction null
        if (movement.deletedAt != null) return@withTransaction null
        val goal = goalDao.findById(movement.goalId) ?: return@withTransaction null
        if (goal.deletedAt != null) return@withTransaction null
        val remaining = movementDao.getForGoal(goal.id).filter { it.id != id }
        val saved = balance(remaining) ?: return@withTransaction null
        val now = nextRevision(goal.updatedAt) ?: return@withTransaction null
        val revision = nextRevision(movement.updatedAt) ?: return@withTransaction null
        movementDao.upsert(movement.copy(updatedAt = revision, deletedAt = revision))
        goalDao.upsert(goal.copy(status = derivedStatus(saved, goal.targetAmountToman, goal.status), updatedAt = now))
        db.recordSyncDispatchIntent()
        movement
    }

    suspend fun saveGoalWithUndo(expected: FinancialGoalEntity?, title: String, category: String,
        targetAmountToman: Long, targetDateAt: Long?, priority: String): GoalUndoReceipt? =
        withReceipt(expected?.id, expected) {
            saveGoal(expected?.id, title, category, targetAmountToman, targetDateAt, priority)
        }

    suspend fun setStatusWithUndo(expected: FinancialGoalEntity, status: String): GoalUndoReceipt? =
        withReceipt(expected.id, expected) { setStatus(expected.id, status) }

    suspend fun deleteGoalWithUndo(expected: FinancialGoalEntity): GoalUndoReceipt? =
        withReceipt(expected.id, expected) {
            deleteGoal(expected.id)?.let { goalDao.findById(it.id) }
        }

    suspend fun addMovementWithUndo(expected: FinancialGoalEntity, amountToman: Long, note: String?): GoalUndoReceipt? =
        withReceipt(expected.id, expected) {
            addMovement(expected.id, amountToman, note)?.let { goalDao.findById(expected.id) }
        }

    suspend fun deleteMovementWithUndo(expected: GoalMovementEntity): GoalUndoReceipt? =
        withReceipt(expected.goalId, expectedMovement = expected) {
            deleteMovement(expected.id)?.let { goalDao.findById(expected.goalId) }
        }

    private suspend fun withReceipt(goalId: String?, expectedGoal: FinancialGoalEntity? = null,
        expectedMovement: GoalMovementEntity? = null, action: suspend () -> FinancialGoalEntity?): GoalUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            val before = goalId?.let { goalDao.findById(it) }
            if (goalId != null && (before == null || before.deletedAt != null)) return@withTransaction null
            if (expectedGoal != null && before != expectedGoal) return@withTransaction null
            if (expectedMovement != null && movementDao.findById(expectedMovement.id) != expectedMovement) return@withTransaction null
            val children = goalId?.let { movementDao.getForGoal(it) }.orEmpty()
            val after = action() ?: return@withTransaction null
            GoalUndoReceipt(db, before, after, children, movementDao.getForGoal(after.id))
        }
    }

    suspend fun undo(receipt: GoalUndoReceipt): FinancialGoalEntity? {
        db.requireStandaloneFinancialAction()
        if (receipt.database !== db) return null
        return receipt.mutex.withLock {
            if (receipt.consumed) return@withLock null
            val restored = db.withTransaction {
                val current = goalDao.findById(receipt.after.id)
                val children = movementDao.getForGoal(receipt.after.id)
                // Compare the whole aggregate, including inactive children and membership.
                if (current != receipt.after || children != receipt.afterMovements) return@withTransaction null
                requireNotNull(current)
                val now = nextRevision(current.updatedAt) ?: return@withTransaction null
                val beforeById = receipt.beforeMovements.associateBy { it.id }
                val afterById = receipt.afterMovements.associateBy { it.id }
                val changed = children.filter { beforeById[it.id] != afterById[it.id] }.map { child ->
                    val revision = nextRevision(child.updatedAt) ?: return@withTransaction null
                    val prior = beforeById[child.id]
                    if (prior == null) child.copy(updatedAt = revision, deletedAt = revision)
                    else child.copy(amountToman = prior.amountToman, note = prior.note, occurredAt = prior.occurredAt,
                        updatedAt = revision, deletedAt = prior.deletedAt)
                }
                val replacements = changed.associateBy { it.id }
                val finalChildren = children.map { replacements[it.id] ?: it }
                val before = receipt.before
                val goal = if (before == null) current.copy(updatedAt = now, deletedAt = now)
                else {
                    val saved = balance(finalChildren) ?: return@withTransaction null
                    current.copy(title = before.title, category = before.category, targetAmountToman = before.targetAmountToman,
                        targetDateAt = before.targetDateAt, priority = before.priority,
                        status = derivedStatus(saved, before.targetAmountToman, before.status),
                        updatedAt = now, deletedAt = before.deletedAt)
                }
                goalDao.upsert(goal)
                changed.forEach { movementDao.upsert(it) }
                db.recordSyncDispatchIntent()
                goal
            }
            if (restored != null) receipt.consumed = true
            restored
        }
    }

    private fun nextRevision(previous: Long?): Long? =
        if (previous == Long.MAX_VALUE) null else maxOf(System.currentTimeMillis(), (previous ?: -1L) + 1L)

    private fun balance(rows: List<GoalMovementEntity>): Long? {
        // BigInteger prevents intermediate and SQLite SUM overflow with signed movements.
        val sum = rows.filter { it.deletedAt == null }.fold(BigInteger.ZERO) { total, row ->
            total + BigInteger.valueOf(row.amountToman)
        }
        return if (sum.signum() < 0 || sum > BigInteger.valueOf(Long.MAX_VALUE)) null else sum.toLong()
    }

    private fun derivedStatus(balance: Long, target: Long, previousStatus: String?): String = when {
        balance >= target -> "COMPLETED"
        previousStatus == "PAUSED" -> "PAUSED"
        else -> "ACTIVE"
    }
}
