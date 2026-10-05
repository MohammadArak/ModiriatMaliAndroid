package com.personal.financemanager.ui

import com.personal.financemanager.ui.theme.FinanceThemeTokens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransactionSplits
import com.personal.financemanager.data.TransactionTags
import com.personal.financemanager.data.TransferCategories
import com.personal.financemanager.ui.theme.FinanceSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceReviewSheet(
    transaction: TransactionEntity,
    amountsVisible: Boolean,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    onAcceptSuggestion: (String?) -> Unit,
    onSave: (String, String, String?, String?, ReviewExtras) -> Unit,
    onDelete: () -> Unit,
    alternatives: List<Pair<String, Double>> = emptyList(),
    onCreateRule: ((merchant: String, category: String) -> Unit)? = null,
    knownTags: List<String> = emptyList(),
    busy: Boolean = false
) {
    // The SMS described a transfer: the user decides whether it was a move to their own
    // account or a payment, which then takes an ordinary category.
    val transfer = TransferCategories.isTransferSource(transaction)
    var type by remember(transaction.id) {
        mutableStateOf(transaction.type)
    }
    var category by remember(transaction.id) {
        mutableStateOf(
            when {
                !transaction.category.isNullOrBlank() -> transaction.category
                transfer && transaction.suggestedCategory == TransferCategories.LEGACY -> ""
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

    val categoryOptions = remember(type, transfer) {
        CategoryCatalog.forType(type, transfer)
    }
    val cleanReason = reason.trim().takeIf { it.isNotEmpty() }
    var tags by remember(transaction.id) { mutableStateOf(TransactionTags.parse(transaction.tags)) }
    var splits by remember(transaction.id) { mutableStateOf(TransactionSplits.parse(transaction.splits)) }
    val totalToman = MoneyFormatter.toToman(transaction.amount, amountUnit.ifBlank { transaction.amountUnit })
    val splitsAllowed = type == "EXPENSE" && !TransferCategories.isOwnAccount(category.trim())
    val extras = ReviewExtras(
        tags = TransactionTags.encode(tags),
        splits = if (splitsAllowed) TransactionSplits.encode(splits) else null
    )
    val changed = type != transaction.type ||
        category.trim() != transaction.category.orEmpty().trim() ||
        cleanReason != transaction.note?.trim()?.takeIf { it.isNotEmpty() } ||
        amountUnit != transaction.amountUnit ||
        extras.tags != transaction.tags ||
        extras.splits != transaction.splits
    val canSave = category.isNotBlank() &&
        amountUnit.isNotBlank() &&
        (!splitsAllowed || splitsValid(totalToman, splits)) &&
        (transaction.status == "PENDING" || changed)

    // Open straight to full height: the half-expanded state made the long form hard to use.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            key(transaction.id) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = FinanceSpacing.sectionHorizontal)
                        .padding(bottom = 96.dp)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (transaction.status == "PENDING") {
                                    "بررسی تراکنش"
                                } else {
                                    "ویرایش تراکنش"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                if (transaction.status == "PENDING") {
                                    "اطلاعات را تأیید یا اصلاح کن؛ مورد بعدی خودکار باز می‌شود."
                                } else {
                                    "دسته، نوع، واحد مبلغ یا توضیح را اصلاح کن."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FinanceStatusPill(
                            text = if (transaction.status == "PENDING") {
                                "نیازمند بررسی"
                            } else {
                                "تأییدشده"
                            },
                            icon = if (transaction.status == "PENDING") {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            tone = if (transaction.status == "PENDING") {
                                FinanceTone.WARNING
                            } else {
                                FinanceTone.SUCCESS
                            }
                        )
                    }

                    Spacer(Modifier.height(FinanceSpacing.md))
                    TransactionDetailCard(
                        transaction = transaction,
                        amountsVisible = amountsVisible
                    )

                    if (
                        transaction.status == "PENDING" &&
                        !transaction.suggestedCategory.isNullOrBlank() &&
                        !(transfer && transaction.suggestedCategory == TransferCategories.LEGACY) &&
                        type == transaction.type
                    ) {
                        Spacer(Modifier.height(FinanceSpacing.sm))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Column(modifier = Modifier.padding(FinanceSpacing.sm)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(FinanceSpacing.xs))
                                    Text(
                                        "پیشنهاد هوشمند",
                                        modifier = Modifier.weight(1f),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    transaction.suggestionConfidence?.let { confidence ->
                                        Text(
                                            MoneyFormatter.percent(confidence * 100),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    buildString {
                                        append(transaction.suggestedCategory)
                                        transaction.suggestedReason
                                            ?.takeIf { it.isNotBlank() }
                                            ?.let { suggestedReason ->
                                                append(" · ").append(suggestedReason)
                                            }
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(Modifier.height(FinanceSpacing.xs))
                                FilledTonalButton(
                                    onClick = {
                                        if (!busy) onAcceptSuggestion(
                                            amountUnit.takeIf { it.isNotBlank() }
                                        )
                                    },
                                    enabled = !busy && amountUnit.isNotBlank(),
                                    modifier = Modifier.testTag("review-accept-suggestion")
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("پیشنهاد درست است")
                                }
                            }
                        }
                    }

                    if (!transfer) {
                        FormSectionTitle("نوع تراکنش")
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            FilterChip(
                                selected = type == "EXPENSE",
                                onClick = {
                                    type = "EXPENSE"
                                    if (category !in CategoryCatalog.forType(type)) {
                                        category = ""
                                    }
                                },
                                label = { Text("هزینه") }
                            )
                            FilterChip(
                                selected = type == "INCOME",
                                onClick = {
                                    type = "INCOME"
                                    if (category !in CategoryCatalog.forType(type)) {
                                        category = ""
                                    }
                                },
                                label = { Text("درآمد") }
                            )
                        }
                    }

                    FormSectionTitle("واحد مبلغ")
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
                            "برای ورود این تراکنش به محاسبات، واحد مبلغ را مشخص کن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Categories similar past transactions were given; most useful when the
                    // history is split (e.g. the same merchant for rides and instalments).
                    val likely = alternatives.filter { it.first in categoryOptions }.take(3)
                    if (transaction.status == "PENDING" && likely.size >= 2) {
                        FormSectionTitle("بر اساس تراکنش‌های مشابه قبلی")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(likely) { (item, share) ->
                                FilterChip(
                                    selected = category == item,
                                    onClick = { category = item },
                                    label = { Text("$item ${MoneyFormatter.percent(share * 100)}") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                    }
                                )
                            }
                        }
                    }

                    FormSectionTitle(if (transfer) "این انتقال بابت چه بود؟" else "دسته‌بندی")
                    if (transfer) {
                        Text(
                            "اگر به حساب دیگر خودت منتقل کردی «${TransferCategories.OWN_OUT}» را بزن تا در هزینه‌ها حساب نشود؛ " +
                                "اگر خرید یا پرداخت به کسی بود، دسته‌اش را انتخاب کن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(FinanceSpacing.xs))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categoryOptions) { item ->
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
                                } else {
                                    null
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(FinanceSpacing.xs))
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("دسته‌بندی یا دسته جدید") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    val merchant = transaction.merchantName?.trim()?.takeIf { it.isNotEmpty() }
                        ?: transaction.counterpartyHint?.trim().orEmpty()
                    if (onCreateRule != null && type == "EXPENSE" && merchant.isNotEmpty()) {
                        TextButton(onClick = { onCreateRule(merchant, category.trim()) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("ساخت قانون برای «${MoneyFormatter.toPersianDigits(merchant)}»")
                        }
                    }
                    if (splitsAllowed && totalToman > 0L) {
                        FormSectionTitle("تقسیم بین دسته‌ها")
                        SplitEditor(
                            totalToman = totalToman,
                            mainCategory = category.trim(),
                            categoryOptions = categoryOptions,
                            splits = splits,
                            onChange = { splits = it }
                        )
                    }
                    FormSectionTitle("برچسب‌ها")
                    TagEditor(tags = tags, knownTags = knownTags, onChange = { tags = it })
                    Spacer(Modifier.height(FinanceSpacing.sm))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("توضیح اختیاری") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp)
                    )

                    Spacer(Modifier.height(FinanceSpacing.xs))
                    TextButton(onClick = { showSmsDetails = !showSmsDetails }) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (showSmsDetails) {
                                "بستن جزئیات پیامک"
                            } else {
                                "نمایش جزئیات پیامک"
                            }
                        )
                    }
                    if (showSmsDetails) {
                        SmsDetailsCard(transaction)
                    }

                    Spacer(Modifier.height(FinanceSpacing.sm))
                    Button(
                        onClick = {
                            if (!busy && canSave) {
                                onSave(
                                    type,
                                    category.trim(),
                                    cleanReason,
                                    amountUnit,
                                    extras
                                )
                            }
                        },
                        enabled = !busy && canSave,
                        modifier = Modifier.testTag("review-save")
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            if (busy) {
                                "در حال انجام…"
                            } else if (transaction.status == "PENDING") {
                                "ثبت و تأیید"
                            } else {
                                "ذخیره تغییرات"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (transaction.status == "CONFIRMED" && !changed) {
                        Text(
                            "برای فعال‌شدن دکمه ذخیره، حداقل یک مورد را تغییر بده.",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = FinanceSpacing.xs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(FinanceSpacing.sm))
                    OutlinedButton(
                        onClick = { if (!busy) confirmDelete = true },
                        enabled = !busy,
                        modifier = Modifier.testTag("review-request-delete")
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("حذف تراکنش")
                    }
                    Text(
                        "پس از حذف یا ویرایش، امکان بازگردانی از پیام پایین صفحه وجود دارد.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = FinanceSpacing.xs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        horizontal = FinanceSpacing.sectionHorizontal,
                        vertical = FinanceSpacing.xs
                    )
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            title = { Text("حذف تراکنش؟") },
            text = {
                Text(
                    "این تراکنش از گزارش‌ها حذف می‌شود، اما بلافاصله می‌توانی آن را بازگردانی کنی."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!busy) {
                            confirmDelete = false
                            onDelete()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.testTag("review-confirm-delete").heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun TransactionDetailCard(
    transaction: TransactionEntity,
    amountsVisible: Boolean
) {
    FinanceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = Color.Transparent
    ) {
        val displayAmount = MoneyFormatter.display(
            transaction.amount,
            transaction.amountUnit
        )
        val income = transaction.type == "INCOME"
        val transfer = isTransferTransaction(transaction)
        val semantic = FinanceThemeTokens.colors
        Text(
            when {
                !amountsVisible -> MoneyFormatter.maskedToman()
                income -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, displayAmount)
                transfer -> displayAmount
                else -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, displayAmount)
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = when {
                income -> semantic.income
                transfer -> semantic.transfer
                else -> semantic.expense
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
                contentDescription = if (amountsVisible) {
                    displayAmount
                } else {
                    "مبلغ مخفی"
                }
            }
        )
        Text(
            transaction.merchantName
                ?: transaction.counterpartyHint
                ?: transaction.bankName
                ?: "تراکنش بانکی",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            buildString {
                transaction.bankName
                    ?.takeIf { it.isNotBlank() }
                    ?.let { bankName -> append(bankName).append(" · ") }
                append(
                    PersianDateFormatter.format(
                        transactionLocalDate(transaction.transactionAt)
                    )
                )
                append(" · ")
                append(PersianDateFormatter.timeLabel(transaction.transactionAt))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            transaction.accountHint?.takeIf { it.isNotBlank() }?.let { account ->
                DetailLine("حساب", account)
            }
            DetailLine("فرستنده", transaction.sender)
            DetailLine("منبع", transaction.source)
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
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun FormSectionTitle(title: String) {
    Spacer(Modifier.height(FinanceSpacing.md))
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold
    )
    Spacer(Modifier.height(4.dp))
}

/** Tags and category splits edited in the review sheet, already encoded for storage. */
internal data class ReviewExtras(val tags: String?, val splits: String?)
