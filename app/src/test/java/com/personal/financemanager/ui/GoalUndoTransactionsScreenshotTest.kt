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
class GoalUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: FinanceDatabase
    private val goal = FinancialGoalEntity("synthetic-goal", "هدف نمونه", "سایر", 1000000, null, "MEDIUM", "ACTIVE", 10, 20, null)
    private val child = GoalMovementEntity("synthetic-child", goal.id, 100000, "مصنوعی", 10, 10, 20, null)
    private val snackbar = SnackbarHostState()
    private var expectedGoal: FinancialGoalEntity? = null
    private var expectedChild: GoalMovementEntity? = null
    private var receipt: GoalUndoReceipt? = null
    private var restoredReceipt: GoalUndoReceipt? = null
    private var rejectSave = false
    private var rejectDelete = false
    private var rejectStatus = false
    private var rejectMovement = false
    private var rejectUndo = false
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java).build() }
    @After fun cleanup() { db.close() }
    private fun issued(before: FinancialGoalEntity?, after: FinancialGoalEntity): GoalUndoReceipt =
        GoalUndoReceipt(db, before, after, listOf(child), listOf(child)).also { receipt = it }
    private fun screen() {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                FinanceWealthScreen(
                    snapshot = FinanceAnalytics.build(emptyList(), nowMillis = 1791064800000),
                    wealthItems = emptyList(), goalPortfolio = GoalAnalytics.build(listOf(goal), listOf(child)), goalMovements = listOf(child),
                    amountsVisible = true, onAmountsVisibilityChange = {}, snackbarHostState = snackbar,
                    onSaveItem = { _, _, _, _, _, _, _, _ -> }, onDeleteItem = { _, _ -> }, onRestoreItem = { _, _ -> },
                    onSaveGoal = { expected, title, category, target, date, priority, done ->
                        expectedGoal = expected
                        done(if (rejectSave) null else issued(expected, goal.copy(title = title, category = category,
                            targetAmountToman = target, targetDateAt = date, priority = priority, updatedAt = 21)))
                    },
                    onDeleteGoal = { expected, done ->
                        expectedGoal = expected
                        done(if (rejectDelete) null else issued(expected, goal.copy(updatedAt = 21, deletedAt = 21)))
                    },
                    onRestoreGoal = { saved, done -> restoredReceipt = saved; done(!rejectUndo) },
                    onSetGoalStatus = { expected, status, done ->
                        expectedGoal = expected
                        done(if (rejectStatus) null else issued(expected, goal.copy(status = status, updatedAt = 21)))
                    },
                    onGoalMovement = { expected, _, _, done ->
                        expectedGoal = expected
                        done(if (rejectMovement) null else issued(expected, goal.copy(updatedAt = 21)))
                    },
                    onDeleteGoalMovement = { expected, done ->
                        expectedChild = expected
                        done(if (rejectDelete) null else issued(goal, goal.copy(updatedAt = 21)))
                    },
                    requestedSection = WealthScreenSection.GOALS
                )
            }
        } }
        compose.waitForIdle()
    }
    private fun listClick(text: String) {
        compose.onNodeWithTag("wealth-list").performScrollToNode(hasText(text))
        compose.onNodeWithText(text).performClick(); compose.waitForIdle()
    }
    private fun details() { listClick("جزئیات و گردش") }
    private fun detailsClick(text: String) {
        compose.onNodeWithTag("goal-details-list").performScrollToNode(hasText(text))
        compose.onNodeWithText(text).performClick(); compose.waitForIdle()
    }
    private fun deleteGoal() { details(); detailsClick(" حذف هدف"); compose.onNodeWithText("حذف").performClick(); compose.waitForIdle() }
    private fun undo() {
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.actionLabel == "بازگردانی" }
        compose.runOnIdle { snackbar.currentSnackbarData!!.performAction() }; compose.waitForIdle()
    }
    private fun deposit() {
        listClick(" واریز")
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("100000")
        compose.onNodeWithText(" ثبت واریز").performScrollTo().performClick(); compose.waitForIdle()
    }
    @Test(timeout = 30000) fun creationUsesCommittedReceiptInsteadOfOrdinaryGoalDeletion() {
        screen(); listClick(" هدف جدید")
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("هدف تازه")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("200000")
        compose.onNodeWithText("ساخت هدف").performScrollTo().performClick(); undo()
        assertNull(expectedGoal); assertNotNull(receipt); assertSame(receipt, restoredReceipt); assertNull(receipt?.before)
    }
    @Test(timeout = 30000) fun refusedEditorSaveKeepsFormOpenAndShowsFailure() {
        rejectSave = true; screen(); details(); detailsClick(" ویرایش")
        compose.onNodeWithText("ذخیره تغییرات").performScrollTo().performClick(); compose.waitForIdle()
        compose.onNodeWithText("ذخیره انجام نشد؛ اطلاعات یا آخرین تغییر هدف را بررسی کن.").performScrollTo().assertIsDisplayed()
        assertEquals(goal, expectedGoal); assertNull(receipt); assertNull(snackbar.currentSnackbarData)
        compose.onNodeWithText("ذخیره تغییرات").assertExists()
    }
    @Test(timeout = 30000) fun staleGoalDeleteDoesNotOfferUndoOrAnnounceSuccess() {
        rejectDelete = true; screen(); deleteGoal()
        compose.waitUntil(5000) { snackbar.currentSnackbarData != null }
        assertEquals(goal, expectedGoal); assertEquals("هدف تغییر کرده؛ حذف انجام نشد.", snackbar.currentSnackbarData!!.visuals.message)
        assertNull(snackbar.currentSnackbarData!!.visuals.actionLabel); assertNull(receipt)
        compose.onNodeWithTag("goal-details-list").assertExists()
    }
    @Test(timeout = 30000) fun refusedAggregateUndoShowsReadableChangedMessage() {
        rejectUndo = true; screen(); deleteGoal(); undo()
        compose.waitUntil(5000) { snackbar.currentSnackbarData?.visuals?.message == "هدف یا گردش‌های آن تغییر کرده؛ بازگردانی انجام نشد." }
        compose.onNodeWithText("هدف یا گردش‌های آن تغییر کرده؛ بازگردانی انجام نشد.").assertIsDisplayed()
        val dir = File(System.getProperty("screenshotDir")); dir.mkdirs()
        compose.onRoot().captureRoboImage(File(dir, "phase26-goal-undo-changed.png").absolutePath)
        assertSame(receipt, restoredReceipt)
    }
    @Test(timeout = 30000) fun depositPassesCurrentGoalAndUndoesWithSameReceipt() {
        screen(); deposit(); undo(); assertEquals(goal, expectedGoal); assertSame(receipt, restoredReceipt)
    }
    @Test(timeout = 30000) fun refusedMovementSaveKeepsFormAndInlineError() {
        rejectMovement = true; screen(); deposit()
        compose.onNodeWithText("ثبت انجام نشد؛ مانده یا آخرین تغییر هدف را بررسی کن.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(" ثبت واریز").assertExists(); assertEquals(goal, expectedGoal); assertNull(receipt)
    }
    @Test(timeout = 30000) fun staleStatusChangeDoesNotAnnouncePauseOrOfferUndo() {
        rejectStatus = true; screen(); details(); detailsClick(" توقف موقت")
        compose.waitUntil(5000) { snackbar.currentSnackbarData != null }
        assertEquals("هدف تغییر کرده؛ تغییر وضعیت انجام نشد.", snackbar.currentSnackbarData!!.visuals.message)
        assertEquals(goal, expectedGoal); assertNull(receipt); assertNull(snackbar.currentSnackbarData!!.visuals.actionLabel)
    }
    @Test(timeout = 30000) fun rejectedMovementDeletionHasCorrectFeedbackAndNoUndo() {
        rejectDelete = true; screen(); details()
        compose.onNodeWithTag("goal-details-list").performScrollToNode(hasContentDescription("حذف گردش"))
        compose.onNodeWithContentDescription("حذف گردش").performClick(); compose.onNodeWithText("حذف").performClick(); compose.waitForIdle()
        compose.waitUntil(5000) { snackbar.currentSnackbarData != null }
        assertEquals(child, expectedChild); assertEquals("حذف گردش انجام نشد؛ مانده یا آخرین تغییر را بررسی کن.", snackbar.currentSnackbarData!!.visuals.message)
        assertNull(receipt); assertNull(snackbar.currentSnackbarData!!.visuals.actionLabel)
    }
}
