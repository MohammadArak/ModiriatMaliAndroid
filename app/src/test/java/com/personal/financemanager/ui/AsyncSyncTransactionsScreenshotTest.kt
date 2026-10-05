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
import com.personal.financemanager.sync.ManualSchedulingFuture
import com.personal.financemanager.sync.directMonitor
import com.personal.financemanager.sync.SyncOperationMonitor
import com.personal.financemanager.sync.SyncSchedulingDeadline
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
class AsyncSyncTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private var expire: (() -> Unit)? = null
    private val monitor = directMonitor(SyncSchedulingDeadline { callback ->
        expire = callback; { Unit }
    })
    private val retry = ManualSchedulingFuture()
    private var calls = 0
    private fun screen(scale: Float = 1f, initialFailure: Boolean = true) {
        if (initialFailure) monitor.enqueue { throw IllegalStateException("synthetic initial failure") }
        compose.setContent { FinanceManagerTheme {
            val scheduling by monitor.state.collectAsState()
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, scale)) {
                Surface(Modifier.fillMaxSize()) { Column {
                    FinanceSyncRetryBanner(scheduling.retryNeeded, scheduling.requesting) {
                        calls++; monitor.enqueue { retry }
                    }
                    Box(Modifier.weight(1f)) { FinanceTransactionListScreen(emptyList(), false, {}, false, {}, {}, {}, {}) }
                } }
            }
        } }; compose.waitForIdle()
    }
    private fun capture(name: String) {
        compose.waitForIdle(); compose.mainClock.advanceTimeBy(500); compose.waitForIdle()
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").absolutePath)
    }
    @Test fun retryStaysBusyAndVisibleUntilDeferredOperationCompletes() {
        screen(); compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsNotEnabled().performClick()
        compose.onNodeWithText("در حال درخواست…").assertIsDisplayed(); assertEquals(1, calls)
        capture("phase16-async-sync-waiting-light")
        compose.runOnIdle { retry.succeed() }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist()
        compose.onNodeWithText("همگام‌سازی موفق شد").assertDoesNotExist()
    }
    @Test fun deferredFailureKeepsWarningAndReenablesExplicitRetry() {
        screen(); compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.runOnIdle { retry.fail() }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsEnabled(); assertEquals(1, calls)
    }
    @Test fun earlierSuccessCannotHideLaterFailureInRenderedWarning() {
        screen(); val old = ManualSchedulingFuture(); val latest = ManualSchedulingFuture()
        compose.runOnIdle { monitor.enqueue { old }; monitor.enqueue { latest }; latest.fail(); old.succeed() }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsEnabled(); assertEquals(0, calls)
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun darkNarrowLargeFontShowsDeferredWaitingLabelWithoutSensitiveData() {
        RuntimeEnvironment.setQualifiers("+night"); screen(2f)
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().performClick()
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().assertIsDisplayed().assertIsNotEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("در حال درخواست…").assertIsDisplayed()
        val text = compose.onNodeWithTag("sync-scheduling-retry-banner", useUnmergedTree = true).printToString()
        listOf("rawSms", "apiKey", "850,000").forEach { assertFalse(text.contains(it)) }
        capture("phase16-async-sync-waiting-dark-320dp-font2")
    }
    @Test fun unresolvedFirstRequestShowsUncertaintyAndAllowsOnlyExplicitRetry() {
        screen(initialFailure = false); val original = ManualSchedulingFuture()
        compose.runOnIdle { monitor.enqueue { original } }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist()
        val firstExpiry = requireNotNull(expire)
        compose.runOnIdle { firstExpiry() }
        compose.onNodeWithText("اطلاعات ذخیره شده‌اند؛ شروع همگام‌سازی تأیید نشد.").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsEnabled(); assertEquals(0, calls)
        assertFalse(original.isCancelled); capture("phase19-enqueue-deadline-light")
        compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.runOnIdle { original.succeed(); firstExpiry() }
        compose.onNodeWithTag("sync-scheduling-retry").assertIsNotEnabled(); assertEquals(1, calls)
        compose.runOnIdle { retry.succeed() }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist()
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun expiredRetryShowsEnabledReachableActionWithLargeFontAndNoAutomaticSubmit() {
        RuntimeEnvironment.setQualifiers("+night"); screen(2f)
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().performClick()
        compose.runOnIdle { requireNotNull(expire)() }
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        assertEquals(1, calls); assertFalse(retry.isCancelled); assertFalse(retry.isDone)
        capture("phase19-enqueue-deadline-dark-320dp-font2")
    }
    @Test fun restoredWarningIsIdleVisibleAndOnlyExplicitRetryRequestsScheduling() {
        screen(initialFailure = false)
        compose.runOnIdle { monitor.restoreRetryNeeded(true) }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertIsDisplayed()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsEnabled(); assertEquals(0, calls)
        capture("phase20-restored-scheduling-warning-light")
        compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.onNodeWithTag("sync-scheduling-retry").assertIsNotEnabled(); assertEquals(1, calls)
        compose.runOnIdle { retry.succeed() }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist()
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun restoredWarningActionIsReachableAndLateRestoreCannotHideFreshSuccess() {
        RuntimeEnvironment.setQualifiers("+night"); screen(2f, initialFailure = false)
        compose.runOnIdle { monitor.restoreRetryNeeded(true) }
        compose.onNodeWithTag("sync-scheduling-retry").performScrollTo().assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        assertEquals(0, calls); capture("phase20-restored-scheduling-warning-dark-320dp-font2")
        compose.onNodeWithTag("sync-scheduling-retry").performClick()
        compose.runOnIdle { retry.succeed(); monitor.restoreRetryNeeded(true) }
        compose.onNodeWithTag("sync-scheduling-retry-banner").assertDoesNotExist(); assertEquals(1, calls)
    }
}
