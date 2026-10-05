package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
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
class DeletionUndoTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val available = mutableStateOf(true)
    private val busy = mutableStateOf(false)
    private var calls = 0
    private fun screen(scale: Float = 1f) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) {
                    FinanceTransactionListScreen(emptyList(), false, {}, false, {}, {}, {}, {},
                        deletionUndoAvailable = available.value, deletionBusy = busy.value,
                        onUndoDeletion = { calls++ })
                }
            }
        } }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").absolutePath)
    }
    @Test fun undoIsAvailableEvenWhenNoTransactionsRemainAndIsExplicit() {
        screen(); compose.onNodeWithTag("transaction-deletion-undo").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertEquals(0, calls); capture("phase13-durable-undo-light")
        compose.onNodeWithText("تراکنشی برای نمایش نیست").assertIsDisplayed()
        compose.onNodeWithText("هنوز تراکنشی ثبت نشده").assertDoesNotExist()
        compose.onNodeWithTag("transaction-deletion-undo").performClick(); assertEquals(1, calls)
    }
    @Test fun busyOperationDisablesUndo() {
        busy.value = true; screen()
        compose.onNodeWithTag("transaction-deletion-undo").assertIsNotEnabled().performClick()
        assertEquals(0, calls)
    }
    @Test fun consumedOrInvalidatedReceiptRemovesBanner() {
        screen(); compose.runOnIdle { available.value = false }
        compose.onNodeWithTag("transaction-deletion-undo-banner").assertDoesNotExist(); assertEquals(0, calls)
    }
    @Test fun unavailableJournalDoesNotAdvertiseUndo() {
        available.value = false; screen()
        compose.onNodeWithTag("transaction-deletion-undo").assertDoesNotExist(); assertEquals(0, calls)
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowDarkLargeFontHasReadableUndoAndNoSensitiveReceiptContent() {
        RuntimeEnvironment.setQualifiers("+night")
        screen(scale = 2f)
        compose.onNodeWithTag("transaction-deletion-undo").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("بازگردانی آخرین حذف").assertIsDisplayed()
        val text = compose.onRoot(useUnmergedTree = true).printToString()
        assertFalse(text.contains("rawSms")); assertFalse(text.contains("850,000"))
        capture("phase13-durable-undo-dark-320dp-font2")
    }
}
