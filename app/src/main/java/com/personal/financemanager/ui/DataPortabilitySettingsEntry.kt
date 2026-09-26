package com.personal.financemanager.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.financemanager.export.FinanceDataPortability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class BackupDialogMode { CREATE, RESTORE }

@Composable
internal fun DataPortabilitySettingsEntry() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var dialogMode by remember { mutableStateOf<BackupDialogMode?>(null) }
    var selectedRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val secret = passphrase.toCharArray()
            scope.launch {
                busy = true
                status = try {
                    FinanceDataPortability.exportEncryptedBackup(context, uri, secret).message
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    "ساخت پشتیبان انجام نشد: ${error.message ?: "خطای ناشناخته"}"
                } finally {
                    secret.fill('\u0000')
                    busy = false
                    passphrase = ""
                    confirmPassphrase = ""
                }
            }
        } else {
            passphrase = ""
            confirmPassphrase = ""
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            dialogMode = BackupDialogMode.RESTORE
            selectedRestoreUri = uri
            passphrase = ""
            confirmPassphrase = ""
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = try {
                    FinanceDataPortability.exportTransactionsCsv(context, uri).message
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    "خروجی CSV ساخته نشد: ${error.message ?: "خطای ناشناخته"}"
                } finally {
                    busy = false
                }
            }
        }
    }

    fun runBackupAction() {
        when (dialogMode ?: return) {
            BackupDialogMode.CREATE -> {
                dialogMode = null
                backupLauncher.launch("ModiriatMali-${LocalDate.now()}.mfb")
            }
            BackupDialogMode.RESTORE -> {
                val uri = selectedRestoreUri ?: return
                val secret = passphrase.toCharArray()
                scope.launch {
                    busy = true
                    status = try {
                        FinanceDataPortability.restoreEncryptedBackup(context, uri, secret).message
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        "بازیابی انجام نشد؛ رمز یا فایل پشتیبان را بررسی کن. ${error.message.orEmpty()}".trim()
                    } finally {
                        secret.fill('\u0000')
                        busy = false
                        dialogMode = null
                        selectedRestoreUri = null
                        passphrase = ""
                        confirmPassphrase = ""
                    }
                }
            }
        }
    }

    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = com.personal.financemanager.ui.theme.FinanceSpacing.pageHorizontal)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("پشتیبان و خروجی", style = MaterialTheme.typography.titleSmall)
            Text(
                "پشتیبان رمزگذاری‌شده برای انتقال داده‌ها و CSV برای استفاده در اکسل. متن خام پیامک و کلید سرور وارد پشتیبان نمی‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !busy,
                    onClick = {
                        dialogMode = BackupDialogMode.CREATE
                        selectedRestoreUri = null
                        passphrase = ""
                        confirmPassphrase = ""
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("ساخت پشتیبان") }
                OutlinedButton(
                    enabled = !busy,
                    onClick = { restoreLauncher.launch(arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")) },
                    modifier = Modifier.weight(1f)
                ) { Text("بازیابی") }
            }
            OutlinedButton(
                enabled = !busy,
                onClick = { csvLauncher.launch("ModiriatMali-transactions-${LocalDate.now()}.csv") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("خروجی CSV تراکنش‌ها") }
            status?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (dialogMode != null) {
        val isCreate = dialogMode == BackupDialogMode.CREATE
        val validPassphrase = passphrase.length >= 8 && (!isCreate || passphrase == confirmPassphrase)
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    dialogMode = null
                    selectedRestoreUri = null
                    passphrase = ""
                    confirmPassphrase = ""
                }
            },
            title = { Text(if (isCreate) "رمز پشتیبان" else "بازیابی پشتیبان") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isCreate)
                            "این رمز داخل برنامه ذخیره نمی‌شود. برای بازیابی در آینده به همین رمز نیاز داری."
                        else
                            "بازیابی، داده‌های مالی فعلی را با محتوای Backup جایگزین می‌کند. متن خام پیامک بازیابی نمی‌شود."
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("رمز پشتیبان") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isCreate) {
                        OutlinedTextField(
                            value = confirmPassphrase,
                            onValueChange = { confirmPassphrase = it },
                            label = { Text("تکرار رمز") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (passphrase.isNotEmpty() && passphrase.length < 8) {
                        Text("رمز باید حداقل ۸ نویسه باشد", color = MaterialTheme.colorScheme.error)
                    } else if (isCreate && confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase) {
                        Text("دو رمز یکسان نیستند", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = validPassphrase && !busy, onClick = ::runBackupAction) {
                    Text(if (isCreate) "رمزگذاری و ذخیره" else "بازیابی و جایگزینی")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        dialogMode = null
                        selectedRestoreUri = null
                        passphrase = ""
                        confirmPassphrase = ""
                    }
                ) { Text("انصراف") }
            }
        )
    }
}
