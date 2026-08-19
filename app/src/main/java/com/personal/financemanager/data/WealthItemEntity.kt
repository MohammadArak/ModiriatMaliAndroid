package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "wealth_items",
    indices = [Index(value = ["kind"]), Index(value = ["updatedAt"])]
)
data class WealthItemEntity(
    @PrimaryKey val id: String,
    val kind: String, // ASSET / LIABILITY / RECEIVABLE
    val title: String,
    val category: String,
    val amountToman: Long,
    val note: String?,
    val includeInNetWorth: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)
