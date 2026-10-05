package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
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
class WealthUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: FinanceDatabase
    private val item = WealthItemEntity("synthetic", "ASSET", "نمونه", "سایر", 100000, null, true, 10, 20, null)
    private val snackbar = SnackbarHostState()
    private var expectedInput: WealthItemEntity? = null
    private var undoReceipt: WealthUndoReceipt? = null
    private var savedReceipt: WealthUndoReceipt? = null
    private var rejectSave = false
    private var rejectDelete = false
    private var rejectUndo = false
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java).build() }
    @After fun cleanup() { db.close() }
    private fun screen() {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                FinanceWealthScreen(
                    snapshot = FinanceAnalytics.build(emptyList(), wealthItems = listOf(item), nowMillis = 1791064800000),
                    wealthItems = listOf(item), goalPortfolio = GoalAnalytics.build(emptyList(), emptyList()), goalMovements = emptyList(),
                    amountsVisible = true, onAmountsVisibilityChange = {}, snackbarHostState = snackbar,
                    onSaveItem = { expected, kind, title, category, amount, note, include, done ->
                        expectedInput = expected
                        savedReceipt = if (rejectSave) null else WealthUndoReceipt(db, expected, item.copy(kind = kind, title = title, category = category,
                            amountToman = amount, note = note, includeInNetWorth = include, updatedAt = 21))
                        done(savedReceipt)
                    },
                    onDeleteItem = { expected, done ->
                        expectedInput = expected
                        savedReceipt = if (rejectDelete) null else WealthUndoReceipt(db, expected, item.copy(updatedAt = 21, deletedAt = 21))
                        done(savedReceipt)
                    },
                    onRestoreItem = { receipt, done -> undoReceipt = receipt; done(!rejectUndo) },
                    onSaveGoal = { _, _, _, _, _, _, _ -> }, onDeleteGoal = { _, _ -> }, onRestoreDeletedGoal = { _, _ -> },
                    onRestoreGoalSnapshot = {}, onSetGoalStatus = { _, _, _ -> }, onGoalMovement = { _, _, _, _ -> },
                    onDeleteGoalMovement = { _, _ -> }, onRestoreGoalMovement = {}, requestedSection = WealthScreenSection.ITEMS
                )
            }
        } }
        compose.waitForIdle()
        compose.onNodeWithTag("wealth-list").performScrollToNode(hasContentDescription("ویرایش نمونه"))
    }
    private fun editSave() {
        compose.onNodeWithContentDescription("ویرایش نمونه").performClick()
        compose.onNodeWithText("ذخیره تغییرات").performScrollTo().performClick()
        compose.waitForIdle()
    }
    private fun delete() {
        compose.onNodeWithContentDescription("حذف نمونه").performClick()
        compose.onNodeWithText("حذف", useUnmergedTree = false).performClick()
        compose.waitForIdle()
    }
    private fun undo() {
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.actionLabel == "بازگردانی" }
        compose.runOnIdle { snackbar.currentSnackbarData!!.performAction() }
        compose.waitForIdle()
    }
    @Test(timeout = 30000) fun editUsesCurrentSnapshotAndUndoUsesTheSameCommittedReceipt() {
        screen(); editSave(); undo()
        assertEquals(item, expectedInput); assertSame(savedReceipt, undoReceipt); assertEquals(item, undoReceipt?.before)
    }
    @Test(timeout = 30000) fun refusedUndoShowsChangedMessageWithoutOverwritingTheScreen() {
        rejectUndo = true; screen(); delete(); undo()
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.message == "مورد مالی تغییر کرده؛ بازگردانی انجام نشد." }
        compose.onNodeWithText("مورد مالی تغییر کرده؛ بازگردانی انجام نشد.").assertIsDisplayed()
        val dir = File(System.getProperty("screenshotDir")); dir.mkdirs()
        compose.onRoot().captureRoboImage(File(dir, "phase25-wealth-undo-changed.png").absolutePath)
    }
    @Test(timeout = 30000) fun staleDeleteDoesNotAnnounceSuccessOrOfferUndo() {
        rejectDelete = true; screen(); delete()
        compose.waitUntil(5000) { snackbar.currentSnackbarData != null }
        assertEquals(item, expectedInput); assertEquals("مورد مالی تغییر کرده؛ حذف انجام نشد.", snackbar.currentSnackbarData!!.visuals.message)
        assertNull(snackbar.currentSnackbarData!!.visuals.actionLabel); assertNull(undoReceipt)
    }
    @Test(timeout = 30000) fun refusedSaveKeepsFormOpenAndDisplaysInlineFailure() {
        rejectSave = true; screen(); editSave()
        compose.onNodeWithText("ذخیره انجام نشد؛ اطلاعات یا آخرین تغییر این مورد را بررسی کن.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("ذخیره تغییرات").assertExists(); assertEquals(item, expectedInput)
        assertNull(savedReceipt); assertNull(snackbar.currentSnackbarData); assertNull(undoReceipt)
    }
}
