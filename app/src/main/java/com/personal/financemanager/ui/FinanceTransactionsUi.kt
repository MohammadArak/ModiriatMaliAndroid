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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun FinanceTransactionListScreen(
    rows: List<TransactionEntity>,
    pendingRows: List<TransactionEntity>,
    reviewOnly: Boolean,
    onReviewModeChange: (Boolean) -> Unit,
    onClick: (TransactionEntity) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("ALL") }
    val baseRows = if (reviewOnly) pendingRows else rows
    val visibleRows = remember(baseRows, query, typeFilter) {
        val normalizedQuery = query.trim()
        baseRows.filter { tx ->
            val isTransfer = tx.type == "TRANSFER" || tx.contextKind == "TRANSFER"
            val typeMatches = when (typeFilter) {
                "EXPENSE" -> tx.type == "EXPENSE" && !isTransfer
                "INCOME" -> tx.type == "INCOME" && !isTransfer
                "TRANSFER" -> isTransfer
                else -> true
            }
            val queryMatches = normalizedQuery.isBlank() || listOfNotNull(
                tx.merchantName,
                tx.bankName,
                tx.category,
                tx.suggestedCategory,
                tx.note,
                tx.accountHint,
                tx.rawSms
            ).any { it.contains(normalizedQuery, ignoreCase = true) }
            typeMatches && queryMatches
        }
    }
    val grouped = visibleRows.groupBy { transactionDayKey(it.transactionAt) }
    val visibleIncome = visibleRows
        .filter { it.type == "INCOME" && it.contextKind != "TRANSFER" }
        .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
    val visibleExpense = visibleRows
        .filter { it.type == "EXPENSE" && it.contextKind != "TRANSFER" }
        .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }

    Column(modifier = Modifier.fillMaxSize()) {
        FinanceHeader(
            if (reviewOnly) "بررسی تراکنش‌ها" else "تراکنش‌ها",
            if (reviewOnly) "مواردی که هنوز به تأیید تو نیاز دارند" else "همه ورود و خروج‌ها، مرتب و قابل جست‌وجو"
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("جست‌وجوی تراکنش، بانک یا دسته...") },
            shape = RoundedCornerShape(18.dp)
        )

        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            item {
                FilterChip(
                    selected = typeFilter == "ALL",
                    onClick = { typeFilter = "ALL" },
                    label = { Text("همه نوع‌ها") }
                )
            }
            item {
                FilterChip(
                    selected = reviewOnly,
                    onClick = { onReviewModeChange(!reviewOnly) },
                    label = { Text("نیازمند بررسی · ${MoneyFormatter.toPersianDigits(pendingRows.size.toString())}") },
                    leadingIcon = if (reviewOnly) {
                        { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp)) }
                    } else null
                )
            }
            item {
                FilterChip(
                    selected = typeFilter == "EXPENSE",
                    onClick = { typeFilter = if (typeFilter == "EXPENSE") "ALL" else "EXPENSE" },
                    label = { Text("هزینه") }
                )
            }
            item {
                FilterChip(
                    selected = typeFilter == "INCOME",
                    onClick = { typeFilter = if (typeFilter == "INCOME") "ALL" else "INCOME" },
                    label = { Text("درآمد") }
                )
            }
            item {
                FilterChip(
                    selected = typeFilter == "TRANSFER",
                    onClick = { typeFilter = if (typeFilter == "TRANSFER") "ALL" else "TRANSFER" },
                    label = { Text("انتقال") }
                )
            }
        }

        TransactionSummaryStrip(visibleIncome, visibleExpense)

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${MoneyFormatter.toPersianDigits(visibleRows.size.toString())} مورد",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (query.isNotBlank() || typeFilter != "ALL" || reviewOnly) {
                Text(
                    "پاک کردن فیلترها",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable {
                        query = ""
                        typeFilter = "ALL"
                        onReviewModeChange(false)
                    }
                )
            }
        }

        if (visibleRows.isEmpty()) {
            FinanceEmptyState(
                when {
                    query.isNotBlank() || typeFilter != "ALL" -> "تراکنشی با این فیلتر پیدا نشد"
                    reviewOnly -> "همه تراکنش‌ها بررسی شده‌اند"
                    else -> "هنوز تراکنشی نداریم"
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                grouped.forEach { (dayKey, dayRows) ->
                    item(key = "day-$dayKey") {
                        Text(
                            transactionDayLabel(dayKey),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(dayRows, key = { it.id }) { tx ->
                        FinanceTransactionRow(tx, Modifier.clickable { onClick(tx) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionSummaryStrip(incomeToman: Long, expenseToman: Long) {
    val semantic = FinanceThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
            color = semantic.successContainer
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                Text(
                    "ورودی فیلترشده",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.onSuccessContainer.copy(alpha = 0.78f)
                )
                Text(
                    MoneyFormatter.compactToman(incomeToman),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = semantic.onSuccessContainer
                )
            }
        }
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                Text(
                    "خروجی فیلترشده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.78f)
                )
                Text(
                    MoneyFormatter.compactToman(expenseToman),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

private fun transactionDayKey(timestamp: Long): LocalDate =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()

private fun transactionDayLabel(date: LocalDate): String {
    val today = LocalDate.now(ZoneId.systemDefault())
    return when (date) {
        today -> "امروز"
        today.minusDays(1) -> "دیروز"
        else -> PersianDateFormatter.format(date)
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
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        tx.merchantName ?: tx.bankName ?: "تراکنش بانکی",
                                        style = MaterialTheme.typography.labelSmall,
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
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "${tx.suggestedCategory.orEmpty()} · اطمینان ${MoneyFormatter.percent((tx.suggestionConfidence ?: 0.0) * 100)}",
                                    style = MaterialTheme.typography.bodySmall,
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
    onAcceptSuggestion: (String?) -> Unit,
    onSave: (String, String?, String?) -> Unit
) {
    var category by remember(transaction.id) {
        mutableStateOf(transaction.suggestedCategory ?: transaction.category.orEmpty())
    }
    var reason by remember(transaction.id) {
        mutableStateOf(transaction.suggestedReason ?: transaction.note.orEmpty())
    }
    var amountUnit by remember(transaction.id) {
        mutableStateOf(transaction.amountUnit.takeIf { it == "RIAL" || it == "TOMAN" }.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "این تراکنش بابت چی بود؟",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Text(
                MoneyFormatter.display(transaction.amount, transaction.amountUnit),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                transaction.merchantName
                    ?: transaction.counterpartyHint
                    ?: transaction.bankName.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                buildString {
                    transaction.bankName?.takeIf { it.isNotBlank() }?.let { append(it).append(" · ") }
                    append(PersianDateFormatter.format(transactionDayKey(transaction.transactionAt)))
                    append(" · ")
                    append(PersianDateFormatter.timeLabel(transaction.transactionAt))
                },
                style = MaterialTheme.typography.bodySmall,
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
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            "${transaction.suggestedCategory} · ${transaction.suggestedReason.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(onClick = { onAcceptSuggestion(amountUnit.takeIf { it.isNotBlank() }) }, enabled = amountUnit.isNotBlank()) {
                            Text("همین درسته")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("واحد مبلغ", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterChip(
                    selected = amountUnit == "RIAL",
                    onClick = { amountUnit = "RIAL" },
                    label = { Text("ریال") }
                )
                FilterChip(
                    selected = amountUnit == "TOMAN",
                    onClick = { amountUnit = "TOMAN" },
                    label = { Text("تومان") }
                )
            }
            if (transaction.amountUnit == "UNKNOWN" && amountUnit.isBlank()) {
                Text(
                    "برای ورود این تراکنش به محاسبات مالی، واحد مبلغ را مشخص کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CategoryCatalog.forTransaction(transaction)) { item ->
                    FilterChip(
                        selected = category == item,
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
                    if (category.isNotBlank() && amountUnit.isNotBlank()) {
                        onSave(
                            category,
                            reason.takeIf { it.isNotBlank() },
                            amountUnit
                        )
                    }
                },
                enabled = category.isNotBlank() && amountUnit.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("ثبت و تأیید", fontWeight = FontWeight.Bold)
            }
            Text(
                "اگر دسته را اصلاح کنی، برنامه این انتخاب را برای تراکنش‌های مشابه یاد می‌گیرد.",
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
