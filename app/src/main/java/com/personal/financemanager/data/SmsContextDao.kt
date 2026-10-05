package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SmsContextDao {
    @Query("SELECT COUNT(*) FROM sms_contexts WHERE matchedTransactionId = :transactionId")
    suspend fun linkedCount(transactionId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(context: SmsContextEntity): Long

    @Query("SELECT * FROM sms_contexts WHERE dedupeKey = :key LIMIT 1")
    suspend fun findByDedupeKey(key: String): SmsContextEntity?

    @Query(
        """
        SELECT * FROM sms_contexts
        WHERE matchedTransactionId IS NULL
          AND bankName = :bankName
          AND smsTimestamp BETWEEN :from AND :to
        ORDER BY ABS(smsTimestamp - :targetTime) ASC
        """
    )
    suspend fun findUnmatchedNear(
        bankName: String,
        from: Long,
        to: Long,
        targetTime: Long
    ): List<SmsContextEntity>

    @Query("SELECT * FROM sms_contexts WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): SmsContextEntity?

    @Query("""
        UPDATE sms_contexts SET matchedTransactionId = :transactionId
        WHERE id = :contextId AND matchedTransactionId IS NULL
          AND NOT EXISTS (SELECT 1 FROM sms_contexts WHERE matchedTransactionId = :transactionId)
    """)
    suspend fun markMatched(contextId: String, transactionId: String): Int
}
