package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsPatternDao {
    @Query("SELECT * FROM sms_patterns ORDER BY priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<SmsPatternEntity>>

    @Query("SELECT * FROM sms_patterns WHERE enabled = 1 ORDER BY priority DESC, createdAt DESC")
    suspend fun getEnabled(): List<SmsPatternEntity>

    @Query("SELECT * FROM sms_patterns WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SmsPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pattern: SmsPatternEntity)

    @Delete
    suspend fun delete(pattern: SmsPatternEntity)

    @Query("UPDATE sms_patterns SET enabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long)
}
