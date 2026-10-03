package com.personal.financemanager.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Production list and synthetic data; does not open a financial database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class TransactionsScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Test fun lightList() = capture("phase5-transactions-light")
    @Test fun darkList() {
        RuntimeEnvironment.setQualifiers("+night")
        capture("phase5-transactions-dark")
    }
    @Test @Config(qualifiers = "w320dp-h851dp-xxhdpi")
    fun narrowLargeText() = capture("phase5-transactions-320dp-large-text", fontScale = 1.5f)
    @Test fun hiddenAmounts() = capture("phase5-transactions-hidden", visible = false)

    private fun capture(name: String, visible: Boolean = true, fontScale: Float = 1f) {
        val now = System.currentTimeMillis()
        val rows = (0 until 8).map { i -> TransactionEntity(
            id = "synthetic-$i", dedupeKey = "synthetic-$i", type = "EXPENSE", amount = 850_000,
            amountUnit = "RIAL", balanceAfter = null, balanceUnit = null, bankName = "ملت",
            accountHint = "•• 1234", sender = "SAMPLE", rawSms = "", transactionAt = now - i * 60_000,
            receivedAt = now, category = if (i == 0) null else "خوراک", subcategory = null, note = null,
            status = if (i == 0) "PENDING" else "CONFIRMED", source = "SAMPLE", confidence = 1.0,
            syncStatus = "LOCAL_ONLY", merchantName = if (i == 0) "رستوران نمونه" else "فروشگاه نمونه $i",
            counterpartyHint = null, contextKind = null, contextAmount = null, contextAmountUnit = null,
            feeAmount = null, suggestedCategory = "خوراک", suggestedReason = "نمونهٔ مصنوعی", suggestionConfidence = 0.92,
            createdAt = now, updatedAt = now, deletedAt = null
        ) }
        compose.setContent {
            FinanceManagerTheme {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(density, fontScale)) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        FinanceTransactionListScreen(rows, false, {}, visible, {}, {}, {}, {})
                    }
                }
            }
        }
        compose.waitForIdle()
        val dir = File(System.getProperty("screenshotDir") ?: "build/screenshots").apply { mkdirs() }
        compose.onRoot().captureRoboImage(File(dir, "$name.png").absolutePath)
    }
}
