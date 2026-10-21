package com.personal.financemanager.ui

import android.app.Application
import java.io.File
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.WealthItemEntity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class FinanceUiRegressionTest {
    @get:Rule val compose = createComposeRule()

    @Before fun isolateSampleData() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        runBlocking(Dispatchers.IO) { FinanceDatabase.get(context).clearAllTables() }
        com.personal.financemanager.security.PrivacyPreferences.get(context).hideAmounts = false
    }

    @Test fun transactionScrollSurvivesTabChangesAndStateRestoration() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { repeat(60) { FinanceDatabase.get(app).transactionDao().insert(row(it)) } }
        lateinit var vm: FinanceViewModel
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            TestTheme {
                vm = androidx.lifecycle.viewmodel.compose.viewModel()
                FinanceManagerAppUi(vm)
            }
        }
        compose.waitUntil(10_000) {
            compose.waitForIdle()
            vm.transactions.value.count { it.id.startsWith("scroll-") } == 60
        }
        clickLast("تراکنش‌ها")
        verticalList().performScrollToIndex(30)
        val before = scrollPosition()
        assertTrue(before > 10f)
        clickLast("گزارش‌ها")
        clickLast("تراکنش‌ها")
        assertEquals(before, scrollPosition(), 0.01f)
        restoration.emulateSavedInstanceStateRestore()
        assertEquals(before, scrollPosition(), 0.01f)
        capture("audit-transactions-scroll-restored")
    }

    @Test fun searchSurvivesLeavingTheTransactionsTab() {
        compose.setContent { TestTheme { FinanceManagerAppUi() } }
        clickLast("تراکنش‌ها")
        compose.onNode(hasSetTextAction()).performTextInput("آزمایش جست‌وجو")
        clickLast("تنظیمات")
        clickLast("تراکنش‌ها")
        compose.onNode(hasSetTextAction()).assertTextContains("آزمایش جست‌وجو")
    }

    @Test fun tagRequestClearsAnIncompatibleExistingTypeFilter() {
        val request = mutableStateOf<String?>(null)
        compose.setContent {
            TestTheme {
                FinanceTransactionListScreen(
                    rows = listOf(row(1).copy(tags = "سفر")), reviewOnly = false,
                    onReviewModeChange = {}, amountsVisible = true, onAmountsVisibilityChange = {},
                    onClick = {}, onQuickConfirm = {}, onDelete = {}, requestedQuery = request.value,
                    onQueryRequestHandled = { request.value = null }
                )
            }
        }
        compose.onNodeWithText("درآمد", useUnmergedTree = true).performClick()
        compose.runOnIdle { request.value = "#سفر" }
        compose.onNodeWithText("فروشگاه 1").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-xxhdpi")
    fun wealthEditorActionsAreReachableOnShortScreens() {
        compose.setContent { TestTheme { WealthEditorSheet("ASSET", null, {}, { _, _, _, _, _, _, _ -> }) } }
        compose.onNodeWithText("ثبت مورد").performScrollTo().assertIsDisplayed()
        capture("audit-wealth-editor-short")
        compose.onNodeWithText("انصراف").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp-xxhdpi")
    fun goalEditorActionsAreReachableOnShortScreens() {
        compose.setContent { TestTheme { GoalEditorSheet(null, 0L, {}, { _, _, _, _, _, _ -> }) } }
        compose.onNodeWithText("ساخت هدف").performScrollTo().assertIsDisplayed()
        capture("audit-goal-editor-short")
        compose.onNodeWithText("انصراف").performScrollTo().assertIsDisplayed()
    }

    @Test fun restoredEditorKeepsTheExistingRecordAndUnsavedTitle() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val now = System.currentTimeMillis()
        runBlocking {
            FinanceDatabase.get(app).wealthItemDao().upsert(
                WealthItemEntity("edit-me", "ASSET", "دارایی آزمایشی", "طلا", 10_000_000L, null, true, now, now, null)
            )
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent { TestTheme { FinanceManagerAppUi() } }
        clickLast("دارایی")
        compose.onNodeWithText("دارایی و بدهی", substring = true).performClick()
        verticalList().performScrollToNode(hasContentDescription("ویرایش دارایی آزمایشی"))
        compose.onNodeWithContentDescription("ویرایش دارایی آزمایشی").performClick()
        compose.onNode(hasText("عنوان دارایی") and hasSetTextAction()).performTextReplacement("ویرایش ذخیره‌نشده")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("ویرایش مورد مالی").assertIsDisplayed()
        compose.onNode(hasText("عنوان دارایی") and hasSetTextAction()).assertTextContains("ویرایش ذخیره‌نشده")
    }

    @Test fun changedPrivacyPreferenceImmediatelyHidesAmounts() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val privacy = com.personal.financemanager.security.PrivacyPreferences.get(app)
        privacy.hideAmounts = false
        compose.setContent { TestTheme { FinanceManagerAppUi() } }
        compose.runOnIdle { privacy.hideAmounts = true }
        compose.onNodeWithContentDescription("نمایش مبلغ‌ها").assertExists()
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-night-xxhdpi")
    fun databaseRecoveryScreenInDarkTheme() {
        compose.setContent {
            TestTheme {
                FinanceDatabaseGate(openDatabase = { error("unavailable key") }) {
                    androidx.compose.material3.Text("اطلاعات آماده است")
                }
            }
        }
        compose.onNodeWithText("اطلاعات مالی باز نشد").assertIsDisplayed()
        compose.onNodeWithText("تلاش دوباره").assertIsDisplayed()
        compose.onNodeWithText("اطلاعات آماده است").assertDoesNotExist()
        capture("audit-database-recovery-dark")
    }

    @Test fun databaseFailureShowsRecoveryAndCanRetryWithoutOpeningTheApp() {
        var attempts = 0
        compose.setContent {
            TestTheme {
                FinanceDatabaseGate(openDatabase = {
                    attempts++
                    if (attempts == 1) error("unavailable key")
                }) { androidx.compose.material3.Text("اطلاعات آماده است") }
            }
        }
        compose.onNodeWithText("اطلاعات مالی باز نشد").assertIsDisplayed()
        capture("audit-database-recovery")
        compose.onNodeWithText("اطلاعات آماده است").assertDoesNotExist()
        compose.onNodeWithText("تلاش دوباره").performClick()
        compose.onNodeWithText("اطلاعات آماده است").assertIsDisplayed()
        assertEquals(2, attempts)
    }

    private fun capture(name: String) {
        if (System.getProperty("screenshots") != "true") return
        val directory = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(directory, "$name.png").absolutePath)
    }

    private fun clickLast(text: String) {
        val nodes = compose.onAllNodesWithText(text)
        nodes[nodes.fetchSemanticsNodes().lastIndex].performClick()
    }

    private fun verticalList() = compose.onAllNodes(
        hasScrollToIndexAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    )[0]

    private fun scrollPosition(): Float = verticalList().fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange].value()

    @Composable private fun TestTheme(content: @Composable () -> Unit) {
        FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
        }
    }

    private fun row(index: Int): TransactionEntity {
        val now = System.currentTimeMillis() - index * 1000L
        return TransactionEntity(
            id = "scroll-$index", dedupeKey = "scroll-$index", type = "EXPENSE", amount = 100_000L,
            amountUnit = "TOMAN", balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = null,
            sender = "sample", rawSms = "", transactionAt = now, receivedAt = now, category = "خوراک",
            subcategory = null, note = null, status = "CONFIRMED", source = "SAMPLE", confidence = 1.0,
            syncStatus = "SYNCED", merchantName = "فروشگاه $index", counterpartyHint = null, contextKind = null,
            contextAmount = null, contextAmountUnit = null, feeAmount = null, suggestedCategory = null,
            suggestedReason = null, suggestionConfidence = null, createdAt = now, updatedAt = now, deletedAt = null
        )
    }
}
