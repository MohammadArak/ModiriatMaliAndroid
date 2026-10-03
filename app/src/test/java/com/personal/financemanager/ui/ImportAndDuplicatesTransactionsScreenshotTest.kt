package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodes
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.DuplicateTransactions
import com.personal.financemanager.data.financialRow
import com.personal.financemanager.sms.SmsInboxReport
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Production dialogs with synthetic data; no financial database or real SMS provider. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class ImportAndDuplicatesTransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val report = SmsInboxReport(100, 80, 50, 30, 10, 10, 10, 20, emptyMap(), emptyList(), 30, true)
    private fun candidates() = DuplicateTransactions.review(listOf(
        financialRow("synthetic-first").copy(category = "خوراک", note = "یادداشت نسخهٔ اول", tags = "خرید", receivedAt = 1_790_000_023_456L),
        financialRow("synthetic-second").copy(category = "خانه", note = "یادداشت نسخهٔ دوم", source = "SMS_IMPORT",
            transactionAt = 1_790_000_023_456L, receivedAt = 1_790_000_023_456L)))

    private fun content(scale: Float = 1f, body: @Composable () -> Unit) {
        compose.setContent { FinanceManagerTheme {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, scale)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { body() }
            }
        } }
        compose.waitForIdle()
    }
    private fun capture(name: String) {
        val directory = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        val dialogs = compose.onAllNodes(isDialog())
        dialogs[dialogs.fetchSemanticsNodes().size - 1].captureRoboImage(File(directory, "$name.png").absolutePath)
    }
    @Test fun previewRequiresConfirmation() {
        var confirmations = 0
        content { SmsImportPreviewDialog(report, "بازهٔ نمونهٔ ۳۰ روز اخیر", { confirmations++ }, {}, {}) }
        assertEquals(0, confirmations)
        compose.onNodeWithText("تراکنش جدید: ۲۰").assertExists()
        capture("phase7-import-preview-light")
        compose.onNodeWithText("تأیید و پردازش همین پیامک‌ها").performClick()
        assertEquals(1, confirmations)
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun darkNarrowPreviewCanBeCancelledWithoutConfirmation() {
        RuntimeEnvironment.setQualifiers("+night")
        var confirmations = 0; var cancellations = 0
        content(1.5f) { SmsImportPreviewDialog(report, "بازهٔ نمونهٔ ۳۰ روز اخیر", { confirmations++ }, { cancellations++ }, {}) }
        capture("phase7-import-preview-dark-320dp-large-text")
        compose.onNodeWithText("لغو").performClick()
        assertEquals(0, confirmations)
        assertEquals(1, cancellations)
    }
    @Test fun duplicateComparisonKeepsBothUntilExplicitChoice() {
        var keptBoth = 0; var removals = 0
        val feedback = SnackbarHostState()
        lateinit var scope: CoroutineScope
        content {
            scope = rememberCoroutineScope()
            FinanceDuplicateReviewSheet(candidates(), true, false, false, {}, {}, { keptBoth++ }, { _, _ -> removals++ }, {}, {}, feedback)
        }
        assertEquals(0, keptBoth)
        assertEquals(0, removals)
        capture("phase7-duplicate-review-light")
        compose.onNodeWithText("حفظ هر دو").performScrollTo().performClick()
        assertEquals(1, keptBoth)
        assertEquals(0, removals)
        compose.runOnIdle { scope.launch { feedback.showSnackbar("هر دو نسخه حفظ شدند") } }
        compose.onNodeWithText("هر دو نسخه حفظ شدند").assertExists()
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun darkLargeTextComparison() {
        RuntimeEnvironment.setQualifiers("+night")
        content(1.5f) { FinanceDuplicateReviewSheet(candidates(), true, false, true, {}, {}, {}, { _, _ -> }, {}, {}) }
        capture("phase7-duplicate-review-dark-320dp-large-text")
    }
    @Test fun comparisonHidesBothAmounts() {
        content { FinanceDuplicateReviewSheet(candidates(), false, false, false, {}, {}, {}, { _, _ -> }, {}, {}) }
        compose.onAllNodesWithText("مبلغ مخفی است").assertCountEquals(2)
        capture("phase7-duplicate-review-hidden")
    }
    @Test fun deletionRequiresSecondExplicitConfirmation() {
        var removals = 0
        content { FinanceDuplicateReviewSheet(candidates(), true, false, false, {}, {}, {}, { _, _ -> removals++ }, {}, {}) }
        compose.onNodeWithText("حذف نسخهٔ ۱").performScrollTo().performClick()
        assertEquals(0, removals)
        capture("phase7-duplicate-delete-confirmation")
        compose.onNodeWithText("حذف همین نسخه").performClick()
        assertEquals(1, removals)
    }
}
