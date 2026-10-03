package com.personal.financemanager.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.UnknownSmsReviewEntity

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnknownSmsReviewCard(row: UnknownSmsReviewEntity, busy: Boolean,
    onCreatePattern: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    var revealed by remember(row.dedupeKey, row.rawSms) { mutableStateOf(false) }
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(maskSensitiveSms(row.sender).ifBlank { "فرستنده نامشخص" },
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(PersianDateFormatter.dateTimeLabel(row.smsTimestamp), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        if (row.rawSms.isBlank()) {
            Text("متن پیامک طبق تنظیمات حریم خصوصی نگهداری نشده یا پاک شده است؛ بررسی مجدد از صندوق پیامک انجام می‌شود.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            Text(if (revealed) row.rawSms else maskSensitiveSms(row.rawSms),
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { revealed = !revealed }, enabled = !busy) {
                Text(if (revealed) "پنهان کردن متن" else "نمایش متن")
            }
        }
        val reason = com.personal.financemanager.parser.SmsProcessingReason.entries.firstOrNull { it.name == row.reason }
            ?: com.personal.financemanager.parser.SmsProcessingReason.NO_MATCH
        Text(smsReasonTitle(reason), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        Text(smsReasonGuidance(reason), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilledTonalButton(onClick = onCreatePattern, enabled = !busy && row.rawSms.isNotBlank()) { Text("ساخت الگو") }
            OutlinedButton(onClick = onRetry, enabled = !busy && row.rawSms.isNotBlank()) { Text("بررسی دوباره") }
            TextButton(onClick = onDismiss, enabled = !busy) { Text("حذف از صف") }
        }
    }
}
