
package com.personal.financemanager.security

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncConflictResolverTest {
    @Test fun newerPendingLocalEditWinsSafely() {
        assertEquals(
            SyncConflictDecision.KEEP_LOCAL_PENDING,
            SyncConflictResolver.resolve(localUpdatedAt = 200, remoteUpdatedAt = 100, localHasPendingChanges = true),
        )
    }

    @Test fun newerRemoteValueCanBeAcceptedWithoutPendingEdit() {
        assertEquals(
            SyncConflictDecision.ACCEPT_REMOTE,
            SyncConflictResolver.resolve(localUpdatedAt = 100, remoteUpdatedAt = 200, localHasPendingChanges = false),
        )
    }
}
