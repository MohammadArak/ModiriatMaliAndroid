package com.personal.financemanager.data

import java.util.Collections
import kotlinx.coroutines.sync.Mutex

/** In-process undo proof for the actual committed local rule rows; never exported or synced. */
class LearningRuleUndoReceipt internal constructor(
    internal val database: FinanceDatabase,
    before: List<LearningRuleEntity>,
    after: List<LearningRuleEntity>
) {
    val before: List<LearningRuleEntity> = Collections.unmodifiableList(ArrayList(before))
    val after: List<LearningRuleEntity> = Collections.unmodifiableList(ArrayList(after))
    internal val mutex = Mutex()
    internal var consumed = false
}

