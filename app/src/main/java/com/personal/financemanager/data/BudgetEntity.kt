package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val category: String,
    val monthlyLimitToman: Long,
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)
