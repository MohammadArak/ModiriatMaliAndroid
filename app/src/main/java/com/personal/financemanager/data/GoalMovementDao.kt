package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalMovementDao {
    @Query("SELECT * FROM goal_movements WHERE deletedAt IS NULL ORDER BY occurredAt DESC")
    fun observeActive(): Flow<List<GoalMovementEntity>>

    @Query("SELECT * FROM goal_movements ORDER BY updatedAt ASC")
    suspend fun getAll(): List<GoalMovementEntity>

    @Query("SELECT * FROM goal_movements WHERE goalId = :goalId ORDER BY id ASC")
    suspend fun getForGoal(goalId: String): List<GoalMovementEntity>

    @Query("SELECT * FROM goal_movements WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): GoalMovementEntity?

    @Query("SELECT COALESCE(SUM(amountToman), 0) FROM goal_movements WHERE goalId = :goalId AND deletedAt IS NULL")
    suspend fun activeBalance(goalId: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: GoalMovementEntity)

    @Query("UPDATE goal_movements SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    @Query("UPDATE goal_movements SET deletedAt = :now, updatedAt = :now WHERE goalId = :goalId AND deletedAt IS NULL")
    suspend fun markGoalMovementsDeleted(goalId: String, now: Long): Int
}
