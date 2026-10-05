package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.UnknownSmsReviewEntity
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import org.junit.Assert.assertEquals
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
class LocalReviewTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val row = UnknownSmsReviewEntity("synthetic-key", null, 1_790_000_000_000, 1_790_000_000_000,
        "Bank Mellat", "بانک ملت\nمبلغ 850,000 ریال\nحساب 1234567890\nشناسه پیگیری 123456", "TYPE_NOT_FOUND", "OPEN", 1)
    private fun content(body: String = row.rawSms, busy: Boolean = false, scale: Float = 1f,
        onRetry: () -> Unit = {}, onDismiss: () -> Unit = {}) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) { UnknownSmsReviewCard(row.copy(rawSms = body), busy, {}, onRetry, onDismiss) }
            }
        } }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        val out = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(out, "$name.png").absolutePath)
    }
    @Test fun savedMessageIsMaskedAndRetryRequiresAClick() {
        var retries = 0
        content(onRetry = { retries++ })
        compose.onNodeWithText(row.rawSms).assertDoesNotExist()
        assertEquals(0, retries)
        capture("phase10-saved-unknown-light")
        compose.onNodeWithText("بررسی دوباره").performClick()
        assertEquals(1, retries)
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun darkNarrowLargeTextCanRevealAndHideExplicitly() {
        RuntimeEnvironment.setQualifiers("+night")
        content(scale = 1.5f)
        capture("phase10-saved-unknown-dark-320dp-large-text")
        compose.onNodeWithText("نمایش متن").performClick()
        compose.onNodeWithText(row.rawSms).assertExists()
        compose.onNodeWithText("پنهان کردن متن").performClick()
        compose.onNodeWithText(row.rawSms).assertDoesNotExist()
    }
    @Test fun purgedTextDisablesRecognitionActionsAndCanBeDismissed() {
        var dismissals = 0
        content(body = "", onDismiss = { dismissals++ })
        compose.onNodeWithText("ساخت الگو").assertIsNotEnabled()
        compose.onNodeWithText("بررسی دوباره").assertIsNotEnabled()
        capture("phase10-saved-unknown-purged")
        compose.onNodeWithText("حذف از صف").performClick()
        assertEquals(1, dismissals)
    }
    @Test fun processingDisablesRepeatedActions() {
        content(busy = true)
        compose.onNodeWithText("ساخت الگو").assertIsNotEnabled()
        compose.onNodeWithText("بررسی دوباره").assertIsNotEnabled()
        compose.onNodeWithText("حذف از صف").assertIsNotEnabled()
        capture("phase10-saved-unknown-busy")
    }
}
