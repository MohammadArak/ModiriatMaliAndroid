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
class SmsPatternUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: FinanceDatabase
    private val pattern = SmsPatternEntity("synthetic", "نمونه", "بانک", true, 100,
        "IGNORE", "BANK", "نمونه", null, null, null, "RIAL", 10, 20)
    private val snackbar = SnackbarHostState()
    private val opened = mutableStateOf(true)
    private var expected: SmsPatternEntity? = null
    private var receipt: SmsPatternUndoReceipt? = null
    private var restored: SmsPatternUndoReceipt? = null
    private var rejectSave = false
    private var rejectDelete = false
    private var rejectUndo = false
    private var pendingUndo: ((Boolean) -> Unit)? = null
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), FinanceDatabase::class.java).build() }
    @After fun cleanup() { db.close() }
    private fun issued(before: SmsPatternEntity?, deleting: Boolean = false): SmsPatternUndoReceipt =
        SmsPatternUndoReceipt(db, before, if (deleting) null else pattern.copy(updatedAt = 21),
            pattern.id, "a".repeat(32), 21).also { receipt = it }
    private fun screen(editor: Boolean, editing: Boolean = false) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                val scope = rememberCoroutineScope()
                Box(Modifier.fillMaxSize()) {
                    if (opened.value) {
                        if (editor) SmsPatternEditor(
                            request = PatternEditorRequest(
                                draft = if (editing) pattern.toDraft() else pattern.toDraft().copy(id = null, createdAt = null),
                                sampleSender = "BANK", sampleBody = "نمونه", expected = if (editing) pattern else null),
                            onDismiss = { opened.value = false },
                            onSave = { before, _, done -> expected = before; done(if (rejectSave) null else issued(before)) },
                            onSaved = { saved -> opened.value = false
                                scope.showSmsPatternUndo(snackbar, "الگو ذخیره شد", saved) { proof, done -> restored = proof; if (rejectUndo) pendingUndo = done else done(true) }
                            }
                        )
                        else SmsPatternDeletionDialog(
                            expected = pattern, onDismiss = { opened.value = false },
                            onDelete = { before, done -> expected = before; done(if (rejectDelete) null else issued(before, true)) },
                            onDeleted = { saved -> opened.value = false
                                scope.showSmsPatternUndo(snackbar, "الگو حذف شد", saved) { proof, done -> restored = proof; if (rejectUndo) pendingUndo = done else done(true) }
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
        screen(editor = true); compose.onNode(hasClickAction() and hasText("ذخیره", substring = true)).performScrollTo().performClick(); compose.waitForIdle()
        assertNull(expected); assertFalse(opened.value); compose.onNodeWithText("بازگردانی").performClick()
        compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun editSendsExpectedRowAndSameReceiptToUndo() {
        screen(editor = true, editing = true); compose.onNode(hasClickAction() and hasText("ذخیره", substring = true)).performScrollTo().performClick(); compose.waitForIdle()
        assertEquals(pattern, expected); compose.onNodeWithText("بازگردانی").performClick(); compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun refusedEditRetainsFormAndShowsInlineError() {
        rejectSave = true; screen(editor = true, editing = true); compose.onNode(hasClickAction() and hasText("ذخیره", substring = true)).performScrollTo().performClick(); compose.waitForIdle()
        assertTrue(opened.value); assertEquals(pattern, expected); assertNull(receipt)
        compose.onNodeWithText("ذخیره انجام نشد؛ الگو را دوباره بررسی و باز کن.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("بازگردانی").assertDoesNotExist()
    }
    @Test fun staleDeletionRetainsDialogWithoutFalseUndo() {
        rejectDelete = true; screen(editor = false); compose.onNodeWithText("حذف", substring = false).performClick(); compose.waitForIdle()
        assertTrue(opened.value); assertEquals(pattern, expected); assertNull(receipt)
        compose.onNodeWithText("حذف انجام نشد؛ الگو تغییر کرده یا در دسترس نیست.").assertIsDisplayed()
        compose.onNodeWithText("بازگردانی").assertDoesNotExist()
    }
    @Test fun successfulDeletionUsesCommittedReceipt() {
        screen(editor = false); compose.onNodeWithText("حذف", substring = false).performClick(); compose.waitForIdle()
        assertFalse(opened.value); assertEquals(pattern, expected); compose.onNodeWithText("بازگردانی").performClick()
        compose.waitForIdle(); assertSame(receipt, restored)
    }
    @Test fun refusedUndoShowsVersionChangeFeedback() {
        rejectUndo = true; screen(editor = false); compose.onNodeWithText("حذف", substring = false).performClick(); compose.waitForIdle()
        compose.onNodeWithText("بازگردانی").performClick(); compose.waitForIdle()
        compose.runOnIdle { requireNotNull(pendingUndo)(false) }; compose.waitForIdle()
        compose.onNodeWithText("الگو تغییر کرده؛ بازگردانی انجام نشد.").assertIsDisplayed()
        val output = File(System.getProperty("screenshotDir", "build/screenshots"), "phase32-pattern-undo-changed.png"); output.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(output.absolutePath)
    }
}

