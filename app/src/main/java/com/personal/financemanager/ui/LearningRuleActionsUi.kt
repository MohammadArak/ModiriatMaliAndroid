package com.personal.financemanager.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.LearningRuleUndoReceipt
import com.personal.financemanager.data.UserCategoryRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Shared by both real rule entry points; rejected saves retain the user's form. */
@Composable
internal fun LearningRuleEditorDialog(
    expected: LearningRuleEntity?,
    onDismiss: () -> Unit,
    onSave: (LearningRuleEntity?, String, Long?, Long?, String, (LearningRuleUndoReceipt?) -> Unit) -> Unit,
    onSaved: (LearningRuleUndoReceipt) -> Unit,
    initialMerchant: String = "",
    initialCategory: String = ""
) {
    var error by remember(expected?.id) { mutableStateOf<String?>(null) }
    var saving by remember(expected?.id) { mutableStateOf(false) }
    val parsed = expected?.let(UserCategoryRule::from)
    UserRuleDialog(
        onDismiss = { if (!saving) onDismiss() },
        onSave = { merchant, min, max, category ->
            if (!saving) {
                saving = true; error = null
                onSave(expected, merchant, min, max, category) { receipt ->
                    saving = false
                    if (receipt != null) onSaved(receipt)
                    else error = "ذخیره انجام نشد؛ قانون را دوباره بررسی کن."
                }
            }
        },
        initialMerchant = parsed?.merchantContains ?: initialMerchant,
        initialMinToman = parsed?.minToman,
        initialMaxToman = parsed?.maxToman,
        initialCategory = expected?.category ?: initialCategory,
        editing = expected != null,
        errorMessage = error,
        saving = saving
    )
}

@Composable
internal fun LearningRuleDeletionDialog(
    expected: LearningRuleEntity,
    onDismiss: () -> Unit,
    onDelete: (LearningRuleEntity, (LearningRuleUndoReceipt?) -> Unit) -> Unit,
    onDeleted: (LearningRuleUndoReceipt) -> Unit
) {
    var error by remember(expected.id) { mutableStateOf<String?>(null) }
    var deleting by remember(expected.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text("این یادگیری فراموش شود؟") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("قاعده «${maskSensitiveSms(expected.displayValue)} ← ${expected.category}» حذف می‌شود و تراکنش‌های قبلی باقی می‌مانند.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = !deleting, onClick = {
            if (!deleting) {
                deleting = true; error = null
                onDelete(expected) { receipt ->
                    deleting = false
                    if (receipt != null) onDeleted(receipt)
                    else error = "حذف انجام نشد؛ قانون تغییر کرده یا در دسترس نیست."
                }
            }
        }) { Text("فراموش کن", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(enabled = !deleting, onClick = onDismiss) { Text("انصراف") } }
    )
}

/** The parent scope survives closing a dialog; the undo action carries the exact committed receipt. */
internal fun CoroutineScope.showLearningRuleUndo(
    snackbar: SnackbarHostState,
    message: String,
    receipt: LearningRuleUndoReceipt,
    onUndo: (LearningRuleUndoReceipt, (Boolean) -> Unit) -> Unit
): kotlinx.coroutines.Job {
    val parentScope = this
    return parentScope.launch {
        val result = snackbar.showSnackbar(message, actionLabel = "بازگردانی", duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) onUndo(receipt) { restored ->
            if (!restored) parentScope.launch { snackbar.showSnackbar("قانون تغییر کرده؛ بازگردانی انجام نشد.") }
        }
    }
}

