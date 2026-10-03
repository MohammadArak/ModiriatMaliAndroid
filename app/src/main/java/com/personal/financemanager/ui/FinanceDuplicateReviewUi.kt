package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.DuplicateCandidate
import com.personal.financemanager.data.DuplicateEvidence
import com.personal.financemanager.data.DuplicateReviewReport
import com.personal.financemanager.data.TransactionEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceDuplicateReviewSheet(report: DuplicateReviewReport, amountsVisible: Boolean, busy: Boolean,
    canUndo: Boolean, onUndo: () -> Unit, onDismiss: () -> Unit,
    onKeepBoth: (DuplicateCandidate) -> Unit, onRemove: (DuplicateCandidate, String) -> Unit,
    onOpen: (TransactionEntity) -> Unit, onReset: () -> Unit,
    snackbarHostState: SnackbarHostState? = null) {
    var removal by remember { mutableStateOf<Pair<DuplicateCandidate, TransactionEntity>?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Box(Modifier.fillMaxWidth()) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("بررسی تکراری‌های قدیمی", style = MaterialTheme.typography.titleLarge)
                    Text("این‌ها احتمال تکرارند؛ دو خرید واقعی می‌توانند شبیه باشند. هیچ موردی خودکار حذف نمی‌شود.")
                    Text("«حفظ هر دو» فقط بررسی این دو نسخه را روی همین گوشی می‌بندد. با تغییر رکورد، دوباره بررسی می‌شوند.",
                        style = MaterialTheme.typography.bodySmall)
                    if (canUndo) OutlinedButton(onClick = onUndo, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("بازگردانی آخرین حذف در این نشست")
                    }
                    TextButton(onClick = onReset, enabled = !busy) { Text("بررسی دوباره موارد حفظ‌شده") }
                    if (report.truncated) Text("سقف بررسی پر شده؛ پس از رسیدگی به این موارد دوباره بررسی کن.", color = MaterialTheme.colorScheme.error)
                    if (report.candidates.isEmpty()) Text("در محدودهٔ بررسی، مورد مشکوکِ بررسی‌نشده‌ای پیدا نشد.")
                }
            }
            items(report.candidates, key = { it.decisionKey }) { candidate ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(when (candidate.evidence) {
                            DuplicateEvidence.SENT_RECEIVED_TIME -> "دلیل شباهت: زمان دریافت یکسان و اختلاف زمان ارسال/دریافت"
                            DuplicateEvidence.SAME_MESSAGE -> "دلیل شباهت: متن پیام، حساب و مبلغ یکسان در زمان نزدیک"
                            DuplicateEvidence.SAME_BALANCE -> "دلیل شباهت: حساب، مبلغ و ماندهٔ پس از تراکنش یکسان در زمان نزدیک"
                        }, style = MaterialTheme.typography.labelLarge)
                        listOf(candidate.first, candidate.second).forEachIndexed { index, row ->
                            DuplicateRecordDetails(row, index + 1, amountsVisible)
                            OutlinedButton(onClick = { onOpen(row) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Text("جزئیات و ویرایش نسخهٔ ${MoneyFormatter.toPersianDigits((index + 1).toString())}")
                            }
                            TextButton(onClick = { removal = candidate to row }, enabled = !busy) {
                                Text("حذف نسخهٔ ${MoneyFormatter.toPersianDigits((index + 1).toString())}", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        Button(onClick = { onKeepBoth(candidate) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("حفظ هر دو") }
                    }
                }
            }
        }
        snackbarHostState?.let { host ->
            SnackbarHost(hostState = host, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        }
    }
    removal?.let { (candidate, row) ->
        AlertDialog(onDismissRequest = { removal = null }, title = { Text("حذف همین نسخه؟") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DuplicateRecordDetails(row, if (row.id == candidate.first.id) 1 else 2, amountsVisible)
                Text("نسخهٔ دیگر تغییری نمی‌کند. یادداشت و برچسب‌های این نسخه به دیگری منتقل نمی‌شوند؛ در رکورد حذف‌شده باقی می‌مانند. حذف قابل بازگردانی و همگام‌سازی است. موارد متصل به اقساط یا پیام تکمیلی باید در مسیر مربوط بررسی شوند.")
            } },
            confirmButton = { TextButton(onClick = { removal = null; onRemove(candidate, row.id) }, enabled = !busy) { Text("حذف همین نسخه") } },
            dismissButton = { TextButton(onClick = { removal = null }) { Text("انصراف") } })
    }
}

@Composable
private fun DuplicateRecordDetails(row: TransactionEntity, number: Int, visible: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("نسخهٔ ${MoneyFormatter.toPersianDigits(number.toString())} · ${if (row.status == "CONFIRMED") "تأییدشده" else "منتظر بررسی"}",
            style = MaterialTheme.typography.titleSmall)
        Text(if (visible) MoneyFormatter.fullToman(MoneyFormatter.toToman(row.amount, row.amountUnit)) else "مبلغ مخفی است")
        Text("${row.bankName.orEmpty()} · ${row.accountHint.orEmpty()}")
        Text("زمان ثبت مالی: ${PersianDateFormatter.dateTimeLabel(row.transactionAt)}", style = MaterialTheme.typography.bodySmall)
        Text("زمان دریافت: ${PersianDateFormatter.dateTimeLabel(row.receivedAt)}", style = MaterialTheme.typography.bodySmall)
        Text("دسته: ${row.category ?: "انتخاب نشده"} · ${if (row.source == "SMS_IMPORT") "خواندن تاریخچه" else "پیامک جدید"}")
        if (!row.note.isNullOrBlank()) Text("یادداشت: ${row.note}")
        if (!row.tags.isNullOrBlank()) Text("برچسب‌ها: ${row.tags}")
        if (!row.splits.isNullOrBlank()) Text("تقسیم مبلغ دارد؛ جزئیات را پیش از انتخاب بررسی کن")
        if (row.contextKind != null || row.feeAmount != null) Text("پیام تکمیلی یا کارمزد متصل دارد")
    }
}
