package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** This screen uses no database-backed ViewModel and offers no destructive reset. */
@Composable
internal fun DatabaseUnavailableScreen(failed: Boolean, onRetry: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
        ) {
            Text(
                if (failed) "دسترسی به اطلاعات فعلاً ممکن نیست" else "در حال آماده‌سازی اطلاعات",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            if (failed) {
                Text(
                    "برای محافظت از اطلاعات، دسترسی به داده‌ها متوقف شده است. دوباره تلاش کنید؛ اگر مشکل ادامه داشت، برنامه را به‌روزرسانی کنید یا دستگاه را راه‌اندازی مجدد کنید.",
                    textAlign = TextAlign.Center
                )
                Text(
                    "پس از رفع مشکل، پیامک‌های جاافتاده را دوباره وارد کنید.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onRetry) { Text("تلاش مجدد") }
            } else CircularProgressIndicator()
        }
    }
}
