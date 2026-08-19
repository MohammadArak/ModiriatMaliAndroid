package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class BudgetRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).budgetDao()

    fun observeAll(): Flow<List<BudgetEntity>> = dao.observeAll()
    suspend fun getAll(): List<BudgetEntity> = dao.getAll()

    suspend fun set(category: String, monthlyLimitToman: Long) {
        if (category.isBlank() || monthlyLimitToman <= 0L) return
        val now = System.currentTimeMillis()
        val existing = dao.find(category)
        dao.upsert(
            BudgetEntity(
                category = category,
                monthlyLimitToman = monthlyLimitToman,
                enabled = true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
        )
    }

    suspend fun setEnabled(category: String, enabled: Boolean) {
        val existing = dao.find(category) ?: return
        if (existing.deletedAt != null) return
        dao.upsert(
            existing.copy(
                enabled = enabled,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun delete(category: String) {
        val now = System.currentTimeMillis()
        dao.markDeleted(category, now, now)
    }

    suspend fun upsertFromServer(budget: BudgetEntity) {
        val local = dao.find(budget.category)
        if (local == null || budget.updatedAt >= local.updatedAt) dao.upsert(budget)
    }
}
