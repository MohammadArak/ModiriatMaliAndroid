package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WealthRepository internal constructor(private val db: FinanceDatabase) {
    constructor(context: Context) : this(FinanceDatabase.get(context))
    private val dao = db.wealthItemDao()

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
    ): WealthItemEntity? {
        if (title.isBlank() || amountToman <= 0L) return null
        val cleanKind = kind.uppercase()
            .takeIf { it in setOf("ASSET", "LIABILITY", "RECEIVABLE") }
            ?: return null
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = id?.let { dao.findById(it) }
            val item = WealthItemEntity(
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
            dao.upsert(item)
            db.recordSyncDispatchIntent()
            item
        }
    }

    suspend fun delete(id: String) = db.withTransaction {
        if (dao.findById(id) != null) {
            val now = System.currentTimeMillis()
            dao.markDeleted(id, now, now)
            db.recordSyncDispatchIntent()
        }
    }

    suspend fun restore(snapshot: WealthItemEntity): WealthItemEntity = db.withTransaction {
        val restored = snapshot.copy(
            updatedAt = System.currentTimeMillis(),
            deletedAt = null
        )
        dao.upsert(restored)
        db.recordSyncDispatchIntent()
        restored
    }
}
