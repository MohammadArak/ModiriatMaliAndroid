package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.*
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
class SyncRetryTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val visible = mutableStateOf(true)
    private val busy = mutableStateOf(false)
    private var calls = 0
    private fun screen(scale: Float = 1f) {
        compose.setContent { FinanceManagerTheme {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) { Column {
                    FinanceSyncRetryBanner(visible.value, busy.value) { calls++; busy.value = true }
                    Box(Modifier.weight(1f)) {
                        FinanceTransactionListScreen(emptyList(), false, {}, false, {}, {}, {}, {},
                            deletionUndoAvailable = true, onUndoDeletion = {})
                    }
                } }
            }
        } }; compose.waitForIdle()
    }
    private fun capture(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").absolutePath)
    }
    @Test fun warningDistinguishesSavedInformationAndOnlyExplicitRetrySchedules() {
        screen(); assertEquals(0, calls)
        compose.onNodeWithText("اطلاعات ذخیره شده‌اند؛ شروع همگام‌سازی تأیید نشد.").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsEnabled().assertHeightIsAtLeast(48.dp)
        capture("phase15-sync-retry-light")
        compose.onNodeWithTag("sync-scheduling-retry").performClick(); assertEquals(1, calls)
    }
    @Test fun busyRetryIsDisabledAndCannotQueueDuplicateRequests() {
        busy.value = true; screen()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsNotEnabled().performClick()
        assertEquals(0, calls); compose.onNodeWithText("در حال درخواست…").assertIsDisplayed()
    }
    @Test fun acceptedSchedulingRemovesWarningWithoutAdvertisingNetworkSuccess() {
        screen(); compose.runOnIdle { visible.value = false }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist()
        compose.onNodeWithText("همگام‌سازی موفق شد").assertDoesNotExist(); assertEquals(0, calls)
    }
    @Test fun failedRetryKeepsWarningAndAllowsAnotherExplicitAttempt() {
        screen(); compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.runOnIdle { busy.value = false }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").performClick(); assertEquals(2, calls)
    }
    @Test fun warningCoexistsWithDeletionUndoAndDoesNotRevealFinancialData() {
        screen(); compose.onNodeWithTag("transaction-deletion-undo").assertIsDisplayed()
        val semantics = compose.onNodeWithTag("sync-scheduling-retry-banner", useUnmergedTree = true).printToString()
        listOf("rawSms", "apiKey", "850,000", "ملت").forEach { assertFalse(semantics.contains(it)) }
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowDarkLargeFontCanScrollToReadableRetryWhileContentRemainsAvailable() {
        RuntimeEnvironment.setQualifiers("+night"); screen(2f)
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("تلاش دوباره برای همگام‌سازی").assertIsDisplayed()
        compose.onNodeWithTag("transaction-deletion-undo").assertIsDisplayed()
        capture("phase15-sync-retry-dark-320dp-font2")
    }
}
