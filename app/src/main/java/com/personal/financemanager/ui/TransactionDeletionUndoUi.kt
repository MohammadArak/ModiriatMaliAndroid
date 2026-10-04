package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun TransactionDeletionUndoBanner(busy: Boolean, onUndo: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        .testTag("transaction-deletion-undo-banner"),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.padding(12.dp)) {
            Text("آخرین حذف قابل بازگردانی است", style = MaterialTheme.typography.titleSmall)
            Text("بازگردانی فقط برای آخرین حذف است و پس از بستن برنامه هم می‌ماند؛ تغییر اطلاعات رکورد می‌تواند آن را لغو کند.",
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onUndo, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("transaction-deletion-undo")) {
                Text(if (busy) "در حال انجام…" else "بازگردانی آخرین حذف")
            }
        }
    }
}
