package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the real app shell with sample data and saves PNGs for design review.
 * Opt-in only: ./gradlew :app:testDebugUnitTest -Pscreenshots=true --tests '*AppScreenshotTest*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class AppScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val outputDir = File(System.getProperty("screenshotDir") ?: "build/screenshots")

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots") == "true")
        outputDir.mkdirs()
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Robolectric can reuse the application database across test sandboxes.
        // Each screenshot must start with exactly its own documented sample dataset.
        runBlocking(Dispatchers.IO) { FinanceDatabase.get(context).clearAllTables() }
        com.personal.financemanager.security.PrivacyPreferences.get(context).hideAmounts = false
        seedSampleData()
    }

    @Test
    fun lightTheme() = captureAllTabs(prefix = "light")

    /** The whole home feed in one tall frame, for reviewing every section at once. */
    @Test
    @Config(qualifiers = "w393dp-h3000dp-xxhdpi")
    fun homeFullLength() {
        compose.setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi()
                }
            }
        }
        repeat(20) {
            Thread.sleep(250)
            compose.waitForIdle()
        }
        save("light-0-home-full")
        clickLast("گزارش‌ها")
        settle(10)
        save("light-0-reports-full")
    }

    /** Review sheet and the goals tab: screens reached by a tap, not by the bottom bar. */
    @Test
    fun reviewSheetAndGoals() {
        compose.setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi()
                }
            }
        }
        settle(20)
        clickLast("دارایی")
        settle(8)
        clickLast("هدف‌ها", substring = true)
        settle(8)
        save("light-6-goals")
        clickLast("اقساط", substring = true)
        settle(8)
        save("light-8-installments")
        clickLast("تراکنش‌ها")
        settle(8)
        clickLast("رستوران برگ")
        settle(12)
        save("light-7-review-sheet")
    }

    /** The whole review sheet, including the split and tag editors near the bottom. */
    @Test
    @Config(qualifiers = "w393dp-h2400dp-xxhdpi")
    fun reviewSheetFullLength() {
        compose.setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi()
                }
            }
        }
        settle(20)
        clickLast("تراکنش‌ها")
        settle(8)
        clickLast("رستوران برگ")
        settle(12)
        save("light-10-review-sheet-full")
    }

    /** SMS centre: the three tabs (report, patterns, learning). */
    @Test
    @Config(qualifiers = "w393dp-h2000dp-xxhdpi")
    fun smsCentre() {
        compose.setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi()
                }
            }
        }
        settle(20)
        clickLast("تنظیمات")
        settle(8)
        clickLast("مرکز پیامک و آموزش")
        settle(12)
        save("light-11-sms-report")
        clickLast("الگوها")
        settle(8)
        save("light-12-sms-patterns")
        clickLast("یادگیری", substring = true)
        settle(8)
        save("light-13-sms-learning")
    }

    private fun settle(times: Int) = repeat(times) {
        Thread.sleep(250)
        compose.waitForIdle()
    }

    private fun clickLast(text: String, substring: Boolean = false) {
        val nodes = compose.onAllNodesWithText(text, substring = substring)
        nodes[nodes.fetchSemanticsNodes().lastIndex].performClick()
    }

    @Test
    fun darkTheme() {
        RuntimeEnvironment.setQualifiers("+night")
        captureAllTabs(prefix = "dark")
    }

    private fun captureAllTabs(prefix: String) {
        compose.setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi()
                }
            }
        }
        // Room flows emit on background threads; give them real time to land.
        repeat(20) {
            Thread.sleep(250)
            compose.waitForIdle()
        }
        save("$prefix-1-home")
        listOf("تراکنش‌ها" to "2-transactions", "گزارش‌ها" to "3-reports", "دارایی" to "4-wealth", "تنظیمات" to "5-settings")
            .forEach { (tab, name) ->
                compose.onAllNodesWithText(tab)[compose.onAllNodesWithText(tab).fetchSemanticsNodes().lastIndex]
                    .performClick()
                repeat(8) {
                    Thread.sleep(250)
                    compose.waitForIdle()
                }
                save("$prefix-$name")
            }
    }

    private fun save(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(File(outputDir, "$name.png").absolutePath)
    }

    private fun seedSampleData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = FinanceDatabase.get(context)
        val now = System.currentTimeMillis()
        val hour = 60L * 60L * 1000L
        var index = 0
        suspend fun tx(
            type: String,
            amount: Long,
            bank: String,
            merchant: String,
            category: String?,
            hoursAgo: Long,
            pending: Boolean = false,
            suggestion: String? = null,
            balance: Long? = null,
            account: String = "۱۲۳۴",
            tags: String? = null,
            splits: String? = null
        ) {
            val at = now - hoursAgo * hour
            index++
            db.transactionDao().insert(
                TransactionEntity(
                    id = "sample-$index", dedupeKey = "sample-$index", type = type,
                    amount = amount, amountUnit = "TOMAN", balanceAfter = balance, balanceUnit = balance?.let { "TOMAN" },
                    bankName = bank, accountHint = account, sender = "SAMPLE", rawSms = "",
                    transactionAt = at, receivedAt = at, category = category, subcategory = null,
                    note = null, status = if (pending) "PENDING" else "CONFIRMED", source = "SAMPLE",
                    confidence = 1.0, syncStatus = "LOCAL_ONLY", merchantName = merchant,
                    counterpartyHint = null, contextKind = null, contextAmount = null,
                    contextAmountUnit = null, feeAmount = null, suggestedCategory = suggestion,
                    suggestedReason = suggestion?.let { "بر اساس ۴ تأیید قبلی" },
                    suggestionConfidence = suggestion?.let { 0.92 },
                    createdAt = at, updatedAt = at, deletedAt = null, tags = tags, splits = splits
                )
            )
        }
        tx("EXPENSE", 850_000, "ملت", "رستوران برگ", null, 1, pending = true, suggestion = "خوراک", balance = 23_410_000)
        tx("EXPENSE", 240_000, "ملت", "فروشگاه افق کوروش", null, 5, pending = true, suggestion = "خرید روزمره")
        tx("EXPENSE", 1_320_000, "ملت", "قبض برق", null, 7, pending = true, suggestion = "قبوض")
        tx("INCOME", 45_000_000, "ملی", "حقوق مهر", "حقوق", 26, balance = 48_190_000, account = "۵۵۰۱")
        tx("EXPENSE", 210_000, "ملت", "اسنپ", "حمل‌ونقل", 30)
        tx("TRANSFER", 5_000_000, "مهر ایران", "انتقال به پس‌انداز", "انتقال به حساب خودم", 50, balance = 13_000_000, account = "۸۰۲۲")
        tx("EXPENSE", 15_000_000, "ملی", "اجاره", "خانه", 70)
        tx("EXPENSE", 2_880_000, "ملت", "سینما و کافه", "تفریح", 80)
        tx("EXPENSE", 4_910_000, "ملت", "هایپر استار", "خوراک", 90, tags = "خرید ماهانه", splits = "خانه|1200000")
        // Monthly bills with a stable cadence feed the "upcoming payments" section.
        listOf(27L, 57L, 87L).forEach { days -> tx("EXPENSE", 680_000, "ملت", "قبض گاز", "قبوض", days * 24) }
        listOf(23L, 53L, 83L).forEach { days -> tx("EXPENSE", 890_000, "ملت", "اینترنت", "قبوض", days * 24) }
        // An instalment plan (Snapp Pay) and a bank loan feed the instalments section.
        listOf(3L, 33L, 63L).forEach { days -> tx("EXPENSE", 932_000, "ملت", "اسنپ پی", "اقساط و بدهی", days * 24) }
        listOf(12L, 42L).forEach { days -> tx("EXPENSE", 524_100, "ملت", "قرارداد …7905", "اقساط و بدهی", days * 24) }
        val t = now
        db.budgetDao().upsert(BudgetEntity("خوراک", 8_000_000, true, t, t, null))
        db.budgetDao().upsert(BudgetEntity("تفریح", 3_000_000, true, t, t, null))
        db.wealthItemDao().upsert(WealthItemEntity("w1", "ASSET", "سپرده بلندمدت", "سپرده", 150_000_000, null, true, t, t, null))
        db.wealthItemDao().upsert(WealthItemEntity("w2", "ASSET", "طلا", "طلا", 280_000_000, null, true, t, t, null))
        db.wealthItemDao().upsert(WealthItemEntity("w3", "LIABILITY", "وام مسکن", "وام", 70_000_000, null, true, t, t, null))
        val day = 24L * hour
        db.financialGoalDao().upsert(FinancialGoalEntity("g1", "صندوق اضطراری", "پس‌انداز", 200_000_000, t + 150 * day, "HIGH", "ACTIVE", t - 200 * day, t, null))
        db.financialGoalDao().upsert(FinancialGoalEntity("g2", "خرید لپ‌تاپ", "خرید", 60_000_000, t + 60 * day, "MEDIUM", "ACTIVE", t - 90 * day, t, null))
        db.goalMovementDao().upsert(GoalMovementEntity("m1", "g1", 120_000_000, null, t - 30 * day, t - 30 * day, t - 30 * day, null))
        db.goalMovementDao().upsert(GoalMovementEntity("m2", "g2", 21_000_000, null, t - 10 * day, t - 10 * day, t - 10 * day, null))
    }
}
