package com.personal.financemanager.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "learning_rules",
    indices = [Index(value = ["matchType", "matchValue"], unique = true)]
)
data class LearningRuleEntity(
    @PrimaryKey val id: String,
    val matchType: String,
    val matchValue: String,
    val displayValue: String,
    val category: String,
    val reason: String?,
    val confirmations: Int,
    val corrections: Int,
    val confidence: Double,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)
