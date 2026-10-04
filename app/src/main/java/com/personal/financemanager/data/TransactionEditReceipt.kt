package com.personal.financemanager.data

import kotlinx.coroutines.sync.Mutex

/** Session-only receipt; never written to preferences, backups or synchronization. */
class TransactionEditReceipt internal constructor(
    val before: TransactionEntity,
    val after: TransactionEntity
) {
    internal val dispositionMutex = Mutex()
    internal var consumed = false
    val shouldLearn: Boolean get() = before.status == "PENDING" ||
        before.type != after.type || before.category != after.category
}

sealed interface TransactionEditResult {
    data class Saved(val receipt: TransactionEditReceipt) : TransactionEditResult
    data object Changed : TransactionEditResult
    data object Invalid : TransactionEditResult
}

internal object TransactionEditPolicy {
    fun matches(expected: TransactionEntity, current: TransactionEntity?): Boolean =
        TransactionDeletionPolicy.canDelete(expected, current)

    /** A receipt can revert only fields owned by review, never identity or financial context. */
    fun valid(receipt: TransactionEditReceipt): Boolean {
        val before = receipt.before; val after = receipt.after
        return before.deletedAt == null && after.deletedAt == null && after.updatedAt > before.updatedAt &&
            after.copy(type = before.type, category = before.category, note = before.note,
                amountUnit = before.amountUnit, balanceUnit = before.balanceUnit, status = before.status,
                tags = before.tags, splits = before.splits, syncStatus = before.syncStatus,
                updatedAt = before.updatedAt) == before
    }
}
