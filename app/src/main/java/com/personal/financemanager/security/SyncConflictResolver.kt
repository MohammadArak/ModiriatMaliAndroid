
package com.personal.financemanager.security

enum class SyncConflictDecision { KEEP_LOCAL_PENDING, ACCEPT_REMOTE, NO_CONFLICT }

/** Local edits that were made after a push snapshot are never silently marked as synced. */
object SyncConflictResolver {
    fun resolve(
        localUpdatedAt: Long,
        remoteUpdatedAt: Long,
        localHasPendingChanges: Boolean,
    ): SyncConflictDecision = when {
        localHasPendingChanges && localUpdatedAt >= remoteUpdatedAt -> SyncConflictDecision.KEEP_LOCAL_PENDING
        remoteUpdatedAt > localUpdatedAt -> SyncConflictDecision.ACCEPT_REMOTE
        else -> SyncConflictDecision.NO_CONFLICT
    }
}
