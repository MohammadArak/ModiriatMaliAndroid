package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["status"]),
        Index(value = ["transactionAt"]),
        Index(value = ["syncStatus"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val dedupeKey: String,
    val type: String,
    val amount: Long,
    val amountUnit: String,
    val balanceAfter: Long?,
    val balanceUnit: String?,
    val bankName: String?,
    val accountHint: String?,
    val sender: String,
    val rawSms: String,
    val transactionAt: Long,
    val receivedAt: Long,
    val category: String?,
    val subcategory: String?,
    val note: String?,
    val status: String,
    val source: String,
    val confidence: Double,
    val syncStatus: String,
    val merchantName: String?,
    val counterpartyHint: String?,
    val contextKind: String?,
    val contextAmount: Long?,
    val contextAmountUnit: String?,
    val feeAmount: Long?,
    val suggestedCategory: String?,
    val suggestedReason: String?,
    val suggestionConfidence: Double?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    /** Comma-separated user tags such as "سفر مشهد"; see [TransactionTags]. */
    val tags: String? = null,
    /** Extra categories for part of the amount; see [TransactionSplits]. */
    val splits: String? = null
)
