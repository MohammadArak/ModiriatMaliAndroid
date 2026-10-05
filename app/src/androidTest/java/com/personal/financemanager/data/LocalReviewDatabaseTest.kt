package com.personal.financemanager.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.security.PrivacyPreferences
import com.personal.financemanager.security.PrivacyRuntime
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalReviewDatabaseTest {
    private lateinit var context: Context
    private lateinit var db: FinanceDatabase
    private lateinit var repo: TransactionRepository
    private lateinit var privacy: PrivacyPreferences
    private var previousStore = true
    private var previousRetention = 30
    private var previousSync = false
    private val sender = "Bank Mellat"
    private val body = "بانک ملت\nمبلغ 850,000 ریال\nحساب 1234567890\nشناسه پیگیری 123456"
    private var at = 0L
    private fun open() {
        val key = ByteArray(32) { (it + 41).toByte() }
        db = Room.databaseBuilder(context, FinanceDatabase::class.java, NAME)
            .addMigrations(*FinanceDatabase.ALL_MIGRATIONS)
            .openHelperFactory(SupportOpenHelperFactory(DatabaseEncryption.keySpec(key).toByteArray(Charsets.US_ASCII))).build()
        repo = TransactionRepository(db) {}
    }
    @Before fun setup() {
        System.loadLibrary("sqlcipher")
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(NAME)
        PrivacyRuntime.initialize(context)
        privacy = PrivacyPreferences.get(context)
        previousStore = privacy.storeRawSmsLocally; previousRetention = privacy.rawSmsRetentionDays
        previousSync = privacy.syncSanitizedRawSms
        privacy.storeRawSmsLocally = true; privacy.rawSmsRetentionDays = -1
        at = System.currentTimeMillis(); open()
    }
    @After fun cleanup() {
        db.close(); context.deleteDatabase(NAME)
        privacy.storeRawSmsLocally = previousStore; privacy.rawSmsRetentionDays = previousRetention
        privacy.syncSanitizedRawSms = previousSync
    }
    private suspend fun unknown(time: Long = at, received: Long = time) =
        repo.ingestSmsDetailed(sender, body, time, received, "SMS_IMPORT", false, received)
    private suspend fun saved() = repo.observeUnknownSms().first().single()
    private suspend fun pattern() {
        db.smsPatternDao().upsert(SmsPatternEntity("synthetic-review", "نمونهٔ مصنوعی", "ملت", true,
            1000, "EXPENSE", "Mellat", "شناسه پیگیری", "مبلغ", null, "حساب", "RIAL", at, at))
    }
    @Test fun unknownQueueSurvivesEncryptedDatabaseReopen() = runBlocking {
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED, (unknown() as SmsIngestResult.Skipped).inspection.outcome)
        val before = saved(); assertEquals(body, before.rawSms)
        db.close(); open()
        assertEquals(before, saved()); assertTrue(db.transactionDao().getAllForSync().isEmpty())
    }
    @Test fun concurrentAndRepeatedImportsKeepOneQueueEntry() = runBlocking {
        coroutineScope { (0 until 12).map { async(Dispatchers.IO) { unknown() } }.awaitAll() }
        unknown()
        assertEquals(1, repo.observeUnknownSmsCount().first())
    }
    @Test fun legacyTimestampQueueIdentityAndDistinctMessagesArePreserved() = runBlocking {
        unknown(at + 23_456, at + 23_456)
        unknown(at, at + 23_456)
        assertEquals(1, repo.observeUnknownSmsCount().first())
        unknown(at + 1000, at + 1000)
        assertEquals(2, repo.observeUnknownSmsCount().first())
    }
    @Test fun dismissedMessageCannotReturnOnReimportAndBodyIsPurged() = runBlocking {
        unknown(); val row = saved(); repo.dismissUnknownSms(row.dedupeKey)
        db.close(); open(); unknown()
        assertEquals(0, repo.observeUnknownSmsCount().first())
        assertEquals("", db.localReviewDao().findUnknown(row.dedupeKey)?.rawSms)
        assertNull(repo.retryUnknownSms(row.dedupeKey))
    }
    @Test fun patternSavingNeedsExplicitRetryAndRetryCreatesOnlyOnePendingTransaction() = runBlocking {
        unknown(); val row = saved(); pattern()
        assertTrue(db.transactionDao().getAllForSync().isEmpty())
        assertTrue(repo.retryUnknownSms(row.dedupeKey) is SmsIngestResult.Inserted)
        assertNull(repo.retryUnknownSms(row.dedupeKey))
        unknown()
        assertEquals(1, db.transactionDao().getAllForSync().size)
        assertEquals("PENDING", db.transactionDao().getAllForSync().single().status)
        assertEquals(0, repo.observeUnknownSmsCount().first())
        assertEquals("", db.localReviewDao().findUnknown(row.dedupeKey)?.rawSms)
    }
    @Test fun stillUnknownRetryKeepsReviewEntryAndNoFinancialRecord() = runBlocking {
        unknown(); val row = saved()
        assertEquals(SmsProcessingOutcome.UNRECOGNIZED,
            (repo.retryUnknownSms(row.dedupeKey) as SmsIngestResult.Skipped).inspection.outcome)
        assertEquals(row, saved()); assertTrue(db.transactionDao().getAllForSync().isEmpty())
    }
    @Test fun rawTextDisabledOrExpiredIsNeverRetainedAndCannotBeRetried() = runBlocking {
        privacy.storeRawSmsLocally = false; unknown()
        val row = saved(); assertEquals("", row.rawSms); assertNull(repo.retryUnknownSms(row.dedupeKey))
        privacy.storeRawSmsLocally = true; privacy.rawSmsRetentionDays = 1
        unknown(at - 3 * 86_400_000L)
        assertTrue(repo.observeUnknownSms().first().all { it.rawSms.isBlank() })
    }
    @Test fun purgedTextCannotBeResavedByRepeatedImport() = runBlocking {
        unknown(); val row = saved()
        db.openHelper.writableDatabase.execSQL("UPDATE unknown_sms_reviews SET rawSms = ''")
        unknown()
        assertEquals("", db.localReviewDao().findUnknown(row.dedupeKey)?.rawSms)
    }
    @Test fun ignoredNonFinancialAndDebugMessagesDoNotEnterQueue() = runBlocking {
        repo.ingestSmsDetailed("friend", "سلام", at, at, scheduleSync = false)
        repo.ingestSmsDetailed(sender, body, at, at, "DEBUG_SMS", false)
        assertEquals(0, repo.observeUnknownSmsCount().first())
    }
    companion object { private const val NAME = "local-review-test.db" }
}
