package com.personal.financemanager.data

/** Startup repair of the scheduling marker only; financial rows and revisions are never replayed. */
internal fun FinanceDatabase.recoverPendingTransactionSyncIntent(): Boolean {
    val sql = openHelper.writableDatabase
    check(sql.inTransaction()) { "Recover scheduling intent inside the database transaction" }
    val journal = SyncDispatchJournal(sql)
    if (journal.pendingGeneration() != null) return true
    val pending = sql.query(LEGACY_PENDING_TRANSACTIONS_QUERY).use { it.moveToFirst() }
    if (pending) journal.mark()
    return pending
}

// A pending tombstone needs sending too. Debug and LOCAL_ONLY fixtures never trigger recovery.
internal const val LEGACY_PENDING_TRANSACTIONS_QUERY =
    "SELECT 1 FROM transactions WHERE syncStatus = 'PENDING' AND substr(source,1,5) != 'DEBUG' LIMIT 1"
