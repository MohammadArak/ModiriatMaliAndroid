package com.personal.financemanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TransactionEntity::class, SmsPatternEntity::class, SmsContextEntity::class],
    version = 4,
    exportSchema = true
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun smsPatternDao(): SmsPatternDao
    abstract fun smsContextDao(): SmsContextDao

    companion object {
        @Volatile private var INSTANCE: FinanceDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sms_patterns (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        bankName TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        priority INTEGER NOT NULL,
                        action TEXT NOT NULL,
                        senderContains TEXT,
                        requiredTerms TEXT NOT NULL,
                        amountMarker TEXT,
                        balanceMarker TEXT,
                        accountMarker TEXT,
                        amountUnit TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sms_patterns_enabled ON sms_patterns(enabled)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sms_patterns_priority ON sms_patterns(priority)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN merchantName TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN counterpartyHint TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN contextKind TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN contextAmount INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN contextAmountUnit TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN feeAmount INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN suggestedCategory TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sms_contexts (
                        id TEXT NOT NULL PRIMARY KEY,
                        dedupeKey TEXT NOT NULL,
                        bankName TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        amountUnit TEXT NOT NULL,
                        merchantName TEXT,
                        counterpartyHint TEXT,
                        sender TEXT NOT NULL,
                        rawSms TEXT NOT NULL,
                        smsTimestamp INTEGER NOT NULL,
                        matchedTransactionId TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sms_contexts_dedupeKey ON sms_contexts(dedupeKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sms_contexts_matchedTransactionId ON sms_contexts(matchedTransactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sms_contexts_smsTimestamp ON sms_contexts(smsTimestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sms_contexts_bankName ON sms_contexts(bankName)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN suggestedReason TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN suggestionConfidence REAL")
            }
        }

        fun get(context: Context): FinanceDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                FinanceDatabase::class.java,
                "finance_manager.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
                .also { INSTANCE = it }
        }
    }
}
