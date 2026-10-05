package com.personal.financemanager.data

import kotlinx.coroutines.sync.Mutex

/** Ephemeral UI receipt tied to the committed financial revision and database instance.
 * No persistence, Room entity, backup, or sync payload. */
class WealthUndoReceipt internal constructor(
    internal val database: FinanceDatabase,
    val before: WealthItemEntity?,
    val after: WealthItemEntity
) {
    internal val mutex = Mutex()
    internal var consumed = false
}
