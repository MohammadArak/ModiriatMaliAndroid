package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.*
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class BudgetUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: FinanceDatabase
    private val budget = BudgetEntity("خوراک", 100000, true, 10, 20, null)
    private val snackbar = SnackbarHostState()
    private var undoReceipt: BudgetUndoReceipt? = null
    private var expectedInput: BudgetEntity? = null
    private var deletes = 0
    private var rejectDelete = false
    private var rejectUndo = false
    private var createReceipt = false
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java).build()
    }
    @After fun cleanup() { db.close() }

    private fun screen() {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Scaffold(snackbarHost = { SnackbarHost(snackbar) }) {
                    Surface(Modifier.fillMaxSize()) {
                        FinanceAnalyticsScreen(
                            snapshot = FinanceAnalytics.build(emptyList(), listOf(budget), nowMillis = 1791064800000),
                            transactions = emptyList(), budgets = listOf(budget), amountsVisible = true,
                            onAmountsVisibilityChange = {}, snackbarHostState = snackbar, onOpenTransaction = {},
                            onSetBudget = { _, limit, expected, done ->
                                expectedInput = expected
                                done(BudgetUndoReceipt(db, if (createReceipt) null else budget, budget.copy(monthlyLimitToman = limit, updatedAt = 21)))
                            },
                            onToggleBudget = { expected, enabled, done ->
                                expectedInput = expected
                                done(BudgetUndoReceipt(db, budget, budget.copy(enabled = enabled, updatedAt = 21)))
                            },
                            onDeleteBudget = { expected, done ->
                                expectedInput = expected; deletes++
                                done(if (rejectDelete) null else BudgetUndoReceipt(db, budget, budget.copy(updatedAt = 21, deletedAt = 21)))
                            },
                            onRestoreBudget = { receipt, done -> undoReceipt = receipt; done(!rejectUndo) }
                        )
                    }
                }
            }
        } }
        compose.onNodeWithText("بودجه", useUnmergedTree = false).performClick()
        compose.onNodeWithTag("reports-list").performScrollToNode(hasContentDescription("ویرایش بودجه"))
        compose.waitForIdle()
    }
    private fun undo() {
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.actionLabel == "بازگردانی" }
        compose.runOnIdle { snackbar.currentSnackbarData!!.performAction() }
        compose.waitForIdle()
    }
    @Test(timeout = 30000) fun toggleUndoPassesCommittedReceiptAndCurrentSnapshot() {
        screen(); compose.onNode(isToggleable()).performClick(); undo()
        assertEquals(budget, expectedInput); assertEquals(budget, undoReceipt?.before); assertFalse(requireNotNull(undoReceipt).after.enabled)
    }
    @Test(timeout = 30000) fun refusedUndoExplainsThatBudgetChanged() {
        rejectUndo = true; screen(); compose.onNode(isToggleable()).performClick(); undo()
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.message == "بودجه تغییر کرده؛ بازگردانی انجام نشد." }
        compose.onNodeWithText("بودجه تغییر کرده؛ بازگردانی انجام نشد.").assertIsDisplayed()
        val dir = File(System.getProperty("screenshotDir")); dir.mkdirs()
        compose.onRoot().captureRoboImage(File(dir, "phase24-budget-undo-changed.png").absolutePath)
    }
    @Test(timeout = 30000) fun staleDeleteDoesNotAnnounceDeletionOrOfferUndo() {
        rejectDelete = true; screen(); compose.onNodeWithContentDescription("حذف بودجه").performClick()
        compose.onNodeWithText("حذف", useUnmergedTree = false).performClick()
        compose.waitUntil(5000) { snackbar.currentSnackbarData != null }
        assertEquals(budget, expectedInput); assertEquals(1, deletes)
        assertEquals("بودجه تغییر کرده؛ حذف انجام نشد.", snackbar.currentSnackbarData!!.visuals.message)
        assertNull(snackbar.currentSnackbarData!!.visuals.actionLabel); assertNull(undoReceipt)
    }
    @Test(timeout = 30000) fun creationUndoUsesReceiptInsteadOfOrdinaryDeletion() {
        createReceipt = true; screen(); compose.onNodeWithContentDescription("ویرایش بودجه").performClick()
        compose.onNodeWithText("ذخیره بودجه").performClick(); undo()
        assertEquals(budget, expectedInput); assertNull(requireNotNull(undoReceipt).before); assertEquals(0, deletes)
    }
}

