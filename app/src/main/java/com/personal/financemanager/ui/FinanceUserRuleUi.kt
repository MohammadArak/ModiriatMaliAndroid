package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.financemanager.data.TransferCategories
import com.personal.financemanager.ui.theme.FinanceSpacing

/** Entry card on the learning tab: what rules are for, and the button to add one. */
@Composable
internal fun UserRuleIntroCard(onAdd: () -> Unit) {
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.Rule, contentDescription = null, tone = FinanceTone.INFO)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("قانون دستی", style = MaterialTheme.typography.titleMedium)
                Text(
                    "مثلاً «اسنپ و بیشتر از ۴۰۰ هزار تومان ← اقساط». قانون شما همیشه بر پیشنهاد خودکار مقدم است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Text(" افزودن قانون")
        }
    }
}

/** Digits in any script, thousands separators ignored; blank means "no bound". */
internal fun parseToman(text: String): Long? = text.mapNotNull { ch ->
    when (ch) {
        in '0'..'9' -> ch
        in '۰'..'۹' -> '0' + (ch - '۰')
        in '٠'..'٩' -> '0' + (ch - '٠')
        else -> null
    }
}.joinToString("").takeIf { it.isNotEmpty() }?.toLongOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserRuleDialog(
    onDismiss: () -> Unit,
    onSave: (merchant: String, minToman: Long?, maxToman: Long?, category: String) -> Unit,
    initialMerchant: String = "",
    initialMinToman: Long? = null,
    initialMaxToman: Long? = null,
    initialCategory: String = "",
    editing: Boolean = false,
    errorMessage: String? = null,
    saving: Boolean = false
) {
    var merchant by rememberSaveable { mutableStateOf(initialMerchant) }
    var minText by rememberSaveable { mutableStateOf(initialMinToman?.toString().orEmpty()) }
    var maxText by rememberSaveable { mutableStateOf(initialMaxToman?.toString().orEmpty()) }
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    val min = parseToman(minText)
    val max = parseToman(maxText)
    val rangeValid = min == null || max == null || min <= max
    val canSave = !saving && merchant.isNotBlank() && category.isNotBlank() && rangeValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) "ویرایش قانون" else "قانون دسته‌بندی") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(40) },
                    label = { Text("نام پذیرنده شامل") },
                    placeholder = { Text("مثلاً اسنپ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(FinanceSpacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.sm)) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it.take(12) },
                        label = { Text("از (تومان)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it.take(12) },
                        label = { Text("تا (تومان)") },
                        singleLine = true,
                        isError = !rangeValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    "مبلغ اختیاری است؛ خالی بگذارید تا برای هر مبلغی اعمال شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(FinanceSpacing.sm))
                Text("دسته", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (FinanceCategories.filter { it != "انتقال" } + TransferCategories.OWN_OUT).forEach { item ->
                        FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(merchant.trim(), min, max, category) }, enabled = canSave) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("انصراف") } }
    )
}
