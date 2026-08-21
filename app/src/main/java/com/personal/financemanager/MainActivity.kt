package com.personal.financemanager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.personal.financemanager.sms.NotificationHelper
import com.personal.financemanager.ui.FinanceManagerAppUi
import com.personal.financemanager.ui.theme.FinanceManagerTheme

class MainActivity : ComponentActivity() {
    private var requestedTransactionId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedTransactionId = intent.getStringExtra(NotificationHelper.EXTRA_TRANSACTION_ID)
        enableEdgeToEdge()
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FinanceManagerAppUi(
                        requestedTransactionId = requestedTransactionId,
                        onTransactionRequestHandled = { requestedTransactionId = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTransactionId = intent.getStringExtra(NotificationHelper.EXTRA_TRANSACTION_ID)
    }
}
