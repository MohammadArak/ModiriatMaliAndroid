package com.personal.financemanager.data

import org.junit.Assert.*
import org.junit.Test

class DuplicateUndoPolicyTest {
    private val removed = financialRow("undo").copy(deletedAt = 1234, updatedAt = 1234,
        rawSms = "نمونهٔ مصنوعی", tags = "خرید", splits = "خانه|1000", note = "یادداشت محفوظ")
    private val hash = DuplicateUndoPolicy.fingerprint(removed)
    @Test fun syncedAcknowledgementDoesNotInvalidateUndo() {
        assertTrue(DuplicateUndoPolicy.canRestore(removed.copy(syncStatus = "SYNCED"), hash))
    }
    @Test fun activeOrMissingRowCannotBeRestored() {
        assertFalse(DuplicateUndoPolicy.canRestore(null, hash))
        assertFalse(DuplicateUndoPolicy.canRestore(removed.copy(deletedAt = null), hash))
    }
    @Test fun financialAndReviewEditsInvalidateUndo() {
        listOf(removed.copy(amount = removed.amount + 1), removed.copy(category = "خانه"),
            removed.copy(note = "ویرایش"), removed.copy(tags = "سفر"), removed.copy(splits = null),
            removed.copy(status = "PENDING"), removed.copy(updatedAt = 1235)).forEach {
            assertFalse(DuplicateUndoPolicy.canRestore(it, hash))
        }
    }
    @Test fun replacedIdentityAndRemoteDeletionInvalidateUndo() {
        assertFalse(DuplicateUndoPolicy.canRestore(removed.copy(id = "replacement"), hash))
        assertFalse(DuplicateUndoPolicy.canRestore(removed.copy(dedupeKey = "replacement"), hash))
        assertFalse(DuplicateUndoPolicy.canRestore(removed.copy(deletedAt = 1235), hash))
    }
    @Test fun privacyCleanupCannotBeUndoneToExposePurgedText() {
        assertFalse(DuplicateUndoPolicy.canRestore(removed.copy(rawSms = ""), hash))
    }
    @Test fun persistedFingerprintContainsNoFinancialText() {
        assertEquals(64, hash.length)
        assertTrue(hash.matches(Regex("[0-9a-f]{64}")))
        assertFalse(hash.contains(removed.note!!))
    }
}
