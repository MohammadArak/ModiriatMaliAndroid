
package com.personal.financemanager.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.personal.financemanager.security.PrivacySettingsActivity

@Composable
internal fun PrivacySecuritySettingsEntry() {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { context.startActivity(Intent(context, PrivacySettingsActivity::class.java)) },
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("امنیت و حریم خصوصی", style = MaterialTheme.typography.titleMedium)
            Text(
                "قفل برنامه، اسکرین‌شات، متن خام پیامک و وضعیت همگام‌سازی",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
