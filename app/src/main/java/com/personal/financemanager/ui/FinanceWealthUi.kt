package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.data.FinancialGoalEntity
import kotlin.math.abs

private val assetCategories = listOf("پول نقد", "سرمایه‌گذاری", "طلا و ارز", "کریپتو", "خودرو", "ملک", "سایر")
private val liabilityCategories = listOf("قرض", "وام", "قسط", "بدهی کارت", "سایر")
private val receivableCategories = listOf("طلب شخصی", "طلب کاری", "قرض داده‌شده", "سایر")

@Composable
internal fun FinanceWealthScreen(
    snapshot: FinanceSnapshot,
    wealthItems: List<WealthItemEntity>,
    goalPortfolio: GoalPortfolio,
    onSaveItem: (String?, String, String, String, Long, String?, Boolean) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSaveGoal: (String?, String, String, Long, Long?, String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onGoalMovement: (String, Long, String?) -> Unit
) {
    var editorKind by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<WealthItemEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<WealthItemEntity?>(null) }
    var goalEditor by remember { mutableStateOf<FinancialGoalEntity?>(null) }
    var addingGoal by remember { mutableStateOf(false) }
    var movementGoalId by remember { mutableStateOf<String?>(null) }
    var withdrawing by remember { mutableStateOf(false) }
    var pendingGoalDelete by remember { mutableStateOf<String?>(null) }

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item { FinanceHeader("دارایی‌ها", "ارزش خالص، حساب‌ها، طلب‌ها و بدهی‌ها") }
        item {
            NetWorthHero(snapshot.wealth)
            Spacer(Modifier.height(10.dp))
            WealthMetrics(snapshot.wealth)
            Spacer(Modifier.height(16.dp))
        }
        item {
            FinanceGoalsSection(
                portfolio = goalPortfolio,
                onAddGoal = { addingGoal = true; goalEditor = null },
                onEditGoal = { goalEditor = it; addingGoal = true },
                onDeleteGoal = { pendingGoalDelete = it },
                onAddMoney = { movementGoalId = it; withdrawing = false },
                onWithdrawMoney = { movementGoalId = it; withdrawing = true }
            )
            Spacer(Modifier.height(18.dp))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(onClick = { editing = null; editorKind = "ASSET" }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text(" دارایی")
                }
                FilledTonalButton(onClick = { editing = null; editorKind = "RECEIVABLE" }, modifier = Modifier.weight(1f)) {
                    Text("+ طلب")
                }
                FilledTonalButton(onClick = { editing = null; editorKind = "LIABILITY" }, modifier = Modifier.weight(1f)) {
                    Text("+ بدهی")
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (snapshot.wealth.breakdown.isNotEmpty()) {
            item {
                FinanceSection("ترکیب ارزش مالی", "بانک، دارایی دستی، طلب و بدهی")
                FinancePanel { WealthBreakdownChart(snapshot.wealth) }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (wealthItems.isNotEmpty()) {
            item { FinanceSection("موارد ثبت‌شده", "دارایی‌ها و تعهدات دستی") }
            items(wealthItems, key = { it.id }) { item ->
                WealthItemCard(
                    item = item,
                    onEdit = { editing = item; editorKind = item.kind },
                    onDelete = { pendingDelete = item }
                )
            }
            item { Spacer(Modifier.height(14.dp)) }
        }

        if (snapshot.accounts.isNotEmpty()) {
            item { FinanceSection("حساب‌های بانکی", "موجودی خودکار از آخرین SMS دارای مانده") }
            items(snapshot.accounts, key = { it.key }) { account -> WealthAccountCard(account) }
        }

        if (snapshot.internalTransfers.isNotEmpty()) {
            item {
                Spacer(Modifier.height(14.dp))
                FinanceSection("انتقال‌های داخلی", "از درآمد و هزینه واقعی حذف شده‌اند")
            }
            items(snapshot.internalTransfers.take(10), key = { it.id }) { transfer ->
                WealthTransferCard(transfer)
            }
        }
    }

    editorKind?.let { kind ->
        WealthEditorDialog(
            kind = kind,
            existing = editing,
            onDismiss = { editorKind = null; editing = null },
            onSave = { id, title, category, amount, note, include ->
                onSaveItem(id, kind, title, category, amount, note, include)
                editorKind = null
                editing = null
            }
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف «${item.title}»؟") },
            text = { Text("این مورد از محاسبه ارزش خالص حذف می‌شود ولی تراکنش‌های بانکی تغییری نمی‌کنند.") },
            confirmButton = {
                TextButton(onClick = { onDeleteItem(item.id); pendingDelete = null }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("انصراف") } }
        )
    }

    if (addingGoal) {
        GoalEditorDialog(
            existing = goalEditor,
            onDismiss = { addingGoal = false; goalEditor = null },
            onSave = { id, title, category, target, targetDate, priority ->
                onSaveGoal(id, title, category, target, targetDate, priority)
                addingGoal = false
                goalEditor = null
            }
        )
    }

    movementGoalId?.let { goalId ->
        val goalTitle = goalPortfolio.goals.firstOrNull { it.goal.id == goalId }?.goal?.title ?: "هدف"
        GoalMovementDialog(
            title = goalTitle,
            withdrawing = withdrawing,
            onDismiss = { movementGoalId = null },
            onSave = { amount, note ->
                onGoalMovement(goalId, amount, note)
                movementGoalId = null
            }
        )
    }

    pendingGoalDelete?.let { goalId ->
        AlertDialog(
            onDismissRequest = { pendingGoalDelete = null },
            title = { Text("حذف هدف مالی؟") },
            text = { Text("خود هدف حذف می‌شود؛ سوابق آن در Sync به‌صورت امن حذف‌شده علامت می‌خورند.") },
            confirmButton = {
                TextButton(onClick = { onDeleteGoal(goalId); pendingGoalDelete = null }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { pendingGoalDelete = null }) { Text("انصراف") } }
        )
    }
}

@Composable
internal fun FinanceNetWorthMiniCard(wealth: WealthSummary, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        onClick = onOpen
    ) {
        Row(modifier = Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    Icons.Rounded.Savings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(10.dp).size(21.dp)
                )
            }
            Spacer(Modifier.size(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("ارزش خالص", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(signedMoney(wealth.netWorthToman), fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("دارایی ${MoneyFormatter.compactToman(wealth.grossAssetsToman)}", fontSize = 9.sp)
                Text(
                    "بدهی ${MoneyFormatter.compactToman(wealth.liabilitiesToman)}",
                    fontSize = 9.sp,
                    color = if (wealth.liabilitiesToman > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NetWorthHero(wealth: WealthSummary) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text("ارزش خالص فعلی", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f))
            Text(
                signedMoney(wealth.netWorthToman),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(13.dp))
            Text(
                "دارایی و طلب ${MoneyFormatter.fullToman(wealth.grossAssetsToman)} · بدهی ${MoneyFormatter.fullToman(wealth.liabilitiesToman)}",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.74f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun WealthMetrics(wealth: WealthSummary) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WealthMetric("بانک", wealth.bankLiquidityToman, Modifier.weight(1f))
        WealthMetric("دارایی دستی", wealth.manualAssetsToman, Modifier.weight(1f))
        WealthMetric("طلب", wealth.receivablesToman, Modifier.weight(1f))
        WealthMetric("بدهی", wealth.liabilitiesToman, Modifier.weight(1f), danger = wealth.liabilitiesToman > 0)
    }
}

@Composable
private fun WealthMetric(label: String, amount: Long, modifier: Modifier, danger: Boolean = false) {
    Surface(modifier = modifier, shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                MoneyFormatter.compactToman(amount),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun WealthBreakdownChart(wealth: WealthSummary) {
    val positive = wealth.breakdown.filter { it.kind != "LIABILITY" }
    val maxValue = (positive.maxOfOrNull { it.amountToman } ?: 1L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        positive.take(7).forEach { item ->
            Column {
                Row {
                    Text(item.label, modifier = Modifier.weight(1f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(MoneyFormatter.fullToman(item.amountToman), fontSize = 9.sp)
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { (item.amountToman.toDouble() / maxValue).coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().height(7.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
        if (wealth.liabilitiesToman > 0L) {
            HorizontalDivider()
            Row {
                Text("بدهی‌ها", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                Text(MoneyFormatter.fullToman(wealth.liabilitiesToman), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WealthItemCard(item: WealthItemEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    val kindLabel = when (item.kind) {
        "ASSET" -> "دارایی"
        "LIABILITY" -> "بدهی"
        "RECEIVABLE" -> "طلب"
        else -> item.kind
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(21.dp)
    ) {
        Row(modifier = Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.ExtraBold)
                Text("$kindLabel · ${item.category}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                item.note?.let { Text(it, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    MoneyFormatter.fullToman(item.amountToman),
                    fontWeight = FontWeight.Black,
                    color = if (item.kind == "LIABILITY") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                if (!item.includeInNetWorth) Text("خارج از Net Worth", fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "ویرایش") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف") }
        }
    }
}

@Composable
private fun WealthAccountCard(account: AccountSummary) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(21.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(9.dp).size(20.dp))
            }
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.bankName, fontWeight = FontWeight.ExtraBold)
                Text(account.maskedAccount, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(MoneyFormatter.fullToman(account.balanceToman), fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun WealthTransferCard(transfer: InternalTransferMatch) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${transfer.fromBank} ← ${transfer.toBank}", fontWeight = FontWeight.Bold)
                Text("انتقال داخلی · اطمینان ${MoneyFormatter.percent(transfer.confidence * 100)}", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(MoneyFormatter.fullToman(transfer.amountToman), fontWeight = FontWeight.Black)
                if (transfer.feeToman > 0) Text("کارمزد ${MoneyFormatter.fullToman(transfer.feeToman)}", fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun WealthEditorDialog(
    kind: String,
    existing: WealthItemEntity?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, Long, String?, Boolean) -> Unit
) {
    val categories = when (kind) {
        "LIABILITY" -> liabilityCategories
        "RECEIVABLE" -> receivableCategories
        else -> assetCategories
    }
    var title by remember(existing?.id, kind) { mutableStateOf(existing?.title.orEmpty()) }
    var category by remember(existing?.id, kind) { mutableStateOf(existing?.category ?: categories.first()) }
    var amount by remember(existing?.id, kind) { mutableStateOf(existing?.amountToman?.toString().orEmpty()) }
    var note by remember(existing?.id, kind) { mutableStateOf(existing?.note.orEmpty()) }
    var include by remember(existing?.id, kind) { mutableStateOf(existing?.includeInNetWorth ?: true) }
    val parsedAmount = MoneyFormatter.parseTomanInput(amount)
    val titleText = when (kind) {
        "LIABILITY" -> if (existing == null) "ثبت بدهی" else "ویرایش بدهی"
        "RECEIVABLE" -> if (existing == null) "ثبت طلب" else "ویرایش طلب"
        else -> if (existing == null) "ثبت دارایی" else "ویرایش دارایی"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText, fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (kind == "ASSET") {
                    Text("موجودی حساب بانکی را اینجا دوباره وارد نکن؛ بانک‌ها خودکار از SMS محاسبه می‌شوند.", fontSize = 9.sp, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { item -> AssistChip(onClick = { category = item }, label = { Text(item) }) }
                }
                Text("دسته: $category", fontSize = 9.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("مبلغ / ارزش فعلی (تومان)") },
                    supportingText = { parsedAmount?.let { Text(MoneyFormatter.fullToman(it)) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("یادداشت (اختیاری)") }, modifier = Modifier.fillMaxWidth())
                AssistChip(
                    onClick = { include = !include },
                    label = { Text(if (include) "✓ داخل محاسبه ارزش خالص" else "خارج از محاسبه ارزش خالص") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedAmount?.let { onSave(existing?.id, title, category, it, note, include) } },
                enabled = title.isNotBlank() && parsedAmount != null
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun signedMoney(value: Long): String =
    (if (value < 0L) "− " else "") + MoneyFormatter.fullToman(abs(value))
