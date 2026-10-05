package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.personal.financemanager.data.SmsPatternDraft
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternUndoReceipt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun SmsPatternEditor(
    request: PatternEditorRequest,
    onDismiss: () -> Unit,
    onSave: (SmsPatternEntity?, SmsPatternDraft, (SmsPatternUndoReceipt?) -> Unit) -> Unit,
    onSaved: (SmsPatternUndoReceipt) -> Unit
) {
    var saving by remember(request) { mutableStateOf(false) }
    var error by remember(request) { mutableStateOf<String?>(null) }
    FinancePatternEditorSheet(
        request = request, onDismiss = { if (!saving) onDismiss() },
        saving = saving, errorMessage = error,
        onSave = { draft ->
            if (!saving) {
                saving = true; error = null
                onSave(request.expected, draft) { receipt ->
                    saving = false
                    if (receipt != null) onSaved(receipt)
                    else error = "ذخیره انجام نشد؛ الگو را دوباره بررسی و باز کن."
                }
            }
        }
    )
}

@Composable
internal fun SmsPatternDeletionDialog(
    expected: SmsPatternEntity,
    onDismiss: () -> Unit,
    onDelete: (SmsPatternEntity, (SmsPatternUndoReceipt?) -> Unit) -> Unit,
    onDeleted: (SmsPatternUndoReceipt) -> Unit
) {
    var deleting by remember(expected) { mutableStateOf(false) }
    var error by remember(expected) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text("حذف الگوی «" + maskSensitiveSms(expected.name) + "»؟") },
        text = { Column {
            Text("تراکنش‌های قبلی باقی می‌مانند. پس از حذف، چند ثانیه فرصت بازگردانی داری.")
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = {
            TextButton(enabled = !deleting, onClick = {
                if (!deleting) {
                    deleting = true; error = null
                    onDelete(expected) { receipt ->
                        deleting = false
                        if (receipt != null) onDeleted(receipt)
                        else error = "حذف انجام نشد؛ الگو تغییر کرده یا در دسترس نیست."
                    }
                }
            }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(enabled = !deleting, onClick = onDismiss) { Text("انصراف") } }
    )
}

internal fun CoroutineScope.showSmsPatternUndo(
    snackbar: SnackbarHostState,
    message: String,
    receipt: SmsPatternUndoReceipt,
    onUndo: (SmsPatternUndoReceipt, (Boolean) -> Unit) -> Unit
) = launch {
    val parentScope = this@showSmsPatternUndo
    if (snackbar.showSnackbar(message, "بازگردانی", duration = SnackbarDuration.Long) ==
        SnackbarResult.ActionPerformed) {
        onUndo(receipt) { restored ->
            if (!restored) parentScope.launch {
                snackbar.showSnackbar("الگو تغییر کرده؛ بازگردانی انجام نشد.")
            }
        }
    }
}

