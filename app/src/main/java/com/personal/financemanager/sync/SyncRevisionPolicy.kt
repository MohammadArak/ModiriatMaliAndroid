package com.personal.financemanager.sync

/** Content equality, not wall-clock ordering, decides whether a local edit is dirty. */
internal object SyncRevisionPolicy {
    fun isDirty(localFingerprint: String, acknowledgedFingerprint: String?): Boolean =
        localFingerprint != acknowledgedFingerprint

    fun mayApplyRemote(localFingerprint: String?, acknowledgedFingerprint: String?, conflictId: String?): Boolean =
        localFingerprint == null || (conflictId == null && acknowledgedFingerprint != null &&
            localFingerprint == acknowledgedFingerprint)

    fun mayApplyAcknowledgement(currentFingerprint: String?, sentFingerprint: String): Boolean =
        currentFingerprint != null && currentFingerprint == sentFingerprint
}
