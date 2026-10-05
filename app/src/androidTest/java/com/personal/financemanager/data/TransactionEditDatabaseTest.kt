package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Same edit/undo/learning contracts on the encrypted Android database. */
@RunWith(AndroidJUnit4::class)
class TransactionEditDatabaseTest {
    private fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
    id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
    at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
    null, null, null, null, null, null, null, null, null, at, at, null
)
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var context: Context
    private var scheduled = 0
    private val original = financialRow("edit", at = 1_791_000_000_000).copy(status = "PENDING",
        amountUnit = "UNKNOWN", balanceUnit = "UNKNOWN", category = null, note = "قبل",
        merchantName = "فروشگاه مصنوعی", suggestedCategory = "خوراک", suggestedReason = "نمونه",
        rawSms = "متن مصنوعی", tags = "قدیم", splits = "خوراک|1000")
    private fun open() {
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, "review-edit-encrypted-test.db")
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 51).toByte() })
                .toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) { scheduled++ }
    }
    @Before fun setup() {
        System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase("review-edit-encrypted-test.db"); open()
    }
    @After fun cleanup() { db.close(); context.deleteDatabase("review-edit-encrypted-test.db") }
    private suspend fun edit(row: TransactionEntity = original, category: String = "خوراک"): TransactionEditReceipt {
        val result = repo.updateTransaction(row, "EXPENSE", category, "  بعد  ", "RIAL", "تازه", "خوراک|2000")
        assertTrue(result is TransactionEditResult.Saved)
        return (result as TransactionEditResult.Saved).receipt
    }
    @Test fun reviewFieldsAndReceiptAreSavedTogetherWithoutChangingIdentityOrContext() = runBlocking {
        val row = original.copy(contextKind = "PURCHASE", contextAmount = 300, feeAmount = 20)
        db.transactionDao().insert(row); val receipt = edit(row)
        assertEquals(row, receipt.before)
        assertEquals(row.copy(type = "EXPENSE", category = "خوراک", note = "بعد", amountUnit = "RIAL",
            balanceUnit = "RIAL", status = "CONFIRMED", tags = "تازه", splits = "خوراک|2000",
            updatedAt = receipt.after.updatedAt), receipt.after)
        assertEquals(receipt.after, db.transactionDao().findById(row.id)); assertTrue(receipt.after.updatedAt > row.updatedAt)
        assertEquals(1, scheduled)
    }
    @Test fun oldFinancialPrivacyOrIdentitySnapshotCannotEdit() = runBlocking {
        db.transactionDao().insert(original)
        listOf(original.copy(amount = original.amount + 1), original.copy(rawSms = ""),
            original.copy(category = "خانه"), original.copy(dedupeKey = "new-key"),
            original.copy(updatedAt = original.updatedAt + 1)).forEach { changed ->
            db.transactionDao().update(changed)
            assertEquals(TransactionEditResult.Changed, repo.updateTransaction(original, "EXPENSE", "خوراک", null))
            assertEquals(changed, db.transactionDao().findById(original.id))
        }
        assertEquals(0, scheduled); assertTrue(db.learningRuleDao().getAll().isEmpty())
    }
    @Test fun missingAndDeletedRecordsCannotBeEditedOrResurrected() = runBlocking {
        assertEquals(TransactionEditResult.Changed, repo.updateTransaction(original, "EXPENSE", "خوراک", null))
        val deleted = original.copy(deletedAt = 123); db.transactionDao().insert(deleted)
        assertEquals(TransactionEditResult.Changed, repo.updateTransaction(original, "EXPENSE", "خوراک", null))
        assertEquals(TransactionEditResult.Changed, repo.updateTransaction(deleted, "EXPENSE", "خوراک", null))
        assertEquals(deleted, db.transactionDao().findById(original.id)); assertEquals(0, scheduled)
    }
    @Test fun simultaneousEditsOfOneRevisionCommitExactlyOnce() = runBlocking {
        db.transactionDao().insert(original)
        val results = coroutineScope { (0 until 12).map { i -> async(Dispatchers.IO) {
            repo.updateTransaction(original, "EXPENSE", "دسته$i", "یادداشت$i", "RIAL", "برچسب$i", null)
        } }.awaitAll() }
        val saved = results.filterIsInstance<TransactionEditResult.Saved>().single().receipt
        assertEquals(11, results.count { it == TransactionEditResult.Changed })
        assertEquals(saved.after, db.transactionDao().findById(original.id)); assertEquals(1, scheduled)
    }
    @Test fun acknowledgementIsAllowedAndLocalOnlyEditsAndUndoRemainLocal() = runBlocking {
        db.transactionDao().insert(original.copy(syncStatus = "SYNCED")); val ack = edit()
        assertEquals("SYNCED", ack.before.syncStatus); assertEquals("PENDING", ack.after.syncStatus)
        val local = original.copy(id = "local", dedupeKey = "key-local", syncStatus = "LOCAL_ONLY", source = "DEBUG_MANUAL")
        db.transactionDao().insert(local); val receipt = edit(local)
        assertEquals("LOCAL_ONLY", receipt.after.syncStatus); assertTrue(repo.undoTransactionEdit(receipt))
        assertEquals("LOCAL_ONLY", db.transactionDao().findById(local.id)?.syncStatus); assertEquals(1, scheduled)
    }
    @Test fun undoAfterAckRestoresOnlyReviewFieldsAndCannotBeRepeated() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        db.transactionDao().markSyncedIfUnchanged(original.id, receipt.after.updatedAt)
        assertTrue(repo.undoTransactionEdit(receipt))
        val restored = requireNotNull(db.transactionDao().findById(original.id))
        assertEquals(original.copy(updatedAt = restored.updatedAt), restored)
        assertTrue(restored.updatedAt > receipt.after.updatedAt); assertFalse(repo.undoTransactionEdit(receipt))
        assertFalse(repo.learnFromConfirmedEdit(receipt)); assertTrue(db.learningRuleDao().getAll().isEmpty())
    }
    @Test fun laterEditDeletionOrPrivacyPurgeBlocksUndoWithoutOverwritingAnything() = runBlocking {
        db.transactionDao().insert(original)
        listOf<(TransactionEntity) -> TransactionEntity>({ it.copy(note = "تغییر تازه") },
            { it.copy(deletedAt = it.updatedAt + 1) }, { it.copy(rawSms = "") }).forEach { change ->
            db.transactionDao().update(original); val receipt = edit(); val changed = change(receipt.after)
            db.transactionDao().update(changed)
            assertFalse(repo.undoTransactionEdit(receipt)); assertFalse(repo.learnFromConfirmedEdit(receipt))
            assertEquals(changed, db.transactionDao().findById(original.id))
        }
        assertTrue(db.learningRuleDao().getAll().isEmpty())
    }
    @Test fun obsoleteEditReceiptCannotUndoASecondEditOrItsUndo() = runBlocking {
        db.transactionDao().insert(original); val first = edit(); val second = edit(first.after, "خانه")
        assertFalse(repo.undoTransactionEdit(first)); assertTrue(repo.undoTransactionEdit(second))
        val current = db.transactionDao().findById(original.id)
        assertFalse(repo.undoTransactionEdit(first)); assertEquals(current, db.transactionDao().findById(original.id))
    }
    @Test fun databaseFailureRollsBackAllReviewFieldsAndDoesNotScheduleSync() = runBlocking {
        db.transactionDao().insert(original)
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER reject_review BEFORE UPDATE ON transactions WHEN NEW.tags = 'blocked' BEGIN SELECT RAISE(ABORT, 'synthetic rejection'); END")
        try {
            repo.updateTransaction(original, "EXPENSE", "خوراک", "new", "RIAL", "blocked", null)
            fail("Expected database rejection")
        } catch (error: Exception) { assertTrue(error.toString().contains("synthetic rejection")) }
        assertEquals(original, db.transactionDao().findById(original.id)); assertEquals(0, scheduled)
        assertTrue(db.learningRuleDao().getAll().isEmpty())
    }
    @Test fun delayedLearningConsumesSavedReceiptOnceAndBlocksLaterUndo() = runBlocking {
        db.transactionDao().insert(original); val receipt = edit()
        val results = coroutineScope { (0 until 12).map { async(Dispatchers.IO) { repo.learnFromConfirmedEdit(receipt) } }.awaitAll() }
        assertEquals(1, results.count { it }); assertEquals(1, db.learningRuleDao().getAll().single().confirmations)
        assertFalse(repo.undoTransactionEdit(receipt)); assertEquals(receipt.after, db.transactionDao().findById(original.id))
    }
    @Test fun notificationConfirmationIsAtomicAndLearningDoesNotRepeat() = runBlocking {
        db.transactionDao().insert(original)
        val results = coroutineScope { (0 until 12).map { async(Dispatchers.IO) { repo.confirmSuggestion(original.id) } }.awaitAll() }
        assertEquals(1, results.count { it }); assertEquals("CONFIRMED", db.transactionDao().findById(original.id)?.status)
        assertEquals(1, db.learningRuleDao().getAll().single().confirmations)
        assertFalse(repo.confirmSuggestion(original.id)); assertFalse(repo.confirmSuggestion("missing"))
    }
    @Test fun blankCategoryAndMaximumTimestampAreRejectedAndTransferRulesRemainProtected() = runBlocking {
        db.transactionDao().insert(original)
        assertEquals(TransactionEditResult.Invalid, repo.updateTransaction(original, "EXPENSE", "  ", null))
        val extreme = original.copy(updatedAt = Long.MAX_VALUE); db.transactionDao().update(extreme)
        assertEquals(TransactionEditResult.Invalid, repo.updateTransaction(extreme, "EXPENSE", "خوراک", null))
        assertEquals(extreme, db.transactionDao().findById(original.id))
        val transfer = original.copy(type = "TRANSFER", contextKind = "TRANSFER", balanceUnit = "TOMAN")
        db.transactionDao().update(transfer); val receipt = edit(transfer, TransferCategories.OWN_OUT)
        assertEquals("TRANSFER", receipt.after.type); assertNull(receipt.after.splits); assertEquals("TOMAN", receipt.after.balanceUnit)
    }
    @Test fun notificationConfirmationKeepsExistingManualDescription() = runBlocking {
        val row = original.copy(note = "  نوشتهٔ خودم\nخط دوم  ")
        db.transactionDao().insert(row); assertTrue(repo.confirmSuggestion(row.id))
        assertEquals(row.note, db.transactionDao().findById(row.id)?.note)
    }
    @Test fun notificationConfirmationCopiesExactSuggestedDescriptionWhenNoteIsAbsent() = runBlocking {
        val row = original.copy(note = null, suggestedReason = "  قسط ماشین\nشمارهٔ ۲  ")
        db.transactionDao().insert(row); assertTrue(repo.confirmSuggestion(row.id))
        assertEquals(row.suggestedReason, db.transactionDao().findById(row.id)?.note)
    }
    @Test fun savingUnchangedSuggestedDescriptionKeepsItsFormatting() = runBlocking {
        val row = original.copy(note = null, suggestedReason = "  خرید\nخانه  ")
        db.transactionDao().insert(row)
        val result = repo.updateTransaction(row, row.type, "خوراک", row.suggestedReason)
        assertTrue(result is TransactionEditResult.Saved)
        assertEquals(row.suggestedReason, db.transactionDao().findById(row.id)?.note)
    }
    @Test fun notificationConfirmationPreservesIntentionallyEmptyExistingNote() = runBlocking {
        val row = original.copy(note = "", suggestedReason = "پیشنهاد")
        db.transactionDao().insert(row); assertTrue(repo.confirmSuggestion(row.id))
        assertEquals("", db.transactionDao().findById(row.id)?.note)
    }
}
