package com.personal.financemanager.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSpacing

/**
 * Full-height transaction editor.
 *
 * The old sheet placed verticalScroll on an unbounded Column inside
 * ModalBottomSheet, so on some devices Compose measured the content at its full
 * height and there was no viewport left to scroll. The new layout has a bounded
 * 94% sheet, a LazyColumn with weight(1f), and a fixed action area.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceReviewSheet(
    transaction: TransactionEntity,
    amountsVisible: Boolean,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onAcceptSuggestion: (String?) -> Unit,
    onSave: (String, String, String?, String?) -> Unit,
    onDelete: () -> Unit
) {
    val transfer = isTransferTransaction(transaction)
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var category by remember(transaction.id) {
        mutableStateOf(
            when {
                transfer -> "انتقال"
                !transaction.category.isNullOrBlank() -> transaction.category
                !transaction.suggestedCategory.isNullOrBlank() -> transaction.suggestedCategory
                else -> ""
            }
        )
    }
    var reason by remember(transaction.id) {
        mutableStateOf(transaction.note ?: transaction.suggestedReason.orEmpty())
    }
    var amountUnit by remember(transaction.id) {
        mutableStateOf(
            transaction.amountUnit
                .takeIf { it == "RIAL" || it == "TOMAN" }
                .orEmpty()
        )
    }
    var showSmsDetails by rememberSaveable(transaction.id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(transaction.id) { mutableStateOf(false) }

    val categoryOptions = remember(type, transfer) { CategoryCatalog.forType(type, transfer) }
    val cleanReason = reason.trim().takeIf { it.isNotEmpty() }
    val changed = type != transaction.type ||
        category.trim() != transaction.category.orEmpty().trim() ||
        cleanReason != transaction.note?.trim()?.takeIf { it.isNotEmpty() } ||
        amountUnit != transaction.amountUnit
    val canSave = category.isNotBlank() &&
        amountUnit.isNotBlank() &&
        (transaction.status == "PENDING" || changed)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        key(transaction.id) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                ReviewSheetHeader(
                    transaction = transaction,
                    onDismiss = onDismiss
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = FinanceSpacing.md,
                        end = FinanceSpacing.md,
                        top = FinanceSpacing.md,
                        bottom = FinanceSpacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(FinanceSpacing.md)
                ) {
                    item {
                        TransactionAmountHero(
                            transaction = transaction,
                            amountsVisible = amountsVisible
                        )
                    }

                    if (
                        transaction.status == "PENDING" &&
                        !transaction.suggestedCategory.isNullOrBlank() &&
                        type == transaction.type
                    ) {
                        item {
                            SmartSuggestionCard(
                                transaction = transaction,
                                enabled = amountUnit.isNotBlank(),
                                onAccept = { onAcceptSuggestion(amountUnit.takeIf { it.isNotBlank() }) }
                            )
                        }
                    }

                    if (!transfer) {
                        item {
                            ReviewSection(
                                title = "نوع تراکنش",
                                description = "برای گزارش دقیق، درآمد و هزینه را درست مشخص کن."
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
                                ) {
                                    ReviewChoiceChip(
                                        text = "هزینه",
                                        selected = type == "EXPENSE",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            type = "EXPENSE"
                                            if (category !in CategoryCatalog.forType(type)) category = ""
                                        }
                                    )
                                    ReviewChoiceChip(
                                        text = "درآمد",
                                        selected = type == "INCOME",
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            type = "INCOME"
                                            if (category !in CategoryCatalog.forType(type)) category = ""
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        ReviewSection(
                            title = "واحد مبلغ",
                            description = if (transaction.amountUnit == "UNKNOWN") {
                                "این مورد برای ورود به محاسبات باید واحد مشخص داشته باشد."
                            } else {
                                "واحدی را انتخاب کن که پیام بانک با آن نوشته شده است."
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
                            ) {
                                ReviewChoiceChip(
                                    text = "تومان",
                                    selected = amountUnit == "TOMAN",
                                    modifier = Modifier.weight(1f),
                                    onClick = { amountUnit = "TOMAN" }
                                )
                                ReviewChoiceChip(
                                    text = "ریال",
                                    selected = amountUnit == "RIAL",
                                    modifier = Modifier.weight(1f),
                                    onClick = { amountUnit = "RIAL" }
                                )
                            }
                        }
                    }

                    item {
                        ReviewSection(
                            title = "دسته‌بندی",
                            description = "یک دسته پیشنهادی انتخاب کن یا نام دلخواه بنویس."
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(categoryOptions) { item ->
                                    FilterChip(
                                        selected = category == item,
                                        onClick = { category = item },
                                        label = { Text(item) },
                                        leadingIcon = if (category == item) {
                                            {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(FinanceSpacing.sm))
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text("دسته‌بندی") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium
                            )
                        }
                    }

                    item {
                        ReviewSection(
                            title = "یادداشت",
                            description = "اختیاری؛ برای جست‌وجو و یادگیری دسته‌بندی استفاده می‌شود."
                        ) {
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("توضیح تراکنش") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 5,
                                shape = MaterialTheme.shapes.medium
                            )
                        }
                    }

                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp
                        ) {
                            Column(modifier = Modifier.padding(FinanceSpacing.md)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(FinanceSpacing.xs))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("جزئیات پیامک", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "اطلاعات فنی و متن خام، فقط در صورت نیاز",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { showSmsDetails = !showSmsDetails }) {
                                        Text(if (showSmsDetails) "بستن" else "نمایش")
                                    }
                                }
                                if (showSmsDetails) {
                                    Spacer(Modifier.height(FinanceSpacing.sm))
                                    SmsDetailsCard(transaction)
                                }
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null)
                            Spacer(Modifier.width(FinanceSpacing.xs))
                            Text("حذف تراکنش")
                        }
                    }
                }

                ReviewActionBar(
                    pending = transaction.status == "PENDING",
                    changed = changed,
                    enabled = canSave,
                    onSave = {
                        if (canSave) {
                            onSave(
                                type,
                                if (transfer) "انتقال" else category.trim(),
                                cleanReason,
                                amountUnit
                            )
                        }
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinanceSpacing.md)
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            title = { Text("حذف تراکنش؟") },
            text = {
                Text("این تراکنش از گزارش‌ها حذف می‌شود؛ بعد از حذف همچنان فرصت بازگردانی داری.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ReviewSheetHeader(
    transaction: TransactionEntity,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.md, vertical = FinanceSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "بستن")
        }
        Spacer(Modifier.width(FinanceSpacing.xs))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (transaction.status == "PENDING") "بررسی تراکنش" else "ویرایش تراکنش",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (transaction.status == "PENDING") {
                    "اطلاعات را تأیید کن؛ بعدی خودکار باز می‌شود."
                } else {
                    "جزئیات ثبت‌شده را اصلاح کن."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FinanceStatusPill(
            text = if (transaction.status == "PENDING") "بررسی" else "تأییدشده",
            icon = if (transaction.status == "PENDING") Icons.Rounded.AutoAwesome else Icons.Rounded.CheckCircle,
            tone = if (transaction.status == "PENDING") FinanceTone.WARNING else FinanceTone.SUCCESS
        )
    }
}

@Composable
private fun TransactionAmountHero(
    transaction: TransactionEntity,
    amountsVisible: Boolean
) {
    val displayAmount = MoneyFormatter.display(transaction.amount, transaction.amountUnit)
    val title = transaction.merchantName
        ?: transaction.counterpartyHint
        ?: transaction.bankName
        ?: "تراکنش بانکی"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(FinanceSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (amountsVisible) displayAmount else MoneyFormatter.maskedToman(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics {
                        contentDescription = if (amountsVisible) displayAmount else "مبلغ مخفی"
                    }
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildString {
                        transaction.bankName?.takeIf { it.isNotBlank() }?.let { append(it).append(" · ") }
                        append(PersianDateFormatter.format(transactionLocalDate(transaction.transactionAt)))
                        append(" · ")
                        append(PersianDateFormatter.timeLabel(transaction.transactionAt))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SmartSuggestionCard(
    transaction: TransactionEntity,
    enabled: Boolean,
    onAccept: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(FinanceSpacing.xs))
                Text(
                    "پیشنهاد هوشمند",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall
                )
                transaction.suggestionConfidence?.let { confidence ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ) {
                        Text(
                            MoneyFormatter.percent(confidence * 100),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
            Text(
                buildString {
                    append(transaction.suggestedCategory)
                    transaction.suggestedReason?.takeIf { it.isNotBlank() }?.let {
                        append(" · ").append(it)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            FilledTonalButton(
                onClick = onAccept,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(FinanceSpacing.xs))
                Text("تأیید پیشنهاد")
            }
        }
    }
}

@Composable
private fun ReviewSection(
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(FinanceSpacing.md)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            content()
        }
    }
}

@Composable
private fun ReviewChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        },
        leadingIcon = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
        modifier = modifier.height(48.dp)
    )
}

@Composable
private fun ReviewActionBar(
    pending: Boolean,
    changed: Boolean,
    enabled: Boolean,
    onSave: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(
                start = FinanceSpacing.md,
                end = FinanceSpacing.md,
                top = FinanceSpacing.sm,
                bottom = FinanceSpacing.md
            )
        ) {
            Button(
                onClick = onSave,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(
                    if (pending) Icons.Rounded.CheckCircle else Icons.Rounded.Edit,
                    contentDescription = null
                )
                Spacer(Modifier.width(FinanceSpacing.xs))
                Text(if (pending) "ثبت و تأیید" else "ذخیره تغییرات")
            }
            if (!pending && !changed) {
                Text(
                    "برای ذخیره، حداقل یک مورد را تغییر بده.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SmsDetailsCard(transaction: TransactionEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(FinanceSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            transaction.accountHint?.takeIf { it.isNotBlank() }?.let { DetailLine("حساب", it) }
            DetailLine("فرستنده", transaction.sender)
            DetailLine("منبع", transaction.source)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "متن پیامک",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                transaction.rawSms.ifBlank { "متن پیامک ذخیره نشده است." },
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(5.dp))
        Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    }
}
