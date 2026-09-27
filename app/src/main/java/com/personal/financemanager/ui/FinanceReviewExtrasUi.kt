package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransactionSplit
import com.personal.financemanager.data.TransactionSplits
import com.personal.financemanager.data.TransactionTags
import com.personal.financemanager.ui.theme.FinanceSpacing

/** Current tags as removable chips, a field to add one, and tags used before as one-tap chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagEditor(
    tags: List<String>,
    knownTags: List<String>,
    onChange: (List<String>) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    fun add(value: String) {
        val clean = TransactionTags.clean(value)
        if (clean.isNotEmpty() && clean !in tags) onChange(tags + clean)
        draft = ""
    }
    Column {
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { onChange(tags - tag) },
                        label = { Text("#$tag") },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "حذف برچسب $tag", modifier = Modifier.size(16.dp)) }
                    )
                }
            }
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { value ->
                // A comma or the Persian comma finishes a tag.
                if (value.endsWith(",") || value.endsWith("،")) add(value.dropLast(1)) else draft = value.take(24)
            },
            label = { Text("افزودن برچسب، مثلاً سفر مشهد") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add(draft) }),
            trailingIcon = {
                if (draft.isNotBlank()) {
                    IconButton(onClick = { add(draft) }) { Icon(Icons.Rounded.Add, contentDescription = "افزودن برچسب") }
                }
            }
        )
        val suggestions = knownTags.filter { it !in tags && (draft.isBlank() || it.contains(draft.trim())) }.take(6)
        if (suggestions.isNotEmpty()) {
            Spacer(Modifier.height(FinanceSpacing.xs))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { tag -> AssistChip(onClick = { add(tag) }, label = { Text("#$tag") }) }
            }
        }
    }
}

/** Rows of (category, amount) taking part of the transaction; the rest stays in [mainCategory]. */
@Composable
internal fun SplitEditor(
    totalToman: Long,
    mainCategory: String,
    categoryOptions: List<String>,
    splits: List<TransactionSplit>,
    onChange: (List<TransactionSplit>) -> Unit
) {
    if (splits.isEmpty()) {
        OutlinedButton(
            onClick = { onChange(listOf(TransactionSplit(categoryOptions.firstOrNull { it != mainCategory } ?: "سایر", 0L))) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.CallSplit, contentDescription = null)
            Text(" تقسیم بین چند دسته")
        }
        return
    }
    Column {
        splits.forEachIndexed { index, split ->
            SplitRow(
                split = split,
                categoryOptions = categoryOptions.filter { it != mainCategory },
                onChange = { updated -> onChange(splits.toMutableList().also { it[index] = updated }) },
                onRemove = { onChange(splits.filterIndexed { i, _ -> i != index }) }
            )
            Spacer(Modifier.height(FinanceSpacing.xs))
        }
        val allocated = splits.sumOf { it.amountToman }
        val remainder = totalToman - allocated
        Text(
            if (remainder >= 0L) {
                "باقی‌مانده برای «${mainCategory.ifBlank { "دسته اصلی" }}»: ${MoneyFormatter.fullToman(remainder)}"
            } else {
                "جمع تقسیم‌ها ${MoneyFormatter.fullToman(-remainder)} بیشتر از مبلغ تراکنش است"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (remainder >= 0L) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
        )
        TextButton(onClick = { onChange(splits + TransactionSplit(categoryOptions.firstOrNull { it != mainCategory } ?: "سایر", 0L)) }) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(4.dp))
            Text("ردیف دیگر")
        }
    }
}

@Composable
private fun SplitRow(
    split: TransactionSplit,
    categoryOptions: List<String>,
    onChange: (TransactionSplit) -> Unit,
    onRemove: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(split.category, maxLines = 1, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ExpandMore, contentDescription = "انتخاب دسته")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                categoryOptions.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        menuOpen = false
                        onChange(split.copy(category = option))
                    })
                }
            }
        }
        OutlinedTextField(
            value = if (split.amountToman == 0L) "" else split.amountToman.toString(),
            onValueChange = { text -> onChange(split.copy(amountToman = parseToman(text) ?: 0L)) },
            label = { Text("تومان") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp)
        )
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "حذف ردیف") }
    }
}

/** Splits are valid when every row has an amount and together they stay within the total. */
internal fun splitsValid(totalToman: Long, splits: List<TransactionSplit>): Boolean =
    splits.all { it.amountToman > 0L && it.category.isNotBlank() } && splits.sumOf { it.amountToman } <= totalToman

internal fun encodeSplitsForSave(splits: List<TransactionSplit>): String? = TransactionSplits.encode(splits)
