package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class EditSafetyTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val busy = mutableStateOf(false)
    private val original = financialRow("review", at = 1_791_000_000_000).copy(category = null, status = "PENDING",
        suggestedCategory = "خوراک", suggestedReason = "نمونهٔ مصنوعی", suggestionConfidence = .92, splits = null)
    private var saves = 0
    private var accepts = 0
    private var deletes = 0
    private fun sheet(scale: Float = 1f, categoryKnown: Boolean = true) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                FinanceReviewSheet(if (categoryKnown) original else original.copy(suggestedCategory = null),
                    amountsVisible = false, snackbarHostState = remember { SnackbarHostState() }, onDismiss = {},
                    onAcceptSuggestion = { accepts++ }, onSave = { _, _, _, _, _ -> saves++; busy.value = true },
                    onDelete = { deletes++ }, busy = busy.value)
            }
        } }
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
    private fun capture(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onAllNodes(isRoot()).onLast().captureRoboImage(File(dir, "$name.png").absolutePath)
    }
    @Test fun busyReviewDisablesSaveSuggestionAndDeletion() {
        busy.value = true; sheet()
        node("review-accept-suggestion").performScrollTo().assertIsNotEnabled().performClick()
        node("review-save").performScrollTo().assertIsNotEnabled().assertHeightIsAtLeast(48.dp).performClick()
        node("review-request-delete").performScrollTo().assertIsNotEnabled().performClick()
        assertEquals(0, saves + accepts + deletes); capture("phase14-review-busy-light")
    }
    @Test fun successfulSaveDisablesFurtherMutationWhileOperationRuns() {
        sheet(); node("review-save").performScrollTo().assertIsEnabled().performClick()
        node("review-save").assertIsNotEnabled(); assertEquals(1, saves)
        node("review-request-delete").performScrollTo().assertIsNotEnabled(); assertEquals(0, deletes)
    }
    @Test fun blankCategoryDoesNotEnableSaveOrAdvertiseSuggestion() {
        sheet(categoryKnown = false)
        node("review-save").performScrollTo().assertIsNotEnabled().performClick()
        node("review-accept-suggestion").assertDoesNotExist(); assertEquals(0, saves + accepts)
    }
    @Test fun deletionConfirmationCannotSubmitWhileAnotherOperationIsBusy() {
        sheet(); node("review-request-delete").performScrollTo().performClick()
        node("review-confirm-delete").assertIsEnabled()
        compose.runOnIdle { busy.value = true }
        node("review-confirm-delete").assertIsNotEnabled().performClick()
        assertEquals(0, deletes); compose.onNodeWithText("انصراف").performClick()
        node("review-confirm-delete").assertDoesNotExist()
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun busySaveRemainsReadableInDarkNarrowLargeFontAndAmountsStayHidden() {
        RuntimeEnvironment.setQualifiers("+night"); busy.value = true; sheet(scale = 2f)
        node("review-save").performScrollTo().assertIsDisplayed().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("در حال انجام…").assertIsDisplayed()
        compose.onAllNodesWithText(MoneyFormatter.display(original.amount, original.amountUnit), substring = true).assertCountEquals(0)
        compose.onAllNodesWithContentDescription(MoneyFormatter.display(original.amount, original.amountUnit), substring = true).assertCountEquals(0)
        capture("phase14-review-busy-dark-320dp-font2")
    }
}
