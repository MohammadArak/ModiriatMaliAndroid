package com.personal.financemanager.data

sealed interface TransactionDeleteResult {
    data class Deleted(val receipt: DuplicateDeleteReceipt) : TransactionDeleteResult
    data object Changed : TransactionDeleteResult
}

object TransactionDeletionPolicy {
    /** Only an acknowledgement of the exact confirmed revision can differ. */
    fun canDelete(confirmed: TransactionEntity, current: TransactionEntity?): Boolean {
        if (confirmed.deletedAt != null || current == null || current.deletedAt != null) return false
        if (current == confirmed) return true
        return confirmed.syncStatus == "PENDING" && current.syncStatus == "SYNCED" &&
            current.copy(syncStatus = confirmed.syncStatus) == confirmed
    }
}
