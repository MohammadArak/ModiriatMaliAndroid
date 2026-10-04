package com.personal.financemanager.data

import kotlinx.coroutines.sync.Mutex

/** In-process snackbar capability, bound to its database and exact committed revision.
 * Not a Room entity, backup item, sync payload, or durable undo across app restart. */
class BudgetUndoReceipt internal constructor(
    internal val database: FinanceDatabase,
    val before: BudgetEntity?,
    val after: BudgetEntity
) {
    internal val mutex = Mutex()
    internal var consumed = false
}
