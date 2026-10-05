package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.financemanager.sms.SmsInboxReport

@Composable
internal fun SmsImportPreviewDialog(report: SmsInboxReport, rangeLabel: String,
    onConfirm: () -> Unit, onDismiss: () -> Unit, onReviewUnknown: () -> Unit) {
    fun digits(number: Int) = MoneyFormatter.toPersianDigits(number.toString())
    AlertDialog(onDismissRequest = onDismiss, title = { Text("پیش‌نمایش خواندن پیامک‌ها") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(rangeLabel, style = MaterialTheme.typography.bodySmall)
                Text("${digits(report.scanned)} پیامک بررسی شد؛ هنوز تراکنشی ثبت نشده است.")
                Text("تراکنش جدید: ${digits(report.newTransactions)}")
                Text("قبلاً ثبت‌شده یا تکراری در صندوق: ${digits(report.duplicateTransactions)}")
                Text("پیام تکمیلی: ${digits(report.contextMessages)}")
                Text("نیازمند بررسی: ${digits(report.unrecognizedMessages)}")
                Text("پیام مستثنا یا امنیتی: ${digits(report.ignoredMessages)}؛ غیرمالی: ${digits(report.skippedNonFinancial)}")
                if (report.truncated) Text("سقف بررسی پر شده؛ این پیش‌نمایش فقط بخشی از بازه است. برای بررسی کامل، بازه را کوتاه‌تر کن.",
                    color = MaterialTheme.colorScheme.error)
                Text("فقط پیام‌های شناسایی‌شده ثبت می‌شوند. پیام‌های تکمیلی ممکن است به تراکنش موجود وصل شوند. تعداد نهایی با کنترل دوبارهٔ رکوردهای موجود مشخص می‌شود.",
                    style = MaterialTheme.typography.bodySmall)
                if (report.unrecognizedMessages > 0) TextButton(onClick = onReviewUnknown) { Text("بررسی پیام‌های نامشخص") }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = report.newTransactions > 0 || report.contextMessages > 0) {
                Text("تأیید و پردازش همین پیامک‌ها")
            }
        }, dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } })
}
