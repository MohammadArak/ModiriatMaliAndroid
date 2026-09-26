package com.personal.financemanager.sync

/**
 * Splits profile rows into requests the server accepts.
 *
 * The server rejects any list longer than its batch limit (500), and a single request
 * carrying the whole profile eventually exceeds both that and the 1 MB body limit.
 * Each request carries one kind of row, in dependency order (goals before goal
 * movements), with at most [batchSize] rows.
 */
internal data class ProfilePushBatch<T>(val kind: ProfileKind, val rows: List<T>)

internal enum class ProfileKind { LEARNING_RULES, BUDGETS, WEALTH_ITEMS, FINANCIAL_GOALS, GOAL_MOVEMENTS }

internal fun <T> planProfileBatches(
    kind: ProfileKind,
    rows: List<T>,
    updatedAt: (T) -> Long,
    pushedThrough: Long,
    batchSize: Int = PROFILE_BATCH_SIZE
): List<ProfilePushBatch<T>> = rows
    .filter { updatedAt(it) > pushedThrough }
    .sortedBy(updatedAt)
    .chunked(batchSize)
    .map { ProfilePushBatch(kind, it) }

internal const val PROFILE_BATCH_SIZE = 400
