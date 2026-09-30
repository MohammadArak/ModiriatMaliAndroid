package com.personal.financemanager.sync

import org.junit.Assert.*
import org.junit.Test

class SyncRevisionPolicyTest {
    @Test fun untrackedLocalRowIsPendingEvenIfItsOldSyncStatusWasSynced() {
        assertTrue(SyncRevisionPolicy.isDirty("local", null))
        assertFalse(SyncRevisionPolicy.mayApplyRemote("local", null, null))
    }
    @Test fun sameMillisecondEditCannotBeAcknowledgedByAnOlderSnapshot() {
        assertFalse(SyncRevisionPolicy.mayApplyAcknowledgement("content-after-edit", "content-sent"))
        assertTrue(SyncRevisionPolicy.isDirty("content-after-edit", "content-sent"))
    }
    @Test fun cleanRowMayReceiveAnOlderClockWithANewerServerRevision() {
        assertTrue(SyncRevisionPolicy.mayApplyRemote("same", "same", null))
    }
    @Test fun conflictedRowRemainsProtected() {
        assertFalse(SyncRevisionPolicy.mayApplyRemote("same", "same", "conflict"))
    }
    @Test fun missingLocalRowMayBeCreated() {
        assertTrue(SyncRevisionPolicy.mayApplyRemote(null, null, null))
        assertFalse(SyncRevisionPolicy.mayApplyAcknowledgement(null, "sent"))
    }
    @Test fun fullPayloadMatchIsRequiredForAcknowledgement() {
        assertTrue(SyncRevisionPolicy.mayApplyAcknowledgement("sent", "sent"))
        assertFalse(SyncRevisionPolicy.isDirty("sent", "sent"))
    }
}
