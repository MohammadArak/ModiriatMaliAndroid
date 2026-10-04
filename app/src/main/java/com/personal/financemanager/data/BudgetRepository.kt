package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock

class BudgetRepository internal constructor(private val db: FinanceDatabase) {
    constructor(context: Context) : this(FinanceDatabase.get(context))
    private val dao = db.budgetDao()

    fun observeAll(): Flow<List<BudgetEntity>> = dao.observeAll()
    fun observeAllIncludingDeleted(): Flow<List<BudgetEntity>> = dao.observeAllIncludingDeleted()
    suspend fun getAll(): List<BudgetEntity> = dao.getAll()

    suspend fun set(category: String, monthlyLimitToman: Long): BudgetEntity? {
        val normalizedCategory = category.trim()
        if (normalizedCategory.isBlank() || monthlyLimitToman <= 0L) return null
        return db.withTransaction {
            val existing = dao.find(normalizedCategory)
            val now = nextBudgetRevision(existing?.updatedAt) ?: return@withTransaction null
            val saved = BudgetEntity(
                category = normalizedCategory,
                monthlyLimitToman = monthlyLimitToman,
                enabled = existing?.enabled ?: true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
            dao.upsert(saved)
            db.recordSyncDispatchIntent()
            saved
        }
    }

    suspend fun setEnabled(category: String, enabled: Boolean): BudgetEntity? = db.withTransaction {
        val existing = dao.find(category) ?: return@withTransaction null
        if (existing.deletedAt != null) return@withTransaction null
        val now = nextBudgetRevision(existing.updatedAt) ?: return@withTransaction null
        val saved = existing.copy(enabled = enabled, updatedAt = now)
        dao.upsert(saved)
        db.recordSyncDispatchIntent()
        saved
    }

    suspend fun delete(category: String): BudgetEntity? = db.withTransaction {
        val existing = dao.find(category) ?: return@withTransaction null
        if (existing.deletedAt != null) return@withTransaction null
        val now = nextBudgetRevision(existing.updatedAt) ?: return@withTransaction null
        dao.markDeleted(category, now, now)
        db.recordSyncDispatchIntent()
        existing
    }

    /** Issue an ephemeral receipt only after its standalone Room commit has completed. */
    suspend fun setWithUndo(
        category: String,
        monthlyLimitToman: Long,
        expected: BudgetEntity? = null
    ): BudgetUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            val before = dao.find(category.trim())
            if (expected != null && before != expected) return@withTransaction null
            val after = set(category, monthlyLimitToman) ?: return@withTransaction null
            BudgetUndoReceipt(db, before, after)
        }
    }

    suspend fun setEnabledWithUndo(expected: BudgetEntity, enabled: Boolean): BudgetUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            if (dao.find(expected.category) != expected) return@withTransaction null
            val after = setEnabled(expected.category, enabled) ?: return@withTransaction null
            BudgetUndoReceipt(db, expected, after)
        }
    }

    suspend fun deleteWithUndo(expected: BudgetEntity): BudgetUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            if (dao.find(expected.category) != expected) return@withTransaction null
            val before = delete(expected.category) ?: return@withTransaction null
            BudgetUndoReceipt(db, before, requireNotNull(dao.find(before.category)))
        }
    }

    /** Match the complete saved revision; never upsert a caller's old snapshot. */
    suspend fun undo(receipt: BudgetUndoReceipt): BudgetEntity? {
        db.requireStandaloneFinancialAction()
        if (receipt.database !== db) return null
        return receipt.mutex.withLock {
            if (receipt.consumed) return@withLock null
            val restored = db.withTransaction {
                val current = dao.find(receipt.after.category)
                if (current != receipt.after) return@withTransaction null
                requireNotNull(current)
                val now = nextBudgetRevision(current.updatedAt) ?: return@withTransaction null
                val before = receipt.before
                val row = if (before == null) {
                    current.copy(updatedAt = now, deletedAt = now)
                } else {
                    current.copy(
                        monthlyLimitToman = before.monthlyLimitToman,
                        enabled = before.enabled,
                        updatedAt = now,
                        deletedAt = before.deletedAt
                    )
                }
                dao.upsert(row)
                db.recordSyncDispatchIntent()
                row
            }
            // Failed commits do not consume the receipt; caller transactions are forbidden.
            if (restored != null) receipt.consumed = true
            restored
        }
    }

    suspend fun upsertFromServer(budget: BudgetEntity) = db.withTransaction {
        val local = dao.find(budget.category)
        if (local == null || budget.updatedAt >= local.updatedAt) dao.upsert(budget)
    }

    private fun nextBudgetRevision(previous: Long?): Long? {
        if (previous == Long.MAX_VALUE) return null
        return maxOf(System.currentTimeMillis(), (previous ?: -1L) + 1L)
    }
}
