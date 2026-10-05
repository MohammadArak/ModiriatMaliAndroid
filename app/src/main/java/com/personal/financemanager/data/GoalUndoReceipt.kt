package com.personal.financemanager.data

import java.util.Collections
import kotlinx.coroutines.sync.Mutex

/** In-process committed aggregate receipt; never persist, export or sync it. */
class GoalUndoReceipt internal constructor(
    internal val database: FinanceDatabase,
    val before: FinancialGoalEntity?,
    val after: FinancialGoalEntity,
    beforeMovements: List<GoalMovementEntity>,
    afterMovements: List<GoalMovementEntity>
) {
    internal val beforeMovements: List<GoalMovementEntity> = Collections.unmodifiableList(beforeMovements.toList())
    internal val afterMovements: List<GoalMovementEntity> = Collections.unmodifiableList(afterMovements.toList())
    internal val mutex = Mutex()
    internal var consumed = false
}
