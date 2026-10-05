package com.personal.financemanager.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DuplicateUndoRecord(
    @Embedded val transaction: TransactionEntity,
    val savedHash: String
)

@Dao
interface LocalReviewDao {
    @Query("SELECT * FROM unknown_sms_reviews WHERE state = 'OPEN' ORDER BY receivedAt DESC, dedupeKey LIMIT :limit")
    fun observeUnknown(limit: Int): Flow<List<UnknownSmsReviewEntity>>

    @Query("SELECT COUNT(*) FROM unknown_sms_reviews WHERE state = 'OPEN'")
    fun observeUnknownCount(): Flow<Int>

    @Query("SELECT * FROM unknown_sms_reviews WHERE dedupeKey = :key OR legacyKey = :key LIMIT 1")
    suspend fun findUnknown(key: String): UnknownSmsReviewEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnknown(row: UnknownSmsReviewEntity): Long

    @Query("UPDATE unknown_sms_reviews SET state = :state, rawSms = '' WHERE dedupeKey = :key")
    suspend fun closeUnknown(key: String, state: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUndo(row: DuplicateUndoEntity)

    @Query("SELECT * FROM duplicate_delete_undo WHERE slot = 1")
    suspend fun lastUndo(): DuplicateUndoEntity?

    @Query("SELECT t.*, u.snapshotHash AS savedHash FROM transactions t JOIN duplicate_delete_undo u ON u.transactionId = t.id WHERE u.slot = 1")
    fun observeUndo(): Flow<DuplicateUndoRecord?>

    @Query("DELETE FROM duplicate_delete_undo WHERE slot = 1")
    suspend fun clearUndo()
}
