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
    companion object { private const val NAME = "sms-import-identity-test.db" }
}
