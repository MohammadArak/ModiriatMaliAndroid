package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.TransactionEntity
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class AccessibleActionsTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val original = financialRow("action-1", 850_000, 1_791_000_000_000)
        .copy(category = "خوراک", merchantName = "فروشگاه نمونه", bankName = "ملت", status = "CONFIRMED", amountUnit = "RIAL")
    private var rows = mutableStateOf(listOf(original))
    private val deleted = mutableListOf<TransactionEntity>()
    private var opened = 0
    private var confirmed = 0
    private fun list(compact: Boolean = true, visible: Boolean = true, scale: Float = 1f, rtl: Boolean = true) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) {
                    FinanceTransactionListScreen(rows.value, false, {}, visible, {}, { opened++ }, { confirmed++ }, { deleted.add(it) }, compact = compact)
                }
            }
        } }
        compose.waitForIdle()
    }
    private fun actions() = compose.onNodeWithTag("transaction-actions-action-1", useUnmergedTree = true)
    private fun revealActions(): SemanticsNodeInteraction {
        compose.onNodeWithTag("transaction-list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("transaction-actions-action-1"))
        return actions().performScrollTo()
    }
    private fun menu() { revealActions().performClick() }
    private fun requestDelete() { menu(); compose.onNodeWithTag("transaction-request-delete-action-1").performClick() }
    private fun capture(name: String, dialog: Boolean = false) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        if (dialog) {
            compose.onNodeWithText("حذف این تراکنش؟").assertIsDisplayed()
            compose.onNode(isDialog()).assertIsDisplayed()
        }
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        (if (dialog) compose.onNode(isDialog()) else compose.onRoot()).captureRoboImage(File(dir, "$name.png").absolutePath)
    }
    private fun customAction(label: String) {
        val node = compose.onNodeWithTag("transaction-card-action-1", useUnmergedTree = true)
        val action = node.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
        compose.runOnIdle { assertTrue(action.action()) }
        compose.waitForIdle()
    }
    @Test fun menuDetailsWorksWithoutSwipeOrFinancialMutation() {
        list(compact = false); menu()
        compose.onNodeWithTag("transaction-details-action-1").performClick()
        assertEquals(1, opened); assertTrue(deleted.isEmpty()); assertEquals(0, confirmed)
        actions().assertHeightIsAtLeast(48.dp)
        capture("phase12-actions-detailed-light")
    }
    @Test fun cancellingMenuDeletionKeepsTheRowAndNeverCallsDelete() {
        list(); requestDelete(); assertTrue(deleted.isEmpty())
        capture("phase12-delete-confirmation", dialog = true)
        compose.onNodeWithTag("transaction-delete-cancel").performClick()
        actions().assertIsDisplayed(); assertTrue(deleted.isEmpty())
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test fun explicitConfirmationCallsDeleteExactlyOnce() {
        list(); requestDelete()
        val click = compose.onNodeWithTag("transaction-delete-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        // Two queued invocations of the same handler cannot delete twice before recomposition.
        compose.runOnIdle { click(); click() }
        assertEquals(listOf(original), deleted); compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test fun accessibilityActionsAreExplicitAndConfirmOnlyEligibleSuggestions() {
        rows.value = listOf(original.copy(status = "PENDING", suggestedCategory = "خوراک", suggestionConfidence = .92))
        list(); revealActions(); customAction("جزئیات و ویرایش تراکنش")
        assertEquals(1, opened); assertEquals(0, confirmed)
        customAction("تأیید پیشنهاد تراکنش"); assertEquals(1, confirmed); assertTrue(deleted.isEmpty())
        compose.runOnIdle { rows.value = listOf(original) }
        val available = compose.onNodeWithTag("transaction-card-action-1", useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertFalse(available.contains("تأیید پیشنهاد تراکنش"))
    }
    @Test fun accessibilityDeleteStillRequiresDialogConfirmation() {
        list(); revealActions(); customAction("درخواست حذف تراکنش")
        compose.onNodeWithTag("transaction-delete-confirm").assertIsDisplayed(); assertTrue(deleted.isEmpty())
        compose.onNodeWithTag("transaction-delete-confirm").performClick(); assertEquals(listOf(original), deleted)
    }
    @Test fun changedRowRequiresReviewBeforeASecondExplicitConfirmation() {
        list(); requestDelete()
        val changed = original.copy(amount = 970_000, updatedAt = original.updatedAt + 1)
        compose.runOnIdle { rows.value = listOf(changed) }
        compose.onNodeWithText("تأیید اطلاعات جدید").assertIsDisplayed()
        compose.onNodeWithTag("transaction-delete-confirm").performClick(); assertTrue(deleted.isEmpty())
        compose.onNodeWithTag("transaction-delete-confirm").performClick(); assertEquals(listOf(changed), deleted)
    }
    @Test fun removedRowClosesAndClearsTheDeletionRequest() {
        list(); requestDelete(); compose.runOnIdle { rows.value = emptyList() }
        compose.onAllNodes(isDialog()).assertCountEquals(0); assertTrue(deleted.isEmpty())
        compose.runOnIdle { rows.value = listOf(original) }
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowDarkDoubleFontKeepsHiddenAmountsAndDialogActionsAccessible() {
        RuntimeEnvironment.setQualifiers("+night"); list(visible = false, scale = 2f)
        val label = compose.onNodeWithText("خروجی · تومان", useUnmergedTree = true).performScrollTo()
        // Settle scrolling and layout before inspecting glyph lines; a two-line word wrap is valid.
        capture("phase12-actions-dark-320dp-font2")
        label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>(); action(results)
            val title = results.filter { it.layoutInput.text.text == "خروجی · تومان" }
            assertTrue("Title layout missing: ${results.map { it.layoutInput.text.text }}", title.isNotEmpty())
            assertTrue("Unreadable title: ${title.map { "lines=${it.lineCount}, overflow=${it.hasVisualOverflow}, size=${it.size}" }}",
                title.all { it.lineCount <= 2 && !it.hasVisualOverflow &&
                    it.layoutInput.text.text.substring(0, it.getLineEnd(0)).contains("خروجی") })
        }
        revealActions().assertIsDisplayed(); capture("phase12-actions-dark-320dp-font2")
        requestDelete(); compose.onNodeWithTag("transaction-delete-amount").assertTextEquals(MoneyFormatter.maskedToman())
        compose.onAllNodesWithText("۸۵,۰۰۰", substring = true, useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("transaction-delete-confirm").assertIsDisplayed()
        compose.onNodeWithTag("transaction-delete-cancel").assertIsDisplayed()
        capture("phase12-delete-hidden-dark-320dp-font2", dialog = true)
    }
    @Test fun rightwardSwipeInRtlRequestsDeletionAndCancellationRestoresTheCard() {
        list(); revealActions()
        compose.onNodeWithTag("transaction-card-action-1").performTouchInput { swipeRight() }
        compose.onNodeWithTag("transaction-delete-cancel").assertIsDisplayed(); assertTrue(deleted.isEmpty())
        compose.onNodeWithTag("transaction-delete-cancel").performClick(); actions().assertIsDisplayed()
    }
    @Test fun leftwardSwipeInLtrRequiresTheSameExplicitConfirmation() {
        list(rtl = false); revealActions()
        compose.onNodeWithTag("transaction-card-action-1").performTouchInput { swipeLeft() }
        assertTrue(deleted.isEmpty()); compose.onNodeWithTag("transaction-delete-confirm").performClick()
        assertEquals(listOf(original), deleted)
    }
}
