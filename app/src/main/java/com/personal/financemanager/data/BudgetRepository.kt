package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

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
            val now = System.currentTimeMillis()
            val existing = dao.find(normalizedCategory)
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
        val saved = existing.copy(
            enabled = enabled,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(saved)
        db.recordSyncDispatchIntent()
        saved
    }

    suspend fun delete(category: String): BudgetEntity? = db.withTransaction {
        val existing = dao.find(category) ?: return@withTransaction null
        if (existing.deletedAt != null) return@withTransaction null
        val now = System.currentTimeMillis()
        dao.markDeleted(category, now, now)
        db.recordSyncDispatchIntent()
        existing
    }

    suspend fun restore(snapshot: BudgetEntity): BudgetEntity = db.withTransaction {
        val restored = snapshot.copy(
            deletedAt = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(restored)
        db.recordSyncDispatchIntent()
        restored
    }

    suspend fun upsertFromServer(budget: BudgetEntity) {
        val local = dao.find(budget.category)
        if (local == null || budget.updatedAt >= local.updatedAt) dao.upsert(budget)
    }
}
