package com.personal.financemanager.data

import com.personal.financemanager.util.Hashing

object DuplicateUndoPolicy {
    // Sync acknowledgement alone is allowed; every other snapshot field must still match.
    fun fingerprint(row: TransactionEntity): String = Hashing.sha256(row.copy(syncStatus = "").toString())
    fun canRestore(row: TransactionEntity?, savedHash: String): Boolean =
        row != null && row.deletedAt != null && fingerprint(row) == savedHash
}
