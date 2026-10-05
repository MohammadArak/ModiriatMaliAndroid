package com.personal.financemanager.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens

@Composable
internal fun HomeDisclosureHeader(section: HomeSection, title: String, expanded: Boolean,
    onToggle: () -> Unit, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.sectionHorizontal)) {
        val separateAction = actionLabel != null && onAction != null &&
            (maxWidth < 320.dp || LocalDensity.current.fontScale > 1.2f)
        @Composable fun toggle(modifier: Modifier) {
            TextButton(onClick = onToggle, modifier = modifier.heightIn(min = 48.dp)
                .testTag("home-section-toggle-${section.name.lowercase()}")
                .semantics { heading(); stateDescription = if (expanded) "بخش باز است" else "بخش جمع شده است" }) {
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
            }
        }
        if (separateAction) Column(Modifier.fillMaxWidth()) {
            toggle(Modifier.fillMaxWidth())
            TextButton(onClick = onAction!!, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                Text(actionLabel!!)
            }
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            toggle(Modifier.weight(1f))
            if (actionLabel != null && onAction != null) TextButton(onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransactionDensityControl(compact: Boolean, onChange: (Boolean) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.sectionHorizontal),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !compact, onClick = { onChange(false) },
            modifier = Modifier.testTag("transaction-density-detailed"), label = { Text("نمایش کامل") })
        FilterChip(selected = compact, onClick = { onChange(true) },
            modifier = Modifier.testTag("transaction-density-compact"), label = { Text("نمایش فشرده") })
    }
}

/** Full amount remains readable; narrow screens and large fonts place it below the title. */
@Composable
internal fun CompactTransactionRow(tx: TransactionEntity, amountsVisible: Boolean) {
    val transfer = isTransferTransaction(tx)
    val income = tx.type == "INCOME" && !transfer
    val colors = FinanceThemeTokens.colors
    val category = effectiveTransactionCategory(tx) ?: "بدون دسته"
    val amount = if (!amountsVisible) MoneyFormatter.maskedToman() else when {
        transfer -> MoneyFormatter.display(tx.amount, tx.amountUnit)
        income -> MoneyFormatter.signed(MoneyFormatter.SIGN_PLUS, MoneyFormatter.display(tx.amount, tx.amountUnit))
        else -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, MoneyFormatter.display(tx.amount, tx.amountUnit))
    }
    val amountColor = when { transfer -> colors.transfer; income -> colors.income; else -> colors.expense }
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag("compact-transaction-${tx.id}")) {
        val stacked = maxWidth < 320.dp || LocalDensity.current.fontScale > 1.2f || amount.length > 20
        @Composable fun description(modifier: Modifier) {
            Column(modifier) {
                Text(tx.merchantName?.takeIf { it.isNotBlank() } ?: tx.bankName ?: "تراکنش",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(category, tx.bankName, PersianDateFormatter.timeLabel(tx.transactionAt))
                    .joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (tx.status == "PENDING") Text("منتظر تأیید", style = MaterialTheme.typography.labelSmall,
                    color = colors.onWarningContainer, fontWeight = FontWeight.SemiBold)
            }
        }
        @Composable fun monetary(modifier: Modifier) {
            Text(amount, modifier = modifier.testTag("compact-amount-${tx.id}"),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold, color = amountColor)
        }
        if (stacked) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            description(Modifier.fillMaxWidth()); monetary(Modifier.fillMaxWidth())
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            description(Modifier.weight(1f)); monetary(Modifier.weight(1f))
        }
    }
}
