package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromServer(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions ORDER BY transactionAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE status = 'PENDING' ORDER BY transactionAt DESC")
    fun observePending(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions WHERE syncStatus = 'PENDING'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE syncStatus = 'PENDING' ORDER BY updatedAt ASC LIMIT :limit")
    suspend fun getPendingSync(limit: Int = 250): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): TransactionEntity?

    @Query("UPDATE transactions SET syncStatus = 'SYNCED' WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query(
        """
        UPDATE transactions
        SET category = :category,
            note = :note,
            status = 'CONFIRMED',
            syncStatus = 'PENDING',
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun confirmReview(id: String, category: String, note: String?, updatedAt: Long)

    @Query("SELECT * FROM transactions WHERE dedupeKey = :key LIMIT 1")
    suspend fun findByDedupeKey(key: String): TransactionEntity?

    @Query(
        """
        SELECT * FROM transactions
        WHERE type = 'EXPENSE'
          AND bankName = :bankName
          AND transactionAt BETWEEN :from AND :to
        ORDER BY ABS(transactionAt - :targetTime) ASC
        """
    )
    suspend fun findExpenseNear(bankName: String, from: Long, to: Long, targetTime: Long): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions
        SET merchantName = :merchantName,
            counterpartyHint = :counterpartyHint,
            contextKind = :contextKind,
            contextAmount = :contextAmount,
            contextAmountUnit = :contextAmountUnit,
            feeAmount = :feeAmount,
            suggestedCategory = :suggestedCategory,
            suggestedReason = :suggestedReason,
            suggestionConfidence = :suggestionConfidence,
            syncStatus = 'PENDING',
            updatedAt = :updatedAt
        WHERE id = :transactionId
        """
    )
    suspend fun attachContext(
        transactionId: String,
        merchantName: String?,
        counterpartyHint: String?,
        contextKind: String,
        contextAmount: Long,
        contextAmountUnit: String,
        feeAmount: Long?,
        suggestedCategory: String?,
        suggestedReason: String?,
        suggestionConfidence: Double?,
        updatedAt: Long
    )
}
