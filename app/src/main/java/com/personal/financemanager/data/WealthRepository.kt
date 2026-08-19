package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WealthRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).wealthItemDao()

    fun observeActive(): Flow<List<WealthItemEntity>> = dao.observeActive()
    suspend fun getAll(): List<WealthItemEntity> = dao.getAll()

    suspend fun save(
        id: String?,
        kind: String,
        title: String,
        category: String,
        amountToman: Long,
        note: String?,
        includeInNetWorth: Boolean = true
    ) {
        if (title.isBlank() || amountToman <= 0L) return
        val cleanKind = kind.uppercase().takeIf { it in setOf("ASSET", "LIABILITY", "RECEIVABLE") } ?: return
        val now = System.currentTimeMillis()
        val existing = id?.let { dao.findById(it) }
        dao.upsert(
            WealthItemEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                kind = cleanKind,
                title = title.trim(),
                category = category.trim().ifBlank { "سایر" },
                amountToman = amountToman,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                includeInNetWorth = includeInNetWorth,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
        )
    }

    suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        dao.markDeleted(id, now, now)
    }
}
