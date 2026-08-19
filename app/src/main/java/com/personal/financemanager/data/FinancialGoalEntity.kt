package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "financial_goals",
    indices = [Index(value = ["status"]), Index(value = ["updatedAt"])]
)
data class FinancialGoalEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val targetAmountToman: Long,
    val targetDateAt: Long?,
    val priority: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)
