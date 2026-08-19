package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sms_patterns",
    indices = [Index(value = ["enabled"]), Index(value = ["priority"])]
)
data class SmsPatternEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bankName: String,
    val enabled: Boolean,
    val priority: Int,
    val action: String,
    val senderContains: String?,
    val requiredTerms: String,
    val amountMarker: String?,
    val balanceMarker: String?,
    val accountMarker: String?,
    val amountUnit: String,
    val createdAt: Long,
    val updatedAt: Long
)
