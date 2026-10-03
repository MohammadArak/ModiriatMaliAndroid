package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.financialRow
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import org.junit.Assert.*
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class DisplayChoicesTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 3)
    private val now = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val rows = (0..7).map { i -> financialRow("display-$i", 850_000, now - i * 60_000)
        .copy(category = "خوراک", merchantName = "فروشگاه نمونه $i", status = if (i == 0) "PENDING" else "CONFIRMED",
            suggestedCategory = "خوراک", suggestionConfidence = .92, amountUnit = "RIAL", bankName = "ملت") }
    private fun content(scale: Float = 1f, body: @Composable () -> Unit) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) { body() }
            }
        } }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        val directory = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(directory,"$name.png").absolutePath)
    }
    private fun list(visible: Boolean = true, scale: Float = 1f, initialCompact: Boolean = true, confirm: () -> Unit = {}) {
        content(scale) {
            var compact by remember { mutableStateOf(initialCompact) }
            FinanceTransactionListScreen(rows, false, {}, visible, {}, {}, { confirm() }, {}, compact = compact,
                onCompactChange = { compact = it })
        }
    }
    private fun scrollToRow() = compose.onNodeWithTag("transaction-list", useUnmergedTree = true).performScrollToNode(hasTestTag("compact-transaction-display-0"))
    @Test fun compactLightPreservesExplicitConfirmationAndExistingRows() {
        var confirmations = 0; list(confirm = { confirmations++ }); scrollToRow()
        assertEquals(0, confirmations); capture("phase11-compact-light")
        compose.onNodeWithTag("transaction-confirm-display-0").performScrollTo().performClick()
        assertEquals(1, confirmations); assertEquals(8, rows.size)
    }
    @Test fun densityControlChangesOnlyThePresentation() {
        list(initialCompact = false)
        compose.onNodeWithTag("transaction-density-compact").performScrollTo().performClick()
        compose.onNodeWithTag("transaction-density-compact").assertIsSelected()
        scrollToRow(); capture("phase11-density-choice")
        compose.onNodeWithTag("transaction-density-detailed").performScrollTo().performClick()
        compose.onNodeWithTag("transaction-density-detailed").assertIsSelected()
    }
    @Test fun compactHiddenAmountsDoNotExposeMoneyInSemantics() {
        list(visible = false); scrollToRow()
        compose.onNodeWithTag("compact-amount-display-0", useUnmergedTree = true).assertTextEquals(MoneyFormatter.maskedToman())
        compose.onAllNodesWithText("۸۵,۰۰۰", substring = true, useUnmergedTree = true).assertCountEquals(0)
        capture("phase11-compact-hidden")
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun compactDarkNarrowLargeTextKeepsActionsReachable() {
        RuntimeEnvironment.setQualifiers("+night"); list(scale = 1.5f); scrollToRow()
        compose.onNodeWithTag("transaction-confirm-display-0").performScrollTo().assertIsDisplayed()
        capture("phase11-compact-dark-320dp-large-text")
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun largestAmountAtDoubleFontIsNeverEllipsized() {
        content(2f) { CompactTransactionRow(rows.first().copy(amount = Long.MAX_VALUE, amountUnit = "TOMAN"), true) }
        compose.onNodeWithTag("compact-amount-display-0", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>();action(results)
            assertTrue(results.isNotEmpty());assertFalse(results.any { it.hasVisualOverflow })
        }
        capture("phase11-compact-320dp-font2-long-amount")
    }
    private fun home(scale: Float = 1f, collapsed: Boolean = false) {
        content(scale) {
            var settings by remember { mutableStateOf(if (collapsed) FinanceDisplaySettings(false, setOf(HomeSection.ACCOUNTS)) else FinanceDisplaySettings()) }
            val snapshot = remember { FinanceAnalytics.build(rows, nowMillis = now) }
            FinanceHomeScreen(snapshot, rows, 1, {}, {}, {}, {}, {}, {}, GoalAnalytics.build(emptyList(),emptyList()),
                false, 0, null, 0, {}, true, {}, today = today, displaySettings = settings,
                onToggleSection = { settings = settings.toggle(it) })
        }
    }
    @Test fun collapsedAccountSectionRemainsExpandableAndReviewStaysVisible() {
        home(collapsed = true)
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-accounts"))
        compose.onNodeWithTag("home-account-total").assertDoesNotExist()
        capture("phase11-home-accounts-collapsed")
        compose.onNodeWithTag("home-section-toggle-accounts").performClick()
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-account-total"))
        compose.onNodeWithTag("home-account-total").assertExists()
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-review-banner"))
        compose.onNodeWithTag("home-review-banner").assertIsDisplayed()
    }
    @Test fun dashboardTogglesKeepIndependentState() {
        home()
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-accounts"))
        compose.onNodeWithTag("home-section-toggle-accounts").performClick()
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-recent"))
        compose.onNodeWithTag("home-section-toggle-recent").performClick()
        capture("phase11-home-sections-collapsed")
        compose.onNodeWithTag("home-section-toggle-recent").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"بخش جمع شده است"))
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-accounts"))
        compose.onNodeWithTag("home-section-toggle-accounts").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"بخش جمع شده است"))
        compose.onNodeWithTag("home-account-total").assertDoesNotExist()
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun collapsedDarkDoubleFontHasAccessibleStateAndTouchTarget() {
        RuntimeEnvironment.setQualifiers("+night");home(scale = 2f, collapsed = true)
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-accounts"))
        compose.onNodeWithTag("home-section-toggle-accounts").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"بخش جمع شده است"))
        compose.onNodeWithTag("home-section-toggle-accounts").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-section-toggle-recent"))
        compose.onNodeWithText("آخرین تراکنش‌ها", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>(); action(results)
                assertTrue(results.isNotEmpty())
                assertTrue(results.all { !it.hasVisualOverflow && it.lineCount <= 2 })
            }
        capture("phase11-home-collapsed-dark-320dp-font2")
    }
}
