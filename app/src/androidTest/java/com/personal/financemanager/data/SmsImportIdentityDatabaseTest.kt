package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personal.financemanager.sms.SmsIdentity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Actual encrypted Room + repository tests; require a device/emulator, never count compilation as execution. */
@RunWith(AndroidJUnit4::class)
class SmsImportIdentityDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private val sender = "Bank Mellat"
    private val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"
    private val sent = 1_790_000_000_000L
    private val received = sent + 23_456L

    @Before fun setup() {
        System.loadLibrary("sqlcipher")
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(NAME)
        val key = ByteArray(32) { (it + 21).toByte() }
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII)))
            .build()
        repo = TransactionRepository(db) {}
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }

    private suspend fun inbox() = repo.ingestSmsDetailed(sender, body,
        SmsIdentity.sentTimestamp(received, sent), received, "SMS_IMPORT", false, received)

    @Test fun broadcastThenRepeatedInboxImportsCreateOneTransaction() = runBlocking {
        val broadcast = repo.ingestSmsDetailed(sender, body, sent, received, scheduleSync = false) as SmsIngestResult.Inserted
        repeat(3) { assertEquals(broadcast.transaction.id, (inbox() as SmsIngestResult.Duplicate).transaction.id) }
        assertEquals(1, db.transactionDao().getAllForSync().size)
    }

    @Test fun legacyInboxReviewSurvivesReimport() = runBlocking {
        val old = repo.ingestSmsDetailed(sender, body, received, received, "SMS_IMPORT", false) as SmsIngestResult.Inserted
        val reviewed = old.transaction.copy(status = "CONFIRMED", category = "خوراک", note = "حفظ شود", tags = "خرید", splits = "خانه|10000")
        db.transactionDao().update(reviewed)
        assertEquals(reviewed, (inbox() as SmsIngestResult.Duplicate).transaction)
        assertEquals(listOf(reviewed), db.transactionDao().getAllForSync())
    }

    @Test fun simultaneousImportsAndBroadcastCreateOneTransaction() = runBlocking {
        val results = coroutineScope {
            (0 until 12).map { index -> async(Dispatchers.IO) {
                if (index % 2 == 0) inbox()
                else repo.ingestSmsDetailed(sender, body, sent, received, scheduleSync = false)
            } }.awaitAll()
        }
        assertEquals(1, results.count { it is SmsIngestResult.Inserted })
        assertEquals(11, results.count { it is SmsIngestResult.Duplicate })
        assertEquals(1, db.transactionDao().getAllForSync().size)
    }

    @Test fun twoEqualPurchasesAtDifferentSentTimesAreBothKept() = runBlocking {
        inbox()
        assertTrue(repo.ingestSmsDetailed(sender, body, sent + 1000L, received + 1000L, "SMS_IMPORT", false, received + 1000L) is SmsIngestResult.Inserted)
        assertEquals(2, db.transactionDao().getAllForSync().size)
    }

    @Test fun deletedLegacyTransactionIsNotResurrectedByInbox() = runBlocking {
        val old = repo.ingestSmsDetailed(sender, body, received, received, "SMS_IMPORT", false) as SmsIngestResult.Inserted
        db.transactionDao().softDelete(old.transaction.id, received + 1, "PENDING", received + 1)
        assertNotNull((inbox() as SmsIngestResult.Duplicate).transaction.deletedAt)
        assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    private suspend fun legacyPair(): DuplicateCandidate {
        val live = (repo.ingestSmsDetailed(sender, body, sent, received, scheduleSync = false) as SmsIngestResult.Inserted).transaction
        val old = (repo.ingestSmsDetailed(sender, body, received, received, "SMS_IMPORT", false) as SmsIngestResult.Inserted).transaction
        return DuplicateCandidate(live, old, requireNotNull(DuplicateTransactions.evidence(live, old)))
    }

    @Test fun reviewedDuplicateDeletionPreservesBothSnapshotsAndBlocksReimport() = runBlocking {
        val pair = legacyPair()
        val edited = pair.second.copy(note = "یادداشت نسخهٔ دوم", tags = "خرید", splits = "خوراک|10000")
        db.transactionDao().update(edited)
        val candidate = pair.copy(second = edited)
        val result = repo.deleteReviewedDuplicate(candidate, edited.id) as DuplicateDeleteResult.Deleted
        assertEquals(pair.first, db.transactionDao().findById(pair.first.id))
        assertEquals(edited.note, result.receipt.removedAfter.note)
        assertEquals(edited.tags, result.receipt.removedAfter.tags)
        assertEquals(edited.splits, result.receipt.removedAfter.splits)
        assertEquals("PENDING", result.receipt.removedAfter.syncStatus)
        assertTrue(inbox() is SmsIngestResult.Duplicate)
        assertEquals(2, db.transactionDao().getAllForSync().size)
    }
    @Test fun duplicateUndoAfterSyncAckRestoresRetainedData() = runBlocking {
        val pair = legacyPair()
        val result = repo.deleteReviewedDuplicate(pair, pair.second.id) as DuplicateDeleteResult.Deleted
        db.transactionDao().update(result.receipt.removedAfter.copy(syncStatus = "SYNCED"))
        assertTrue(repo.undoDuplicateDeletion(result.receipt))
        val restored = requireNotNull(db.transactionDao().findById(pair.second.id))
        assertNull(restored.deletedAt)
        assertEquals(pair.second.dedupeKey, restored.dedupeKey)
        assertEquals("PENDING", restored.syncStatus)
        assertFalse(repo.undoDuplicateDeletion(result.receipt))
    }
    @Test fun changedPairCannotBeDeletedFromStaleReview() = runBlocking {
        val pair = legacyPair()
        db.transactionDao().update(pair.first.copy(note = "ویرایش تازه", updatedAt = pair.first.updatedAt + 1))
        assertEquals(DuplicateDeleteResult.Changed, repo.deleteReviewedDuplicate(pair, pair.second.id))
        assertNull(db.transactionDao().findById(pair.second.id)?.deletedAt)
    }
    @Test fun linkedContextPreventsDuplicateDeletion() = runBlocking {
        val pair = legacyPair()
        db.smsContextDao().insert(SmsContextEntity("synthetic-context", "synthetic-context-key", "ملت", "PURCHASE",
            850_000, "RIAL", "فروشگاه نمونه", null, sender, "", sent, pair.second.id, sent))
        assertEquals(DuplicateDeleteResult.Linked, repo.deleteReviewedDuplicate(pair, pair.second.id))
        assertNull(db.transactionDao().findById(pair.second.id)?.deletedAt)
    }
    @Test fun installmentPaymentPreventsDuplicateDeletion() = runBlocking {
        val pair = legacyPair()
        val installment = pair.second.copy(category = "اقساط و بدهی")
        db.transactionDao().update(installment)
        assertEquals(DuplicateDeleteResult.Linked, repo.deleteReviewedDuplicate(pair.copy(second = installment), installment.id))
        assertNull(db.transactionDao().findById(installment.id)?.deletedAt)
    }
    @Test fun undoNeverOverwritesARecordChangedAfterDeletion() = runBlocking {
        val pair = legacyPair()
        val result = repo.deleteReviewedDuplicate(pair, pair.second.id) as DuplicateDeleteResult.Deleted
        val changed = result.receipt.removedAfter.copy(note = "ویرایش از دستگاه دیگر", updatedAt = result.receipt.removedAfter.updatedAt + 1)
        db.transactionDao().update(changed)
        assertFalse(repo.undoDuplicateDeletion(result.receipt))
        assertEquals(changed, db.transactionDao().findById(changed.id))
    }
    private fun reopen() {
        db.close()
        val key = ByteArray(32) { (it + 21).toByte() }
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) {}
    }
    @Test fun persistedUndoSurvivesReopenAndSyncAcknowledgement() = runBlocking {
        val pair = legacyPair()
        val receipt = (repo.deleteReviewedDuplicate(pair, pair.second.id) as DuplicateDeleteResult.Deleted).receipt
        reopen()
        db.transactionDao().update(receipt.removedAfter.copy(syncStatus = "SYNCED"))
        val saved = requireNotNull(repo.observeDuplicateUndo().first())
        assertTrue(repo.undoDuplicateDeletion(saved))
        assertNull(repo.observeDuplicateUndo().first())
        assertNull(db.localReviewDao().lastUndo())
        assertNull(db.transactionDao().findById(pair.second.id)?.deletedAt)
    }
    @Test fun concurrentUndoRestoresExactlyOnce() = runBlocking {
        val pair = legacyPair()
        val receipt = (repo.deleteReviewedDuplicate(pair, pair.second.id) as DuplicateDeleteResult.Deleted).receipt
        reopen()
        val restored = coroutineScope { (0 until 8).map { async(Dispatchers.IO) { repo.undoDuplicateDeletion(receipt) } }.awaitAll() }
        assertEquals(1, restored.count { it })
        assertNull(db.localReviewDao().lastUndo())
    }
    @Test fun staleUndoCannotConsumeANewerDeletion() = runBlocking {
        val pair = legacyPair()
        val old = (repo.deleteReviewedDuplicate(pair, pair.second.id) as DuplicateDeleteResult.Deleted).receipt
        assertTrue(repo.undoDuplicateDeletion(old))
        val currentSecond = requireNotNull(db.transactionDao().findById(pair.second.id))
        val current = (repo.deleteReviewedDuplicate(pair.copy(second = currentSecond), currentSecond.id) as DuplicateDeleteResult.Deleted).receipt
        reopen()
        assertFalse(repo.undoDuplicateDeletion(old))
        assertNotNull(db.localReviewDao().lastUndo())
        assertTrue(repo.undoDuplicateDeletion(current))
    }
    companion object { private const val NAME = "sms-import-identity-test.db" }
}
