package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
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
            val existing = id?.let { dao.findById(it) }
            val now = nextWealthRevision(existing?.updatedAt) ?: return@withTransaction null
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

    suspend fun delete(id: String): WealthItemEntity? = db.withTransaction {
        val existing = dao.findById(id) ?: return@withTransaction null
        if (existing.deletedAt != null) return@withTransaction null
        val now = nextWealthRevision(existing.updatedAt) ?: return@withTransaction null
        dao.markDeleted(id, now, now)
        db.recordSyncDispatchIntent()
        existing
    }

    /** Capture actual before/after under Room; publish the receipt after standalone commit. */
    suspend fun saveWithUndo(
        expected: WealthItemEntity?,
        kind: String,
        title: String,
        category: String,
        amountToman: Long,
        note: String?,
        includeInNetWorth: Boolean = true
    ): WealthUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            val before = expected?.let { dao.findById(it.id) }
            if (expected != null && (before != expected || before?.deletedAt != null)) {
                return@withTransaction null
            }
            val after = save(expected?.id, kind, title, category, amountToman, note, includeInNetWorth)
                ?: return@withTransaction null
            WealthUndoReceipt(db, before, after)
        }
    }

    suspend fun deleteWithUndo(expected: WealthItemEntity): WealthUndoReceipt? {
        db.requireStandaloneFinancialAction()
        return db.withTransaction {
            if (dao.findById(expected.id) != expected) return@withTransaction null
            val before = delete(expected.id) ?: return@withTransaction null
            WealthUndoReceipt(db, before, requireNotNull(dao.findById(before.id)))
        }
    }

    /** Restore only the fields owned by the saved change while retaining current identity. */
    suspend fun undo(receipt: WealthUndoReceipt): WealthItemEntity? {
        db.requireStandaloneFinancialAction()
        if (receipt.database !== db) return null
        return receipt.mutex.withLock {
            if (receipt.consumed) return@withLock null
            val restored = db.withTransaction {
                val current = dao.findById(receipt.after.id)
                if (current != receipt.after) return@withTransaction null
                requireNotNull(current)
                val now = nextWealthRevision(current.updatedAt) ?: return@withTransaction null
                val before = receipt.before
                val row = if (before == null) {
                    current.copy(updatedAt = now, deletedAt = now)
                } else {
                    current.copy(kind = before.kind, title = before.title, category = before.category,
                        amountToman = before.amountToman, note = before.note,
                        includeInNetWorth = before.includeInNetWorth, updatedAt = now, deletedAt = before.deletedAt)
                }
                dao.upsert(row)
                db.recordSyncDispatchIntent()
                row
            }
            // Caller transactions are forbidden; rollback must not consume RAM state.
            if (restored != null) receipt.consumed = true
            restored
        }
    }

    private fun nextWealthRevision(previous: Long?): Long? {
        if (previous == Long.MAX_VALUE) return null
        return maxOf(System.currentTimeMillis(), (previous ?: -1L) + 1L)
    }
}
