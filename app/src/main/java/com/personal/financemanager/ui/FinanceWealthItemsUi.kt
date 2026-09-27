package com.personal.financemanager.ui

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

@Composable
internal fun WealthItemSummary(
    items: List<WealthItemEntity>,
    amountsVisible: Boolean
) {
    val included = items.filter { it.deletedAt == null && it.includeInNetWorth }
    val net = wealthItemsNetTotal(included)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = Icons.Rounded.ReceiptLong,
                contentDescription = null,
                tone = FinanceTone.PRIMARY
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "خالص موارد دستی",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Text(
                    privateSignedToman(net, amountsVisible),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "${MoneyFormatter.toPersianDigits(included.size.toString())} مورد فعال",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
internal fun WealthAddActions(
    onAddAsset: () -> Unit,
    onAddReceivable: () -> Unit,
    onAddLiability: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        Button(onClick = onAddAsset, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(" افزودن دارایی")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            FilledTonalButton(onClick = onAddReceivable, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AttachMoney, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" ثبت طلب")
            }
            FilledTonalButton(onClick = onAddLiability, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" ثبت بدهی")
            }
        }
    }
}

@Composable
internal fun WealthItemFilterRow(
    selected: WealthItemFilter,
    items: List<WealthItemEntity>,
    onSelected: (WealthItemFilter) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FinanceSpacing.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)
    ) {
        items(WealthItemFilter.entries) { filter ->
            val count = filterWealthItems(items, filter).size
            FilterChip(
                selected = selected == filter,
                onClick = { onSelected(filter) },
                label = { Text("${filter.label} ${MoneyFormatter.toPersianDigits(count.toString())}") }
            )
        }
    }
}

@Composable
internal fun FilteredItemsTotal(
    filter: WealthItemFilter,
    items: List<WealthItemEntity>,
    amountsVisible: Boolean
) {
    val total = when (filter) {
        WealthItemFilter.ALL -> wealthItemsNetTotal(items)
        WealthItemFilter.EXCLUDED -> wealthItemsNetTotal(items, includeExcluded = true)
        else -> items.sumOf { it.amountToman }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${MoneyFormatter.toPersianDigits(items.size.toString())} مورد",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (filter == WealthItemFilter.ALL || filter == WealthItemFilter.EXCLUDED) {
                val prefix = if (filter == WealthItemFilter.EXCLUDED) "خالص خارج از محاسبه" else "خالص"
                "$prefix ${privateSignedToman(total, amountsVisible)}"
            } else {
                "جمع ${privateFullToman(total, amountsVisible)}"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WealthItemsEmptyState(
    filter: WealthItemFilter,
    onAdd: () -> Unit
) {
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FinanceIconTile(
                icon = when (filter) {
                    WealthItemFilter.LIABILITY -> Icons.Rounded.CreditCard
                    WealthItemFilter.RECEIVABLE -> Icons.Rounded.AttachMoney
                    WealthItemFilter.EXCLUDED -> Icons.Rounded.VisibilityOff
                    else -> Icons.Rounded.AccountBalanceWallet
                },
                contentDescription = null,
                tone = FinanceTone.NEUTRAL
            )
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text(
                when (filter) {
                    WealthItemFilter.ASSET -> "دارایی دستی ثبت نشده"
                    WealthItemFilter.RECEIVABLE -> "طلبی ثبت نشده"
                    WealthItemFilter.LIABILITY -> "بدهی ثبت‌شده‌ای نداری"
                    WealthItemFilter.EXCLUDED -> "مورد خارج از محاسبه‌ای نیست"
                    WealthItemFilter.ALL -> "هنوز مورد مالی ثبت نشده"
                },
                fontWeight = FontWeight.Black
            )
            Text(
                if (filter == WealthItemFilter.EXCLUDED) {
                    "مواردی که در فرم از ارزش خالص خارج شوند اینجا دیده می‌شوند."
                } else {
                    "ارزش فعلی را ثبت کن تا تصویر ارزش خالص دقیق‌تر شود."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (filter != WealthItemFilter.EXCLUDED) {
                Spacer(Modifier.height(FinanceSpacing.sm))
                OutlinedButton(onClick = onAdd) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" ثبت مورد")
                }
            }
        }
    }
}

@Composable
internal fun WealthItemCard(
    item: WealthItemEntity,
    amountsVisible: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val presentation = wealthKindPresentation(item.kind)
    FinanceCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinanceSpacing.pageHorizontal, vertical = FinanceSpacing.xs),
        onClick = onEdit
    ) {
        Row(verticalAlignment = Alignment.Top) {
            FinanceIconTile(
                icon = presentation.icon,
                contentDescription = null,
                tone = presentation.tone
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.title,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${presentation.label} · ${item.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.note?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(FinanceSpacing.xs))
                FinanceStatusPill(
                    text = if (item.includeInNetWorth) "داخل ارزش خالص" else "خارج از محاسبه",
                    icon = if (item.includeInNetWorth) Icons.Rounded.CheckCircle else Icons.Rounded.VisibilityOff,
                    tone = if (item.includeInNetWorth) FinanceTone.SUCCESS else FinanceTone.NEUTRAL
                )
            }
            Spacer(Modifier.width(FinanceSpacing.xs))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    privateFullToman(item.amountToman, amountsVisible),
                    modifier = Modifier.widthIn(max = 145.dp),
                    fontWeight = FontWeight.Black,
                    color = if (item.kind == "LIABILITY") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(FinanceSizes.minTouchTarget)
                            .semantics { contentDescription = "ویرایش ${item.title}" }
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(FinanceSizes.minTouchTarget)
                            .semantics { contentDescription = "حذف ${item.title}" }
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

internal data class WealthKindPresentation(
    val label: String,
    val icon: ImageVector,
    val tone: FinanceTone
)

internal fun wealthKindPresentation(kind: String): WealthKindPresentation = when (kind) {
    "LIABILITY" -> WealthKindPresentation("بدهی", Icons.Rounded.CreditCard, FinanceTone.ERROR)
    "RECEIVABLE" -> WealthKindPresentation("طلب", Icons.Rounded.AttachMoney, FinanceTone.INFO)
    else -> WealthKindPresentation("دارایی", Icons.Rounded.AccountBalanceWallet, FinanceTone.SUCCESS)
}
