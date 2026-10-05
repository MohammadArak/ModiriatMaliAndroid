package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class SmsPatternRepository internal constructor(private val database: FinanceDatabase) {
    constructor(context: Context) : this(FinanceDatabase.get(context))
    private val dao = database.smsPatternDao()

    fun observeAll(): Flow<List<SmsPatternEntity>> = dao.observeAll()

    suspend fun saveWithUndo(expected: SmsPatternEntity?, draft: SmsPatternDraft): SmsPatternUndoReceipt? {
        database.requireStandaloneFinancialAction()
        if (SmsPatternValidation.error(draft) != null) return null
        if (expected == null && (draft.id != null || draft.createdAt != null)) return null
        if (expected != null && (draft.id != expected.id || draft.createdAt != expected.createdAt)) return null
        return database.withTransaction {
            if (expected != null && (dao.findById(expected.id) != expected || expected.updatedAt == Long.MAX_VALUE)) return@withTransaction null
            val now = nextRevision(expected?.updatedAt)
            val entity = SmsPatternEntity(
                id = expected?.id ?: UUID.randomUUID().toString(),
                name = draft.name.trim(), bankName = draft.bankName.trim(),
                enabled = draft.enabled, priority = draft.priority.coerceIn(0, 1_000), action = draft.action,
                senderContains = draft.senderContains?.trim()?.takeIf { it.isNotBlank() },
                requiredTerms = draft.requiredTerms.trim(),
                amountMarker = draft.amountMarker?.trim()?.takeIf { it.isNotBlank() },
                balanceMarker = draft.balanceMarker?.trim()?.takeIf { it.isNotBlank() },
                accountMarker = draft.accountMarker?.trim()?.takeIf { it.isNotBlank() },
                amountUnit = draft.amountUnit, createdAt = expected?.createdAt ?: now, updatedAt = now)
            val journal = SmsPatternChangeJournal(database.openHelper.writableDatabase)
            journal.install()
            dao.upsert(entity)
            receipt(expected, entity, entity.id, journal, now)
        }
    }

    suspend fun setEnabledWithUndo(expected: SmsPatternEntity, enabled: Boolean): SmsPatternUndoReceipt? {
        database.requireStandaloneFinancialAction()
        return database.withTransaction {
            if (dao.findById(expected.id) != expected || expected.updatedAt == Long.MAX_VALUE ||
                expected.enabled == enabled) return@withTransaction null
            val after = expected.copy(enabled = enabled, updatedAt = nextRevision(expected.updatedAt))
            val journal = SmsPatternChangeJournal(database.openHelper.writableDatabase)
            journal.install(); dao.upsert(after)
            receipt(expected, after, after.id, journal, after.updatedAt)
        }
    }

    suspend fun deleteWithUndo(expected: SmsPatternEntity): SmsPatternUndoReceipt? {
        database.requireStandaloneFinancialAction()
        return database.withTransaction {
            if (dao.findById(expected.id) != expected || expected.updatedAt == Long.MAX_VALUE) return@withTransaction null
            val revision = nextRevision(expected.updatedAt)
            val journal = SmsPatternChangeJournal(database.openHelper.writableDatabase)
            journal.install(); dao.delete(expected)
            receipt(expected, null, expected.id, journal, revision)
        }
    }

    suspend fun undo(receipt: SmsPatternUndoReceipt): Boolean {
        database.requireStandaloneFinancialAction()
        if (receipt.database !== database) return false
        return receipt.mutex.withLock {
            if (receipt.consumed) return@withLock false
            val restored = database.withTransaction {
                val before = receipt.before; val after = receipt.after
                if ((before == null && after == null) || before?.id?.let { it != receipt.patternId } == true ||
                    after?.id?.let { it != receipt.patternId } == true || receipt.revision == Long.MAX_VALUE ||
                    (after != null && after.updatedAt != receipt.revision) ||
                    (before != null && before.updatedAt >= receipt.revision) ||
                    (before != null && after != null && before.createdAt != after.createdAt)) return@withTransaction false
                val journal = SmsPatternChangeJournal(database.openHelper.writableDatabase)
                if (journal.generation(receipt.patternId) != receipt.generation ||
                    dao.findById(receipt.patternId) != after) return@withTransaction false
                journal.install()
                if (before == null) dao.delete(requireNotNull(after))
                else dao.upsert(before.copy(updatedAt = nextRevision(receipt.revision)))
                check(journal.generation(receipt.patternId) != receipt.generation) { "Pattern mutation did not advance its token" }
                true
            }
            if (restored) receipt.consumed = true
            restored
        }
    }

    private fun receipt(before: SmsPatternEntity?, after: SmsPatternEntity?, id: String,
        journal: SmsPatternChangeJournal, revision: Long) =
        SmsPatternUndoReceipt(database, before, after, id, requireNotNull(journal.generation(id)), revision)

    private fun nextRevision(previous: Long? = null): Long {
        check(previous != Long.MAX_VALUE) { "Pattern revision is exhausted" }
        return maxOf(System.currentTimeMillis(), (previous ?: 0L) + 1L)
    }
}
