package com.personal.financemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.financemanager.data.TransactionEntity

@Composable
internal fun FinanceTransactionListScreen(
    rows: List<TransactionEntity>,
    pendingRows: List<TransactionEntity>,
    reviewOnly: Boolean,
    onReviewModeChange: (Boolean) -> Unit,
    onClick: (TransactionEntity) -> Unit
) {
    val visibleRows = if (reviewOnly) pendingRows else rows
    Column(modifier = Modifier.fillMaxSize()) {
        FinanceHeader(
            if (reviewOnly) "بررسی تراکنش‌ها" else "تراکنش‌ها",
            if (reviewOnly) "حدس برنامه را تأیید یا اصلاح کن" else "تمام ورود و خروج‌های ثبت‌شده"
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (reviewOnly) "ØªØ±Ø§Ú©Ù†Ø´â€ŒÙ‡Ø§ÛŒ Ù†ÛŒØ§Ø²Ù…Ù†Ø¯ ØªØ£ÛŒÛŒØ¯"
                        else "ØªÙ…Ø§Ù… ØªØ±Ø§Ú©Ù†Ø´â€ŒÙ‡Ø§",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "${MoneyFormatter.toPersianDigits(visibleRows.size.toString())} Ù…ÙˆØ±Ø¯ Ù‚Ø§Ø¨Ù„ Ù†Ù…Ø§ÛŒØ´",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (pendingRows.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            MoneyFormatter.toPersianDigits(pendingRows.size.toString()),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            item {
                AssistChip(
                    onClick = { onReviewModeChange(false) },
                    label = { Text("همه") },
                    leadingIcon = if (!reviewOnly) {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    } else null
                )
            }
            item {
                AssistChip(
                    onClick = { onReviewModeChange(true) },
                    label = { Text("نیازمند بررسی (${MoneyFormatter.toPersianDigits(pendingRows.size.toString())})") },
                    leadingIcon = if (reviewOnly) {
                        { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    } else null
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (visibleRows.isEmpty()) {
            FinanceEmptyState(if (reviewOnly) "همه تراکنش‌ها بررسی شده‌اند" else "هنوز تراکنشی نداریم")
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                items(visibleRows, key = { it.id }) { tx ->
                    FinanceTransactionRow(tx, Modifier.clickable { onClick(tx) })
                }
            }
        }
    }
}

@Composable
internal fun FinanceReviewListScreen(
    rows: List<TransactionEntity>,
    onClick: (TransactionEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        FinanceHeader("بررسی", "حدس برنامه را تأیید یا اصلاح کن")
        if (rows.isEmpty()) {
            FinanceEmptyState("همه تراکنش‌ها بررسی شده‌اند")
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                items(rows, key = { it.id }) { tx ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .clickable { onClick(tx) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        MoneyFormatter.display(tx.amount, tx.amountUnit),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        tx.merchantName ?: tx.bankName ?: "تراکنش بانکی",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssistChip(
                                    onClick = { onClick(tx) },
                                    label = { Text("بررسی") }
                                )
                            }
                            tx.suggestedReason?.let { reason ->
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider()
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        "حدس: $reason",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "${tx.suggestedCategory.orEmpty()} · اطمینان ${MoneyFormatter.percent((tx.suggestionConfidence ?: 0.0) * 100)}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceReviewSheet(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onAcceptSuggestion: () -> Unit,
    onSave: (String, String?) -> Unit
) {
    var category by remember(transaction.id) {
        mutableStateOf(transaction.suggestedCategory ?: transaction.category.orEmpty())
    }
    var reason by remember(transaction.id) {
        mutableStateOf(transaction.suggestedReason ?: transaction.note.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Text(
                "این تراکنش بابت چی بود؟",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                MoneyFormatter.display(transaction.amount, transaction.amountUnit),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                transaction.merchantName
                    ?: transaction.counterpartyHint
                    ?: transaction.bankName.orEmpty(),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (transaction.suggestedCategory != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("پیشنهاد هوشمند", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            transaction.suggestionConfidence?.let {
                                Text(
                                    MoneyFormatter.percent(it * 100),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            "${transaction.suggestedCategory} · ${transaction.suggestedReason.orEmpty()}",
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(onClick = onAcceptSuggestion) {
                            Text("همین درسته")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CategoryCatalog.forTransaction(transaction)) { item ->
                    AssistChip(
                        onClick = { category = item },
                        label = { Text(item) },
                        leadingIcon = if (category == item) {
                            {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("دسته‌بندی (یا دسته جدید)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("علت / توضیح") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (category.isNotBlank()) {
                        onSave(category, reason.takeIf { it.isNotBlank() })
                    }
                },
                enabled = category.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("ثبت و تأیید", fontWeight = FontWeight.Bold)
            }
            Text(
                "اگر دسته را اصلاح کنی، برنامه این انتخاب را برای تراکنش‌های مشابه یاد می‌گیرد.",
                modifier = Modifier.padding(top = 8.dp),
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
