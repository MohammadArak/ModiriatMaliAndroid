package com.personal.financemanager.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity

/** The same callbacks serve touch, keyboard and accessibility actions. */
@Composable
internal fun TransactionActionsMenu(id: String, onDetails: () -> Unit, onRequestDelete: () -> Unit) {
    var expanded by remember(id) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
        Box {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-actions-$id")
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("گزینه‌های تراکنش")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("جزئیات و ویرایش") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-details-$id"),
                    onClick = { expanded = false; onDetails() }
                )
                DropdownMenuItem(
                    text = { Text("حذف تراکنش", color = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-request-delete-$id"),
                    onClick = { expanded = false; onRequestDelete() }
                )
            }
        }
    }
}

@Composable
internal fun TransactionDeleteConfirmation(
    transaction: TransactionEntity,
    amountsVisible: Boolean,
    changed: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف این تراکنش؟") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(transaction.merchantName?.takeIf { it.isNotBlank() } ?: transaction.category ?: "تراکنش")
                Text(PersianDateFormatter.dateTimeLabel(transaction.transactionAt))
                Text(if (amountsVisible) MoneyFormatter.display(transaction.amount, transaction.amountUnit)
                    else MoneyFormatter.maskedToman(), modifier = Modifier.testTag("transaction-delete-amount"))
                Text(if (changed) "اطلاعات تراکنش تغییر کرده است. ابتدا اطلاعات جدید را تأیید کن و سپس دربارهٔ حذف تصمیم بگیر."
                    else "پس از حذف، گزینهٔ برگشت در پیام پایین صفحه در دسترس است.")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-delete-cancel")) {
                Text("انصراف")
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp).testTag("transaction-delete-confirm")) {
                Text(if (changed) "تأیید اطلاعات جدید" else "حذف تراکنش", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}
