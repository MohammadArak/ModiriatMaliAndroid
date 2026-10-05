package com.personal.financemanager.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.personal.financemanager.sms.SmsIdentity
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/** Real encrypted Room: scheduling must see a completed insertion/enrichment/queue commit. */
@RunWith(AndroidJUnit4::class)
class IngestionCommitDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private var requests = 0
    private val sender = "Bank Mellat"
    private val at = 1_790_000_000_000L
    private val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"
    private val purchase = "خرید از فروشگاه مصنوعی مبلغ 850,000 رمز پویا"
    private val key get() = SmsIdentity.transactionKeys(sender, purchase, at, null).first()
    @Before fun setup() {
        System.loadLibrary("sqlcipher"); context = ApplicationProvider.getApplicationContext(); context.deleteDatabase(NAME)
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME).openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(ByteArray(32) { (it + 81).toByte() }).toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) { assertFalse("Scheduling inside Room transaction", db.inTransaction()); requests++ }
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(NAME) }
    private suspend fun financial() = repo.ingestSmsDetailed(sender, body, at, scheduleSync = false) as SmsIngestResult.Inserted
    private suspend fun contextual(schedule: Boolean = true) = repo.ingestSmsDetailed(sender, purchase, at, scheduleSync = schedule) as SmsIngestResult.ContextHandled
    private fun abortClaims() {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER abort_context_claim BEFORE UPDATE OF matchedTransactionId ON sms_contexts BEGIN SELECT RAISE(ABORT, 'synthetic claim failure'); END")
    }
    @Test fun contextAfterFinancialSchedulesOnceOutsideCompletedTransaction() = runBlocking {
        val inserted = financial(); assertTrue(contextual().inserted); assertEquals(1, requests)
        val saved = requireNotNull(db.transactionDao().findById(inserted.transaction.id))
        assertEquals("PURCHASE", saved.contextKind); assertEquals("فروشگاه مصنوعی", saved.merchantName)
        assertEquals(1, db.smsContextDao().linkedCount(saved.id))
    }
    @Test fun financialAfterContextSchedulesOneFullyEnrichedRecord() = runBlocking {
        assertTrue(contextual().inserted); assertEquals(0, requests)
        val result = repo.ingestSmsDetailed(sender, body, at) as SmsIngestResult.Inserted
        assertEquals(1, requests); assertEquals("PURCHASE", db.transactionDao().findById(result.transaction.id)?.contextKind)
        assertEquals(1, db.smsContextDao().linkedCount(result.transaction.id))
    }
    @Test fun batchImportSuppressesContextAndFinancialRequestsInBothArrivalOrders() = runBlocking {
        val inserted = financial(); contextual(false); assertEquals(0, requests)
        assertEquals("PURCHASE", db.transactionDao().findById(inserted.transaction.id)?.contextKind)
        val later = at + 60 * 60 * 1000L
        repo.ingestSmsDetailed(sender, purchase, later, scheduleSync = false)
        val second = repo.ingestSmsDetailed(sender, body, later, scheduleSync = false) as SmsIngestResult.Inserted
        assertEquals(0, requests); assertEquals("PURCHASE", db.transactionDao().findById(second.transaction.id)?.contextKind)
    }
    @Test fun repeatedContextImportDoesNotRepeatAttachmentOrScheduling() = runBlocking {
        financial(); contextual(); assertFalse(contextual().inserted); assertEquals(1, requests)
        assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    @Test fun unknownContextRetrySchedulesOnlyAfterQueueClosureAndAttachment() = runBlocking {
        financial()
        db.localReviewDao().insertUnknown(UnknownSmsReviewEntity(key, null, System.currentTimeMillis(), at, sender,
            purchase, "SYNTHETIC", "OPEN", System.currentTimeMillis()))
        repo = TransactionRepository(db) {
            assertFalse(db.inTransaction()); requests++
            runBlocking { assertEquals("RESOLVED", db.localReviewDao().findUnknown(key)?.state) }
        }
        assertTrue(repo.retryUnknownSms(key) is SmsIngestResult.ContextHandled); assertEquals(1, requests)
        assertEquals("", db.localReviewDao().findUnknown(key)?.rawSms); assertNull(repo.retryUnknownSms(key))
        assertEquals(1, requests)
    }
    @Test fun failedContextClaimRollsBackEnrichmentAndContextWithoutScheduling() = runBlocking {
        val inserted = financial(); abortClaims()
        try { contextual(); fail("Expected failed claim") } catch (error: RuntimeException) {
            assertTrue(error.message.orEmpty().contains("synthetic claim failure"))
        }
        assertEquals(inserted.transaction, db.transactionDao().findById(inserted.transaction.id)); assertEquals(0, requests)
        assertTrue(db.smsContextDao().findUnmatchedNear("ملت", at - 1, at + 1, at).isEmpty())
    }
    @Test fun failedClaimWhenFinancialArrivesRollsBackInsertedIdentityAndKeepsContext() = runBlocking {
        contextual(); abortClaims()
        try { repo.ingestSmsDetailed(sender, body, at); fail("Expected failed claim") } catch (error: RuntimeException) {
            assertTrue(error.message.orEmpty().contains("synthetic claim failure"))
        }
        assertTrue(db.transactionDao().getAllForSync().isEmpty()); assertEquals(0, requests)
        assertEquals(1, db.smsContextDao().findUnmatchedNear("ملت", at - 1, at + 1, at).size)
    }
    @Test fun schedulingExceptionAfterContextCommitPreservesIdentityAndMatchedData() = runBlocking {
        val inserted = financial()
        repo = TransactionRepository(db) { assertFalse(db.inTransaction()); requests++; throw IllegalStateException("synthetic scheduling failure") }
        assertTrue(contextual().inserted); assertTrue(repo.syncSchedulingRetryNeeded.value)
        assertEquals("PURCHASE", db.transactionDao().findById(inserted.transaction.id)?.contextKind)
        assertEquals(1, db.smsContextDao().linkedCount(inserted.transaction.id)); assertFalse(contextual().inserted)
        assertEquals(1, requests); assertEquals(1, db.transactionDao().getAllForSync().size)
    }
    companion object { private const val NAME = "ingestion-commit-encrypted.db" }
}
