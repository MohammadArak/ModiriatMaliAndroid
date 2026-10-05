package com.personal.financemanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TransactionEntity::class,
        SmsPatternEntity::class,
        SmsContextEntity::class,
        LearningRuleEntity::class,
        BudgetEntity::class,
        WealthItemEntity::class,
        FinancialGoalEntity::class,
        GoalMovementEntity::class,
        UnknownSmsReviewEntity::class,
        DuplicateUndoEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun smsPatternDao(): SmsPatternDao
    abstract fun smsContextDao(): SmsContextDao
    abstract fun learningRuleDao(): LearningRuleDao
    abstract fun budgetDao(): BudgetDao
    abstract fun wealthItemDao(): WealthItemDao
    abstract fun financialGoalDao(): FinancialGoalDao
    abstract fun goalMovementDao(): GoalMovementDao
    abstract fun localReviewDao(): LocalReviewDao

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

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS learning_rules (
                        id TEXT NOT NULL PRIMARY KEY,
                        matchType TEXT NOT NULL,
                        matchValue TEXT NOT NULL,
                        displayValue TEXT NOT NULL,
                        category TEXT NOT NULL,
                        reason TEXT,
                        confirmations INTEGER NOT NULL,
                        corrections INTEGER NOT NULL,
                        confidence REAL NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_learning_rules_matchType_matchValue ON learning_rules(matchType, matchValue)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS budgets (
                        category TEXT NOT NULL PRIMARY KEY,
                        monthlyLimitToman INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS wealth_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        kind TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        amountToman INTEGER NOT NULL,
                        note TEXT,
                        includeInNetWorth INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wealth_items_kind ON wealth_items(kind)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wealth_items_updatedAt ON wealth_items(updatedAt)")
            }
        }


        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS financial_goals (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        targetAmountToman INTEGER NOT NULL,
                        targetDateAt INTEGER,
                        priority TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_goals_status ON financial_goals(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_financial_goals_updatedAt ON financial_goals(updatedAt)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS goal_movements (
                        id TEXT NOT NULL PRIMARY KEY,
                        goalId TEXT NOT NULL,
                        amountToman INTEGER NOT NULL,
                        note TEXT,
                        occurredAt INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goal_movements_goalId ON goal_movements(goalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goal_movements_updatedAt ON goal_movements(updatedAt)")
            }
        }


        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN deletedAt INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS goal_movements_new (
                        id TEXT NOT NULL PRIMARY KEY,
                        goalId TEXT NOT NULL,
                        amountToman INTEGER NOT NULL,
                        note TEXT,
                        occurredAt INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        deletedAt INTEGER,
                        FOREIGN KEY(goalId) REFERENCES financial_goals(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO goal_movements_new (id, goalId, amountToman, note, occurredAt, createdAt, updatedAt, deletedAt)
                    SELECT gm.id, gm.goalId, gm.amountToman, gm.note, gm.occurredAt, gm.createdAt, gm.updatedAt, gm.deletedAt
                    FROM goal_movements gm
                    WHERE EXISTS (SELECT 1 FROM financial_goals fg WHERE fg.id = gm.goalId)
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE goal_movements")
                db.execSQL("ALTER TABLE goal_movements_new RENAME TO goal_movements")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goal_movements_goalId ON goal_movements(goalId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_goal_movements_updatedAt ON goal_movements(updatedAt)")
            }
        }

        /** Tags and category splits: two nullable text columns, no data rewrite. */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN tags TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN splits TEXT")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS unknown_sms_reviews (dedupeKey TEXT NOT NULL PRIMARY KEY, legacyKey TEXT, receivedAt INTEGER NOT NULL, smsTimestamp INTEGER NOT NULL, sender TEXT NOT NULL, rawSms TEXT NOT NULL, reason TEXT NOT NULL, state TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_unknown_sms_reviews_state_receivedAt ON unknown_sms_reviews(state, receivedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_unknown_sms_reviews_legacyKey ON unknown_sms_reviews(legacyKey)")
                db.execSQL("CREATE TABLE IF NOT EXISTS duplicate_delete_undo (slot INTEGER NOT NULL PRIMARY KEY, transactionId TEXT NOT NULL, snapshotHash TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
            MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10
        )

        const val DATABASE_NAME = "finance_manager.db"

        fun get(context: Context): FinanceDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: run {
                val app = context.applicationContext
                val builder = Room.databaseBuilder(app, FinanceDatabase::class.java, DATABASE_NAME)
                    .addMigrations(*ALL_MIGRATIONS)
                val database = builder
                    .openHelperFactory(DatabaseEncryption.openHelperFactory(app, DATABASE_NAME))
                    .build()
                try {
                    // Validate the actual key/schema before publishing this instance.
                    // MainActivity prepares it on IO before creating its ViewModel.
                    database.openHelper.writableDatabase
                } catch (error: LinkageError) {
                    runCatching { database.close() }
                    throw DatabaseAccessException(DatabaseAccessException.Reason.ENGINE_UNAVAILABLE, error)
                } catch (error: Exception) {
                    runCatching { database.close() }
                    throw DatabaseAccessException(DatabaseAccessException.Reason.OPEN_FAILED, error)
                }
                database
            }.also { INSTANCE = it }
        }
    }
}
