package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WealthItemDao {
    @Query("SELECT * FROM wealth_items WHERE deletedAt IS NULL ORDER BY kind ASC, updatedAt DESC")
    fun observeActive(): Flow<List<WealthItemEntity>>

    @Query("SELECT * FROM wealth_items ORDER BY updatedAt ASC, id ASC")
    suspend fun getAll(): List<WealthItemEntity>

    @Query("SELECT * FROM wealth_items WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): WealthItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WealthItemEntity)

    @Query("UPDATE wealth_items SET deletedAt = :deletedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markDeleted(id: String, deletedAt: Long, updatedAt: Long)
}
