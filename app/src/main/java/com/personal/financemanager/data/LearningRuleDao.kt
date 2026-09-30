package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningRuleDao {
    @Query("DELETE FROM learning_rules WHERE id = :id")
    suspend fun deleteForSyncMerge(id: String)

    @Query("SELECT * FROM learning_rules WHERE deletedAt IS NULL ORDER BY confirmations DESC, updatedAt DESC")
    fun observeAll(): Flow<List<LearningRuleEntity>>

    @Query("SELECT * FROM learning_rules ORDER BY updatedAt ASC")
    suspend fun getAll(): List<LearningRuleEntity>

    @Query("SELECT * FROM learning_rules WHERE deletedAt IS NULL AND matchType = :matchType AND matchValue = :matchValue LIMIT 1")
    suspend fun find(matchType: String, matchValue: String): LearningRuleEntity?

    @Query("SELECT * FROM learning_rules WHERE matchType = :matchType AND matchValue = :matchValue LIMIT 1")
    suspend fun findAny(matchType: String, matchValue: String): LearningRuleEntity?

    @Query("SELECT * FROM learning_rules WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): LearningRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: LearningRuleEntity)

    @Query("UPDATE learning_rules SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long)
}
