package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinanceDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Open on IO before creating repositories; a failed unlock must never replace user data. */
@Composable
internal fun FinanceDatabaseGate(
    openDatabase: (suspend () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current.applicationContext
    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        try {
            if (openDatabase != null) {
                openDatabase()
            } else {
                withContext(Dispatchers.IO) {
                    FinanceDatabase.get(context).openHelper.writableDatabase
                }
            }
            ready = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    if (ready) {
        content()
    } else {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
            ) {
                if (failed) {
                    Text("اطلاعات مالی باز نشد", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "اطلاعات و کلیدهای ذخیره‌شده حفظ شده‌اند. دستگاه را بازگشایی کن و دوباره تلاش کن. اگر مشکل ادامه داشت، برنامه را حذف نکن و داده‌های آن را پاک نکن.",
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = { attempt++ }) { Text("تلاش دوباره") }
                } else {
                    CircularProgressIndicator()
                    Text("در حال بازکردن امن اطلاعات")
                }
            }
        }
    }
}
