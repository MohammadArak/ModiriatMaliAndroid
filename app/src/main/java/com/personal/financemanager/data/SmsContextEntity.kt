package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sms_contexts",
    indices = [
        Index(value = ["dedupeKey"], unique = true),
        Index(value = ["matchedTransactionId"]),
        Index(value = ["smsTimestamp"]),
        Index(value = ["bankName"])
    ]
)
data class SmsContextEntity(
    @PrimaryKey val id: String,
    val dedupeKey: String,
    val bankName: String,
    val kind: String,
    val amount: Long,
    val amountUnit: String,
    val merchantName: String?,
    val counterpartyHint: String?,
    val sender: String,
    val rawSms: String,
    val smsTimestamp: Long,
    val matchedTransactionId: String?,
    val createdAt: Long
)
