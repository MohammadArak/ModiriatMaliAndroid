package com.personal.financemanager.security

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import java.io.File

/** Screenshots of the Compose security screens. Opt-in like AppScreenshotTest. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h851dp-xxhdpi", application = Application::class)
class SecurityScreensScreenshotTest {
    private val outputDir = File(System.getProperty("screenshotDir") ?: "build/screenshots")

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots") == "true")
        outputDir.mkdirs()
        PrivacyRuntime.initialize(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun privacySettings() {
        val activity = Robolectric.buildActivity(PrivacySettingsActivity::class.java).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        activity.window.decorView.captureRoboImage(File(outputDir, "light-8-privacy-settings.png").absolutePath)
    }

    @Test
    fun lockGate() {
        val activity = Robolectric.buildActivity(PrivacyGateActivity::class.java, Intent()).setup().get()
        shadowOf(Looper.getMainLooper()).idle()
        activity.window.decorView.captureRoboImage(File(outputDir, "light-9-lock-gate.png").absolutePath)
    }
}
