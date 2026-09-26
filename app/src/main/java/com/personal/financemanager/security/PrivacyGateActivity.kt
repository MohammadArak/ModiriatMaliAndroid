
package com.personal.financemanager.security

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class PrivacyGateActivity : FragmentActivity() {
    private lateinit var message: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        setContentView(buildView())
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Confirming a lock change: back just cancels. Guarding the app: back leaves it.
                if (intent.getBooleanExtra(EXTRA_ENABLING, false)) {
                    setResult(RESULT_CANCELED)
                    finish()
                } else {
                    finishAffinity()
                }
            }
        })
        authenticate()
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) AppSecurityCoordinator.cancelGate()
        super.onDestroy()
    }

    private fun buildView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        root.addView(TextView(this).apply {
            text = "قفل مدیریت مالی"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(resolveTextColor())
        }, LinearLayout.LayoutParams(-1, -2))
        message = TextView(this).apply {
            text = "برای مشاهده اطلاعات مالی، هویت خود را تأیید کنید."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(20))
            setTextColor(resolveTextColor())
        }
        root.addView(message, LinearLayout.LayoutParams(-1, -2))
        root.addView(Button(this).apply {
            text = "تأیید هویت"
            setOnClickListener { authenticate() }
        }, LinearLayout.LayoutParams(-1, dp(52)))
        root.addView(Button(this).apply {
            text = "تنظیم قفل دستگاه"
            setOnClickListener { runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) } }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        return root
    }

    private fun authenticate() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val availability = BiometricManager.from(this).canAuthenticate(authenticators)
        if (availability != BiometricManager.BIOMETRIC_SUCCESS) {
            message.text = "قفل صفحه یا بیومتریک دستگاه آماده نیست. ابتدا آن را در تنظیمات اندروید فعال کنید."
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                AppSecurityCoordinator.markAuthenticated()
                setResult(RESULT_OK)
                finish()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                message.text = if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    "قفل همچنان فعال است. برای ورود دوباره تأیید هویت را بزنید."
                } else errString
                if (intent.getBooleanExtra(EXTRA_ENABLING, false)) setResult(RESULT_CANCELED)
            }
            override fun onAuthenticationFailed() { message.text = "هویت تأیید نشد؛ دوباره تلاش کنید." }
        })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود امن")
            .setSubtitle("اثر انگشت، چهره یا قفل دستگاه")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }

    private fun resolveTextColor(): Int {
        val night = (resources.configuration.uiMode and 0x30) == 0x20
        return if (night) Color.WHITE else Color.rgb(30, 30, 30)
    }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object { const val EXTRA_ENABLING = "enabling_app_lock" }
}
