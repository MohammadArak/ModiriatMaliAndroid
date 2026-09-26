package com.personal.financemanager.ui

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.financemanager.security.PrivacySettingsActivity
import com.personal.financemanager.ui.theme.FinanceSpacing

@Composable
internal fun PrivacySecuritySettingsEntry() {
    val context = LocalContext.current
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = { context.startActivity(Intent(context, PrivacySettingsActivity::class.java)) }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(icon = Icons.Rounded.Shield, contentDescription = null)
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("امنیت و حریم خصوصی", style = MaterialTheme.typography.titleSmall)
                Text(
                    "قفل برنامه، اسکرین‌شات، متن خام پیامک و وضعیت همگام‌سازی",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
