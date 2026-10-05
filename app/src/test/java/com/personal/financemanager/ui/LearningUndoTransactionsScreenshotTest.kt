package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
class LearningUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: FinanceDatabase
    private val rule = LearningRuleEntity("synthetic", UserCategoryRule.MATCH_TYPE,
        UserCategoryRule.encode("نمونه", null, null), "نمونه", "خوراک", null, 0, 0, .99, 10, 20, null)
    private val snackbar = SnackbarHostState()
    private val opened = mutableStateOf(true)
    private var expected: LearningRuleEntity? = null
    private var receipt: LearningRuleUndoReceipt? = null
    private var restored: LearningRuleUndoReceipt? = null
    private var rejectSave = false
    private var rejectDelete = false
    private var rejectUndo = false
    private var pendingUndo: ((Boolean) -> Unit)? = null
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java).build() }
    @After fun cleanup() { db.close() }
    private fun issued(before: LearningRuleEntity?, deleting: Boolean = false): LearningRuleUndoReceipt =
        LearningRuleUndoReceipt(db, listOfNotNull(before), listOf(rule.copy(updatedAt = 21, deletedAt = if (deleting) 21 else null))).also { receipt = it }
    private fun screen(editor: Boolean, editing: Boolean = false) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val scope = rememberCoroutineScope()
                Box(Modifier.fillMaxSize()) {
                    if (opened.value) {
                        if (editor) LearningRuleEditorDialog(
                            expected = if (editing) rule else null, onDismiss = { opened.value = false },
                            onSave = { before, _, _, _, _, done -> expected = before; done(if (rejectSave) null else issued(before)) },
                            onSaved = { saved -> opened.value = false
                                scope.showLearningRuleUndo(snackbar, "قانون ذخیره شد", saved) { proof, done -> restored = proof; if (rejectUndo) pendingUndo = done else done(true) }
                            },
                            initialMerchant = "نمونه", initialCategory = "خوراک"
                        )
                        else LearningRuleDeletionDialog(
                            expected = rule, onDismiss = { opened.value = false },
                            onDelete = { before, done -> expected = before; done(if (rejectDelete) null else issued(before, true)) },
                            onDeleted = { saved -> opened.value = false
                                scope.showLearningRuleUndo(snackbar, "قاعده شخصی فراموش شد", saved) { proof, done -> restored = proof; if (rejectUndo) pendingUndo = done else done(true) }
                            }
                        )
                    }
                    SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        } }
        compose.waitForIdle()
    }
    @Test fun creationUndoPassesActualReceipt() {
        screen(editor = true); compose.onNodeWithText("ذخیره").performClick(); compose.waitForIdle()
        assertNull(expected); assertFalse(opened.value); compose.onNodeWithText("بازگردانی").performClick()
        compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun editSendsExpectedRowAndSameReceiptToUndo() {
        screen(editor = true, editing = true); compose.onNodeWithText("ذخیره").performClick(); compose.waitForIdle()
        assertEquals(rule, expected); compose.onNodeWithText("بازگردانی").performClick(); compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun refusedEditRetainsFormAndShowsInlineError() {
        rejectSave = true; screen(editor = true, editing = true); compose.onNodeWithText("ذخیره").performClick(); compose.waitForIdle()
        assertTrue(opened.value); assertEquals(rule, expected); assertNull(receipt)
        compose.onNodeWithText("ذخیره انجام نشد؛ قانون را دوباره بررسی کن.").assertIsDisplayed()
        compose.onNodeWithText("بازگردانی").assertDoesNotExist()
    }
    @Test fun staleDeletionRetainsDialogWithoutFalseUndo() {
        rejectDelete = true; screen(editor = false); compose.onNodeWithText("فراموش کن").performClick(); compose.waitForIdle()
        assertTrue(opened.value); assertEquals(rule, expected); assertNull(receipt)
        compose.onNodeWithText("حذف انجام نشد؛ قانون تغییر کرده یا در دسترس نیست.").assertIsDisplayed()
        compose.onNodeWithText("بازگردانی").assertDoesNotExist()
    }
    @Test fun successfulDeletionUsesCommittedReceipt() {
        screen(editor = false); compose.onNodeWithText("فراموش کن").performClick(); compose.waitForIdle()
        assertFalse(opened.value); assertEquals(rule, expected); compose.onNodeWithText("بازگردانی").performClick()
        compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun refusedUndoShowsVersionChangeFeedback() {
        rejectUndo = true; screen(editor = false); compose.onNodeWithText("فراموش کن").performClick(); compose.waitForIdle()
        compose.onNodeWithText("بازگردانی").performClick(); compose.waitForIdle()
        compose.runOnIdle { requireNotNull(pendingUndo)(false) }; compose.waitForIdle()
        compose.onNodeWithText("قانون تغییر کرده؛ بازگردانی انجام نشد.").assertIsDisplayed()
        val output = File(System.getProperty("screenshotDir", "build/screenshots"), "phase28-rule-undo-changed.png"); output.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(output.absolutePath)
    }
}

