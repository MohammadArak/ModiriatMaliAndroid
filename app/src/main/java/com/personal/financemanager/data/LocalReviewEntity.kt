package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Device-local review data, encrypted by the same SQLCipher connection as financial rows. */
@Entity(tableName = "unknown_sms_reviews", indices = [Index(value = ["state", "receivedAt"]), Index(value = ["legacyKey"])])
data class UnknownSmsReviewEntity(
    @PrimaryKey val dedupeKey: String,
    val legacyKey: String?,
    val receivedAt: Long,
    val smsTimestamp: Long,
    val sender: String,
    val rawSms: String,
    val reason: String,
    val state: String,
    val createdAt: Long
)

/** Only the latest ordinary or reviewed-duplicate deletion is undoable. No second copy of raw SMS is saved. */
@Entity(tableName = "duplicate_delete_undo")
data class DuplicateUndoEntity(
    @PrimaryKey val slot: Int = 1,
    val transactionId: String,
    val snapshotHash: String,
    val createdAt: Long
)
