package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialGoalDao {
    @Query("SELECT * FROM financial_goals WHERE deletedAt IS NULL ORDER BY CASE status WHEN 'ACTIVE' THEN 0 WHEN 'COMPLETED' THEN 1 ELSE 2 END, updatedAt DESC")
    fun observeActive(): Flow<List<FinancialGoalEntity>>

    @Query("SELECT * FROM financial_goals ORDER BY updatedAt ASC")
    suspend fun getAll(): List<FinancialGoalEntity>

    @Query("SELECT * FROM financial_goals WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): FinancialGoalEntity?

    // REPLACE deletes the parent first and cascades every goal movement.
    @Upsert
    suspend fun upsert(item: FinancialGoalEntity)

    @Query("UPDATE financial_goals SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long): Int
}
