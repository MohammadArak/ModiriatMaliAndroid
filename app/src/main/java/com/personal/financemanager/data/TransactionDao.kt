package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY id")
    suspend fun getAllForSync(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFromServer(transaction: TransactionEntity)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY transactionAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND status = 'PENDING' ORDER BY transactionAt DESC")
    fun observePending(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions WHERE deletedAt IS NULL AND status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions WHERE syncStatus = 'PENDING'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE syncStatus = 'PENDING' ORDER BY updatedAt ASC LIMIT :limit")
    suspend fun getPendingSync(limit: Int = 250): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): TransactionEntity?

    @Query(
        """
        UPDATE transactions
        SET syncStatus = 'SYNCED'
        WHERE id = :id
          AND syncStatus = 'PENDING'
          AND updatedAt = :expectedUpdatedAt
        """
    )
    suspend fun markSyncedIfUnchanged(id: String, expectedUpdatedAt: Long): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteForSyncMerge(id: String)

    @Query(
        """
        UPDATE transactions
        SET type = :type,
            category = :category,
            note = :note,
            amountUnit = COALESCE(:amountUnit, amountUnit),
            balanceUnit = CASE
                WHEN balanceUnit = 'UNKNOWN' AND :amountUnit IS NOT NULL THEN :amountUnit
                ELSE balanceUnit
            END,
            status = 'CONFIRMED',
            syncStatus = :syncStatus,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateReview(
        id: String,
        type: String,
        category: String,
        note: String?,
        amountUnit: String?,
        syncStatus: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE transactions
        SET deletedAt = :deletedAt,
            syncStatus = :syncStatus,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun softDelete(
        id: String,
        deletedAt: Long,
        syncStatus: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM transactions WHERE dedupeKey = :key LIMIT 1")
    suspend fun findByDedupeKey(key: String): TransactionEntity?

    // Inbox selection uses DATE (received), while transactionAt uses DATE_SENT.
    // Include older sent messages and tombstones so a later import cannot resurrect them.
    @Query("SELECT dedupeKey FROM transactions")
    suspend fun getDedupeKeys(): List<String>

    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL
          AND type = :type
          AND bankName = :bankName
          AND contextKind IS NULL AND contextAmount IS NULL AND contextAmountUnit IS NULL
          AND feeAmount IS NULL AND merchantName IS NULL AND counterpartyHint IS NULL
          AND NOT EXISTS (SELECT 1 FROM sms_contexts WHERE matchedTransactionId = transactions.id)
          AND transactionAt BETWEEN :from AND :to
        ORDER BY ABS(transactionAt - :targetTime) ASC
        """
    )
    suspend fun findNear(type: String, bankName: String, from: Long, to: Long, targetTime: Long): List<TransactionEntity>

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
          AND deletedAt IS NULL AND updatedAt = :expectedUpdatedAt
          AND contextKind IS NULL AND contextAmount IS NULL AND contextAmountUnit IS NULL
          AND feeAmount IS NULL AND merchantName IS NULL AND counterpartyHint IS NULL
          AND NOT EXISTS (SELECT 1 FROM sms_contexts WHERE matchedTransactionId = transactions.id)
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
        updatedAt: Long,
        expectedUpdatedAt: Long
    ): Int

    @Query(
        """
        SELECT * FROM transactions
        WHERE deletedAt IS NULL AND status = 'CONFIRMED' AND category IS NOT NULL
          AND transactionAt >= :since
        """
    )
    suspend fun getConfirmedSince(since: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND status = 'PENDING' AND transactionAt >= :since")
    suspend fun getPendingSince(since: Long): List<TransactionEntity>

    @Query(
        """
        UPDATE transactions
        SET suggestedCategory = :category, suggestedReason = :reason, suggestionConfidence = :confidence,
            syncStatus = :syncStatus, updatedAt = :updatedAt
        WHERE id = :id AND status = 'PENDING' AND deletedAt IS NULL AND updatedAt = :expectedUpdatedAt
        """
    )
    suspend fun updateSuggestion(id: String, category: String?, reason: String?, confidence: Double?,
        syncStatus: String, updatedAt: Long, expectedUpdatedAt: Long): Int

    @Query("UPDATE transactions SET tags = :tags, splits = :splits, syncStatus = :syncStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTagsAndSplits(id: String, tags: String?, splits: String?, syncStatus: String, updatedAt: Long)
}
