package com.personal.financemanager.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Independent of save/undo snackbars and contains no financial or server-specific data. */
@Composable
internal fun FinanceSyncRetryBanner(visible: Boolean, busy: Boolean, onRetry: () -> Unit) {
    if (!visible) return
    Surface(modifier = Modifier.fillMaxWidth().testTag("sync-scheduling-retry-banner"),
        color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text("اطلاعات ذخیره شده‌اند؛ شروع همگام‌سازی تأیید نشد.",
                style = MaterialTheme.typography.bodyMedium)
            Text("اطلاعات در صف می‌مانند. تلاش دوباره فقط همگام‌سازی را درخواست می‌کند.",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { if (!busy) onRetry() }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sync-scheduling-retry")) {
                Text(if (busy) "در حال درخواست…" else "تلاش دوباره برای همگام‌سازی")
            }
        }
    }
}
