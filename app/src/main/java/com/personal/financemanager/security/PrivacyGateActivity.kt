package com.personal.financemanager.security

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.personal.financemanager.R
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.personal.financemanager.ui.theme.FinanceThemeTokens

class PrivacyGateActivity : FragmentActivity() {
    private var message by mutableStateOf("برای مشاهده اطلاعات مالی، هویت خود را تأیید کنید.")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val confirmingChange = intent.getBooleanExtra(EXTRA_ENABLING, false)
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    GateScreen(
                        title = if (confirmingChange) "تأیید تغییر قفل" else "مدیریت مالی قفل است",
                        message = message,
                        onAuthenticate = ::authenticate,
                        onOpenDeviceSecurity = {
                            runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                        }
                    )
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Confirming a lock change: back just cancels. Guarding the app: back leaves it.
                if (confirmingChange) {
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

    private fun authenticate() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val availability = BiometricManager.from(this).canAuthenticate(authenticators)
        if (availability != BiometricManager.BIOMETRIC_SUCCESS) {
            message = "قفل صفحه یا بیومتریک دستگاه آماده نیست. ابتدا آن را در تنظیمات اندروید فعال کنید."
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                AppSecurityCoordinator.markAuthenticated()
                setResult(RESULT_OK)
                finish()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                message = if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    "قفل همچنان فعال است. برای ورود دوباره تأیید هویت را بزنید."
                } else {
                    errString.toString()
                }
                if (intent.getBooleanExtra(EXTRA_ENABLING, false)) setResult(RESULT_CANCELED)
            }

            override fun onAuthenticationFailed() {
                message = "هویت تأیید نشد؛ دوباره تلاش کنید."
            }
        })
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود امن")
            .setSubtitle("اثر انگشت، چهره یا قفل دستگاه")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }

    companion object { const val EXTRA_ENABLING = "enabling_app_lock" }
}

@androidx.compose.runtime.Composable
private fun GateScreen(
    title: String,
    message: String,
    onAuthenticate: () -> Unit,
    onOpenDeviceSecurity: () -> Unit
) {
    val semantic = FinanceThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(semantic.hero)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(semantic.heroTile)
        )
        Spacer(Modifier.height(28.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            color = semantic.onHero,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyLarge,
            color = semantic.onHeroMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(36.dp))
        Button(
            onClick = onAuthenticate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.heroAccent,
                contentColor = semantic.hero
            )
        ) {
            Icon(Icons.Rounded.Fingerprint, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("تأیید هویت", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onOpenDeviceSecurity, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("تنظیم قفل دستگاه", color = semantic.onHero)
        }
    }
}
