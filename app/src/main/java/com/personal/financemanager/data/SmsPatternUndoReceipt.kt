package com.personal.financemanager.data

import kotlinx.coroutines.sync.Mutex

/** In-process receipt for the exact committed local setting and its mutation generation. */
class SmsPatternUndoReceipt internal constructor(
    internal val database: FinanceDatabase,
    val before: SmsPatternEntity?,
    val after: SmsPatternEntity?,
    internal val patternId: String,
    internal val generation: String,
    internal val revision: Long
) {
    internal val mutex = Mutex()
    internal var consumed = false
}
