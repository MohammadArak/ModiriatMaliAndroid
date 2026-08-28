package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class BudgetRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).budgetDao()

    fun observeAll(): Flow<List<BudgetEntity>> = dao.observeAll()
    fun observeAllIncludingDeleted(): Flow<List<BudgetEntity>> = dao.observeAllIncludingDeleted()
    suspend fun getAll(): List<BudgetEntity> = dao.getAll()

    suspend fun set(category: String, monthlyLimitToman: Long): BudgetEntity? {
        val normalizedCategory = category.trim()
        if (normalizedCategory.isBlank() || monthlyLimitToman <= 0L) return null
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
        return saved
    }

    suspend fun setEnabled(category: String, enabled: Boolean): BudgetEntity? {
        val existing = dao.find(category) ?: return null
        if (existing.deletedAt != null) return null
        val saved = existing.copy(
            enabled = enabled,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(saved)
        return saved
    }

    suspend fun delete(category: String): BudgetEntity? {
        val existing = dao.find(category) ?: return null
        if (existing.deletedAt != null) return null
        val now = System.currentTimeMillis()
        dao.markDeleted(category, now, now)
        return existing
    }

    suspend fun restore(snapshot: BudgetEntity): BudgetEntity {
        val restored = snapshot.copy(
            deletedAt = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(restored)
        return restored
    }

    suspend fun upsertFromServer(budget: BudgetEntity) {
        val local = dao.find(budget.category)
        if (local == null || budget.updatedAt >= local.updatedAt) dao.upsert(budget)
    }
}
