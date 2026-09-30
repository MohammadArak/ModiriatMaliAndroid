package com.personal.financemanager

import com.personal.financemanager.widget.FinanceWidgetProvider
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.personal.financemanager.sms.NotificationHelper
import com.personal.financemanager.security.AppSecurityCoordinator
import com.personal.financemanager.security.PrivacyPreferences
import com.personal.financemanager.ui.FinanceManagerAppUi
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.personal.financemanager.data.DatabaseAccessException
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.ui.DatabaseUnavailableScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var requestedTransactionId by mutableStateOf<String?>(null)
    private var databaseReady by mutableStateOf(false)
    private var databaseError by mutableStateOf(false)
    private var openingDatabase by mutableStateOf(false)

    private fun prepareDatabase() {
        if (openingDatabase || databaseReady) return
        openingDatabase = true
        databaseError = false
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { FinanceDatabase.get(this@MainActivity) }
                databaseReady = true
            } catch (error: DatabaseAccessException) {
                Log.w("MainActivity", "database access blocked: ${error.reason}")
                databaseError = true
            } finally {
                openingDatabase = false
            }
        }
    }

    /**
     * True while the app lock still has to be passed. The gate activity opens a moment after
     * resume, so without this cover the first frames would show financial data.
     */
    private var locked by mutableStateOf(false)

    private fun refreshLock() {
        locked = AppSecurityCoordinator.shouldAuthenticate(PrivacyPreferences.get(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTransactionId = intent.getStringExtra(NotificationHelper.EXTRA_TRANSACTION_ID)
        refreshLock()
        enableEdgeToEdge()
        prepareDatabase()
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxSize()) {
                        if (databaseReady) {
                            FinanceManagerAppUi(
                                requestedTransactionId = requestedTransactionId,
                                onTransactionRequestHandled = { requestedTransactionId = null }
                            )
                        } else {
                            DatabaseUnavailableScreen(
                                failed = databaseError,
                                onRetry = ::prepareDatabase
                            )
                        }
                        // Drawn over (not instead of) the app so tabs and scroll survive a relock.
                        if (locked) LockCover()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refreshLock()
    }

    override fun onResume() {
        super.onResume()
        refreshLock()
    }

    override fun onStop() {
        super.onStop()
        // Anything reviewed or imported in this session shows up on the home screen right away.
        FinanceWidgetProvider.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTransactionId = intent.getStringExtra(NotificationHelper.EXTRA_TRANSACTION_ID)
    }
}

/** Opaque brand cover shown until the lock gate is passed; swallows every touch. */
@Composable
private fun LockCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinanceThemeTokens.colors.hero)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .semantics { contentDescription = "برنامه قفل است" },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(112.dp)
        )
    }
}
