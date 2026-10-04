package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.financialRow
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Production home and reports, with synthetic immutable records and real scope interactions. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class HomeAndReportsTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 3)
    private val now = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun rows(): List<TransactionEntity> = listOf(
        financialRow("synthetic-income", 18_000_000, now - 2_000).copy(type = "INCOME", category = "حقوق", balanceAfter = 28_000_000),
        financialRow("synthetic-expense", 1_200_000, now - 1_000).copy(category = "خوراک", balanceAfter = 26_800_000),
        financialRow("synthetic-pending", 800_000, now).copy(category = null, status = "PENDING", balanceAfter = 26_000_000)
    )

    private fun content(scale: Float, body: @Composable () -> Unit) {
        compose.setContent { FinanceManagerTheme {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, scale)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { body() }
            }
        } }
        compose.waitForIdle()
    }

    private fun home(scale: Float = 1f, visible: Boolean = true, rows: List<TransactionEntity> = rows()) {
        content(scale) {
            var selection by remember { mutableStateOf(FinanceReportScope.ALL_RECORDED) }
            val snapshot = remember(selection) { FinanceAnalytics.build(rows, nowMillis = now, reportScope = selection) }
            FinanceHomeScreen(snapshot, rows, rows.count { it.status == "PENDING" }, {}, {}, {}, {}, {}, {},
                GoalAnalytics.build(emptyList(), emptyList()), false, 0, null, 0, {}, visible, {},
                onReportScopeChange = { selection = it }, today = today)
        }
    }

    private fun reports(scale: Float = 1f, visible: Boolean = true) {
        val rows = rows()
        content(scale) {
            var selection by remember { mutableStateOf(FinanceReportScope.ALL_RECORDED) }
            val snapshot = remember(selection) { FinanceAnalytics.build(rows, nowMillis = now, reportScope = selection) }
            FinanceAnalyticsScreen(snapshot, rows.filter(selection::includes), emptyList(), visible, {},
                remember { SnackbarHostState() }, {}, { _, _, _, _ -> }, { _, _, _ -> }, { _, _ -> }, { _, _ -> },
                onReportScopeChange = { selection = it })
        }
    }

    private fun scroll(list: String, target: String) {
        compose.onNodeWithTag(list).performScrollToNode(hasTestTag(target))
        compose.waitForIdle()
    }
    private fun assertFits(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            action(results)
            assertFalse("Monetary text must not lose digits: " + results.joinToString { result ->
                "widthOverflow=${result.didOverflowWidth}, heightOverflow=${result.didOverflowHeight}, " +
                    "size=${result.size}, paragraph=${result.multiParagraph.width}x${result.multiParagraph.height}, " +
                    "lines=${result.lineCount}, constraints=${result.layoutInput.constraints}"
            }, results.any { it.hasVisualOverflow })
        }
    }
    private fun capture(name: String) {
        val directory = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(directory, "$name.png").absolutePath)
    }

    @Test fun homeLight() { home(); assertFits("home-net-amount"); capture("phase8-home-light") }
    @Test fun homeDark() { RuntimeEnvironment.setQualifiers("+night"); home(); capture("phase8-home-dark") }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowLargeText() { home(1.5f); assertFits("home-net-amount"); capture("phase8-home-320dp-large-text") }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowDoubleText() { home(2f); assertFits("home-net-amount"); capture("phase8-home-320dp-font2") }
    @Test fun hiddenHomeAmounts() {
        home(visible = false)
        compose.onNodeWithTag("home-net-amount").assertTextEquals(MoneyFormatter.maskedToman())
        compose.onNodeWithTag("home-daily-estimate").assertTextEquals(MoneyFormatter.maskedToman())
        capture("phase8-home-hidden")
        scroll("home-list", "home-account-total")
        compose.onNodeWithTag("home-account-total").assertTextEquals("جمع مانده‌های ثبت‌شده · " + MoneyFormatter.maskedToman())
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun accountsWithDoubleText() {
        home(2f); scroll("home-list", "home-account-total"); assertFits("home-account-total")
        capture("phase8-accounts-320dp-font2")
    }
    @Test fun homeScopeChangesFlowsAndKeepsAccountBalance() {
        home(); scroll("home-list", "report-scope-CONFIRMED_ONLY")
        compose.onNodeWithTag("report-scope-CONFIRMED_ONLY").performClick().assertIsSelected()
        scroll("home-list", "home-net-amount")
        compose.onNodeWithTag("home-net-amount").assertTextEquals(MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS,
            MoneyFormatter.fullToman(16_800_000).removeSuffix(" تومان")) + " تومان")
        capture("phase8-home-confirmed")
        scroll("home-list", "home-account-total")
        compose.onNodeWithTag("home-account-total").assertTextEquals("جمع مانده‌های ثبت‌شده · " + MoneyFormatter.fullToman(26_000_000))
        scroll("home-list", "report-scope-ALL_RECORDED")
        compose.onNodeWithTag("report-scope-ALL_RECORDED").performClick().assertIsSelected()
        scroll("home-list", "home-net-amount")
        compose.onNodeWithTag("home-net-amount").assertTextEquals(MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS,
            MoneyFormatter.fullToman(16_000_000).removeSuffix(" تومان")) + " تومان")
    }
    @Test fun noIncomeDoesNotInventDailyBudget() {
        home(rows = rows().filter { it.type != "INCOME" })
        compose.onNodeWithTag("home-daily-estimate").assertTextEquals("درآمد ثبت‌شده برای این برآورد کافی نیست")
        capture("phase8-home-no-income")
    }
    @Test fun reportsLight() {
        reports(); scroll("reports-list", "report-current-expense")
        compose.onNodeWithTag("report-current-expense").assertTextEquals(MoneyFormatter.fullToman(2_000_000))
        capture("phase8-reports-light")
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun reportsDarkLargeText() {
        RuntimeEnvironment.setQualifiers("+night"); reports(1.5f)
        scroll("reports-list", "report-current-expense")
        capture("phase8-reports-dark-320dp-large-text")
        assertFits("report-current-expense")
    }
    @Test fun reportsHidden() {
        reports(visible = false); scroll("reports-list", "report-current-expense")
        compose.onNodeWithTag("report-current-expense").assertTextEquals(MoneyFormatter.maskedToman())
        capture("phase8-reports-hidden")
    }
    @Test fun reportsScopeChangesExpense() {
        reports(); compose.onNodeWithTag("report-scope-CONFIRMED_ONLY").performClick().assertIsSelected()
        scroll("reports-list", "report-current-expense")
        compose.onNodeWithTag("report-current-expense").assertTextEquals(MoneyFormatter.fullToman(1_200_000))
        capture("phase8-reports-confirmed")
    }
}
