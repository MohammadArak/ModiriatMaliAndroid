package com.personal.financemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.ui.theme.FinanceSpacing
import java.time.Instant
import java.time.ZoneId

/** Reports: one row per tag with its total, time span and biggest categories. */
@Composable
internal fun FinanceTagReportCard(
    tags: List<TagSummary>,
    amountsVisible: Boolean,
    onOpenTag: (String) -> Unit
) {
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(0.dp)
    ) {
        tags.take(8).forEachIndexed { index, item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenTag(item.tag) }
                    .padding(horizontal = FinanceSpacing.md, vertical = FinanceSpacing.sm)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("#${item.tag}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (amountsVisible) MoneyFormatter.fullToman(item.expenseToman) else "••••", style = MaterialTheme.typography.titleSmall)
                }
                val zone = ZoneId.systemDefault()
                val from = PersianDateFormatter.format(Instant.ofEpochMilli(item.firstAt).atZone(zone).toLocalDate())
                val to = PersianDateFormatter.format(Instant.ofEpochMilli(item.lastAt).atZone(zone).toLocalDate())
                Text(
                    buildString {
                        append("${MoneyFormatter.toPersianDigits(item.transactionCount.toString())} تراکنش")
                        append(if (from == to) " · $from" else " · $from تا $to")
                        if (item.topCategories.isNotEmpty()) {
                            append(" · ")
                            append(item.topCategories.joinToString("، ") { it.first })
                        }
                        if (item.incomeToman > 0L && amountsVisible) append(" · درآمد ${MoneyFormatter.fullToman(item.incomeToman)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            if (index < tags.take(8).lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FinanceSpacing.md),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}
