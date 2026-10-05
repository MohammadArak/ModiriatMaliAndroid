package com.personal.financemanager.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.ui.theme.FinanceSizes
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

internal val assetCategories = listOf(
    "پول نقد",
    "سرمایه‌گذاری",
    "طلا و ارز",
    "کریپتو",
    "خودرو",
    "ملک",
    "سایر"
)

internal val liabilityCategories = listOf("قرض", "وام", "قسط", "بدهی کارت", "سایر")

internal val receivableCategories = listOf("طلب شخصی", "طلب کاری", "قرض داده‌شده", "سایر")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WealthEditorSheet(
    initialKind: String,
    existing: WealthItemEntity?,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String, Long, String?, Boolean) -> Unit
) {
    var kind by rememberSaveable(existing?.id) { mutableStateOf(existing?.kind ?: initialKind) }
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var category by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.category ?: categoriesForKind(kind).first())
    }
    var amount by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.amountToman?.toString().orEmpty())
    }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var include by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.includeInNetWorth ?: true)
    }
    val categories = categoriesForKind(kind)
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val presentation = wealthKindPresentation(kind)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = FinanceSpacing.sectionHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)
        ) {
            Text(
                if (existing == null) "ثبت مورد مالی" else "ویرایش مورد مالی",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                "ارزش فعلی یا مانده واقعی را وارد کن؛ حساب بانکی را دوباره به‌عنوان دارایی ثبت نکن.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("نوع مورد", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                listOf(
                    "ASSET" to "دارایی",
                    "RECEIVABLE" to "طلب",
                    "LIABILITY" to "بدهی"
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = kind == value,
                        onClick = {
                            if (kind != value) {
                                kind = value
                                category = categoriesForKind(value).first()
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(
                        when (kind) {
                            "LIABILITY" -> "عنوان بدهی"
                            "RECEIVABLE" -> "عنوان طلب"
                            else -> "عنوان دارایی"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("دسته‌بندی", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
                items(categories) { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    )
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = {
                    Text(
                        when (kind) {
                            "LIABILITY" -> "مانده بدهی (تومان)"
                            "RECEIVABLE" -> "مبلغ قابل وصول (تومان)"
                            else -> "ارزش فعلی (تومان)"
                        }
                    )
                },
                supportingText = {
                    parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("یادداشت (اختیاری)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = FinanceThemeTokens.colors.softCard
            ) {
                Row(
                    modifier = Modifier.padding(FinanceSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FinanceIconTile(
                        icon = presentation.icon,
                        contentDescription = null,
                        tone = presentation.tone
                    )
                    Spacer(Modifier.width(FinanceSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("محاسبه ارزش خالص", fontWeight = FontWeight.Black)
                        Text(
                            if (include) {
                                "این مبلغ در دارایی یا بدهی کل محاسبه می‌شود."
                            } else {
                                "مورد نگهداری می‌شود اما روی ارزش خالص اثر ندارد."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = include, onCheckedChange = { include = it })
                }
            }

            errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                enabled = title.isNotBlank() && parsedAmount != null,
                onClick = {
                    parsedAmount?.let { value ->
                        onSave(
                            existing?.id,
                            kind,
                            title,
                            category,
                            value,
                            note.trim().takeIf { it.isNotEmpty() },
                            include
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (existing == null) "ثبت مورد" else "ذخیره تغییرات")
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("انصراف")
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
    }
}

internal fun categoriesForKind(kind: String): List<String> = when (kind) {
    "LIABILITY" -> liabilityCategories
    "RECEIVABLE" -> receivableCategories
    else -> assetCategories
}
