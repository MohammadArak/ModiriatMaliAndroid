package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.sms.SmsImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

private val Categories = listOf(
    "خوراک", "خرید", "حمل‌ونقل", "خانه", "قبوض و ارتباطات", "درمان", "آموزش",
    "سرمایه‌گذاری", "کسب‌وکار", "تفریح", "انتقال", "سایر"
)

private enum class AppTab(val title: String) {
    HOME("خانه"), TRANSACTIONS("تراکنش‌ها"), REVIEW("بررسی"), ANALYTICS("تحلیل"), SETTINGS("تنظیمات")
}

@Composable
fun FinanceManagerAppUi(vm: FinanceViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val patterns by vm.patterns.collectAsStateWithLifecycle()
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var reviewing by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding(), tonalElevation = 0.dp) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {
                            val icon = when (tab) {
                                AppTab.HOME -> Icons.Rounded.Home
                                AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
                                AppTab.REVIEW -> Icons.Rounded.NotificationsActive
                                AppTab.ANALYTICS -> Icons.Rounded.Analytics
                                AppTab.SETTINGS -> Icons.Rounded.Settings
                            }
                            Box {
                                Icon(icon, contentDescription = tab.title)
                                if (tab == AppTab.REVIEW && pending.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error,
                                        shape = CircleShape,
                                        modifier = Modifier.align(Alignment.TopStart).size(16.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(MoneyFormatter.toPersianDigits(pending.size.coerceAtMost(9).toString()), color = MaterialTheme.colorScheme.onError, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        },
                        label = { Text(tab.title, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(snapshot, transactions, pending, onReview = { selectedTab = AppTab.REVIEW })
                AppTab.TRANSACTIONS -> TransactionsScreen(transactions, onOpen = { reviewing = it })
                AppTab.REVIEW -> ReviewScreen(pending, onReview = { reviewing = it })
                AppTab.ANALYTICS -> AnalyticsScreen(snapshot)
                AppTab.SETTINGS -> SettingsScreen(vm, patterns, serverState.baseUrl, serverState.apiKey, serverState.lastSyncAt, serverState.lastError, pendingSync)
            }
        }
    }

    reviewing?.let { transaction ->
        ReviewTransactionSheet(
            transaction = transaction,
            onDismiss = { reviewing = null },
            onConfirm = { category, reason -> vm.confirm(transaction, category, reason); reviewing = null },
            onAcceptSuggestion = { vm.acceptSuggestion(transaction); reviewing = null }
        )
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

@Composable
private fun HomeScreen(snapshot: FinanceSnapshot, transactions: List<TransactionEntity>, pending: List<TransactionEntity>, onReview: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item {
            PageHeader("مدیریت مالی", "تصویر واقعی از جریان پولت") {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                }
            }
        }
        item {
            BalanceHero(snapshot)
            Spacer(Modifier.height(14.dp))
        }
        if (pending.isNotEmpty()) {
            item {
                PendingBanner(pending.size, onReview)
                Spacer(Modifier.height(14.dp))
            }
        }
        item {
            SectionTitle("روند ۷ روز اخیر", "هزینه و درآمد روزانه")
            CardBox { SevenDayChart(snapshot.days, Modifier.fillMaxWidth().height(180.dp)) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            SectionTitle("خرج‌ها کجا رفته؟", "دسته‌های اصلی این ماه")
            CardBox { CategoryBreakdown(snapshot.categories) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            SectionTitle("پیشنهادها", "بر اساس تراکنش‌های واقعی")
            InsightCards(snapshot.insights)
            Spacer(Modifier.height(16.dp))
        }
        item { SectionTitle("آخرین تراکنش‌ها", null) }
        items(transactions.take(5), key = { it.id }) { tx -> TransactionRow(tx) }
    }
}

@Composable
private fun BalanceHero(snapshot: FinanceSnapshot) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(Modifier.padding(22.dp)) {
            Text("خالص جریان پول این ماه", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                (if (snapshot.netToman >= 0) "+ " else "− ") + MoneyFormatter.compactToman(kotlin.math.abs(snapshot.netToman)) + " تومان",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroMetric("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                HeroMetric("هزینه", snapshot.expenseToman, Modifier.weight(1f))
                Column(Modifier.weight(1f)) {
                    Text("پس‌انداز", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .68f), fontSize = 11.sp)
                    Text(MoneyFormatter.percent(snapshot.savingsRate), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .68f), fontSize = 11.sp)
        Text(MoneyFormatter.compactToman(value), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun PendingBanner(count: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimary) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${MoneyFormatter.toPersianDigits(count.toString())} تراکنش منتظر بررسی", fontWeight = FontWeight.Bold)
                Text("علت و دسته را تأیید کن تا تحلیل دقیق‌تر شود", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) { Box(Modifier.padding(18.dp)) { content() } }
}

@Composable
private fun SevenDayChart(days: List<DayPoint>, modifier: Modifier = Modifier) {
    val expenseColor = MaterialTheme.colorScheme.primary
    val incomeColor = MaterialTheme.colorScheme.primaryContainer
    val maxValue = max(1L, days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val groupWidth = size.width / max(1, days.size)
            val maxHeight = size.height - 10.dp.toPx()
            days.forEachIndexed { index, day ->
                val center = groupWidth * index + groupWidth / 2
                val barWidth = minOf(12.dp.toPx(), groupWidth * .22f)
                val expH = (day.expenseToman.toFloat() / maxValue) * maxHeight
                val incH = (day.incomeToman.toFloat() / maxValue) * maxHeight
                drawRoundRect(expenseColor, Offset(center - barWidth - 2.dp.toPx(), size.height - expH), Size(barWidth, expH), CornerRadius(6.dp.toPx()))
                drawRoundRect(incomeColor, Offset(center + 2.dp.toPx(), size.height - incH), Size(barWidth, incH), CornerRadius(6.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            days.forEach { Text(it.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(expenseColor, "هزینه")
            LegendDot(incomeColor, "درآمد")
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape)); Spacer(Modifier.width(5.dp)); Text(text, fontSize = 11.sp)
    }
}

@Composable
private fun CategoryBreakdown(categories: List<CategorySlice>) {
    if (categories.isEmpty()) {
        EmptyState("هنوز هزینه دسته‌بندی‌شده‌ای ثبت نشده")
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val palette = listOf(primary, Color(0xFF45B995), Color(0xFF89CFB7), Color(0xFFB9DFD2), Color(0xFF5F7F75), Color(0xFF94A9A2))
    val total = categories.sumOf { it.amountToman }.coerceAtLeast(1)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(122.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                var start = -90f
                categories.take(6).forEachIndexed { index, slice ->
                    val sweep = slice.amountToman.toFloat() / total * 360f
                    drawArc(palette[index % palette.size], start, sweep, false, style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("کل هزینه", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(MoneyFormatter.compactToman(total), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.take(5).forEachIndexed { index, slice ->
                val percent = slice.amountToman.toDouble() / total * 100
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(palette[index % palette.size], CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Text(slice.name, Modifier.weight(1f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(MoneyFormatter.percent(percent), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun InsightCards(insights: List<FinanceInsight>) {
    if (insights.isEmpty()) { CardBox { EmptyState("با ثبت چند تراکنش، پیشنهادهای مالی اینجا ظاهر می‌شوند") }; return }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        insights.forEach { insight ->
            val container = when (insight.tone) {
                InsightTone.GOOD -> Color(0xFFE1F6ED)
                InsightTone.WARNING -> Color(0xFFFFF0DD)
                InsightTone.INFO -> MaterialTheme.colorScheme.surfaceVariant
            }
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = container)
            ) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(insight.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(insight.body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(tx: TransactionEntity, modifier: Modifier = Modifier) {
    val isIncome = tx.type == "INCOME"
    Surface(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = if (isIncome) Color(0xFFE1F6ED) else MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(if (isIncome) Icons.Rounded.CheckCircle else Icons.Rounded.ReceiptLong, null, tint = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tx.merchantName ?: tx.note ?: tx.suggestedReason ?: tx.bankName ?: "تراکنش", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tx.category ?: tx.suggestedCategory ?: if (tx.status == "PENDING") "نیازمند بررسی" else "بدون دسته", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text((if (isIncome) "+ " else "− ") + MoneyFormatter.display(tx.amount, tx.amountUnit), fontWeight = FontWeight.ExtraBold, color = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TransactionsScreen(transactions: List<TransactionEntity>, onOpen: (TransactionEntity) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageHeader("تراکنش‌ها", "همه ورود و خروج‌های ثبت‌شده")
        if (transactions.isEmpty()) EmptyState("هنوز تراکنشی ثبت نشده")
        else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            items(transactions, key = { it.id }) { tx -> TransactionRow(tx, Modifier.clickable { onOpen(tx) }) }
        }
    }
}

@Composable
private fun ReviewScreen(pending: List<TransactionEntity>, onReview: (TransactionEntity) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageHeader("نیازمند بررسی", "پیشنهاد را تأیید کن یا اصلاحش کن")
        if (pending.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(10.dp)); Text("همه چیز مرتب است", fontWeight = FontWeight.Bold); Text("تراکنش بررسی‌نشده‌ای نداری", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        } else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            items(pending, key = { it.id }) { tx ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable { onReview(tx) },
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(MoneyFormatter.display(tx.amount, tx.amountUnit), fontWeight = FontWeight.Black, fontSize = 18.sp)
                                Text(tx.merchantName ?: tx.bankName ?: "تراکنش بانکی", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                            AssistChip(onClick = { onReview(tx) }, label = { Text("بررسی") }, leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) })
                        }
                        AnimatedVisibility(tx.suggestedReason != null) {
                            Column {
                                Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(10.dp))
                                Text("حدس هوشمند", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(tx.suggestedReason.orEmpty(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val confidence = tx.suggestionConfidence
                                if (confidence != null) Text("اطمینان ${MoneyFormatter.percent(confidence * 100)} · ${tx.suggestedCategory.orEmpty()}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ReviewTransactionSheet(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onConfirm: (String, String?) -> Unit,
    onAcceptSuggestion: () -> Unit
) {
    var category by remember(transaction.id) { mutableStateOf(transaction.suggestedCategory ?: transaction.category ?: "") }
    var reason by remember(transaction.id) { mutableStateOf(transaction.suggestedReason ?: transaction.note.orEmpty()) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 30.dp)) {
            Text("این تراکنش بابت چی بود؟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(4.dp))
            Text(MoneyFormatter.display(transaction.amount, transaction.amountUnit), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
            Text(transaction.merchantName ?: transaction.counterpartyHint ?: transaction.bankName.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (transaction.suggestedCategory != null) {
                Spacer(Modifier.height(16.dp))
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp)); Text("پیشنهاد هوشمند", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            transaction.suggestionConfidence?.let { Text(MoneyFormatter.percent(it * 100), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        }
                        Spacer(Modifier.height(7.dp))
                        Text("${transaction.suggestedCategory} · ${transaction.suggestedReason.orEmpty()}", fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(onClick = onAcceptSuggestion) { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("همین درسته") }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("دسته", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Categories.forEach { item ->
                    AssistChip(onClick = { category = item }, label = { Text(item) }, leadingIcon = if (category == item) {{ Icon(Icons.Rounded.CheckCircle, null, Modifier.size(16.dp)) }} else null)
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("علت / توضیح") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(14.dp))
            Button(onClick = { if (category.isNotBlank()) onConfirm(category, reason.takeIf { it.isNotBlank() }) }, enabled = category.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text("ثبت و تأیید", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AnalyticsScreen(snapshot: FinanceSnapshot) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 26.dp)) {
        item { PageHeader("تحلیل مالی", "روند، ترکیب هزینه و پیشنهادهای کاربردی") }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("درآمد ماه", snapshot.incomeToman, Modifier.weight(1f))
                MetricCard("هزینه ماه", snapshot.expenseToman, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) { Column(Modifier.padding(16.dp)) { Text("نرخ پس‌انداز", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(MoneyFormatter.percent(snapshot.savingsRate), fontWeight = FontWeight.Black, fontSize = 22.sp) } }
                MetricCard("خالص", snapshot.netToman, Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
        }
        item { SectionTitle("روند هفتگی", null); CardBox { SevenDayChart(snapshot.days, Modifier.fillMaxWidth().height(210.dp)) }; Spacer(Modifier.height(16.dp)) }
        item { SectionTitle("سهم دسته‌ها", null); CardBox { CategoryBreakdown(snapshot.categories) }; Spacer(Modifier.height(16.dp)) }
        item { SectionTitle("Suggestion", "نکاتی که ارزش بررسی دارند"); InsightCards(snapshot.insights) }
    }
}

@Composable
private fun MetricCard(title: String, amount: Long, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text((if (amount < 0) "− " else "") + MoneyFormatter.compactToman(kotlin.math.abs(amount)), fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text("تومان", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsScreen(
    vm: FinanceViewModel,
    patterns: List<SmsPatternEntity>,
    initialUrl: String,
    initialKey: String,
    lastSyncAt: Long,
    lastError: String?,
    pendingSync: Int
) {
    val context = LocalContext.current
    var showPatternDialog by remember { mutableStateOf(false) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var key by remember(initialKey) { mutableStateOf(initialKey) }
    var connectionMessage by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }

    val smsPermissions = buildList {
        add(Manifest.permission.READ_SMS); add(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    val hasSms = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)) {
        item { PageHeader("تنظیمات", "پیامک، الگوها و پشتیبان‌گیری سرور") }
        item {
            SettingsCard("دسترسی پیامک", if (hasSms) "فعال" else "برای خواندن تراکنش‌های بانکی لازم است") {
                if (!hasSms) Button(onClick = { permissionLauncher.launch(smsPermissions) }) { Text("فعال‌سازی") }
                else Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(5.dp)); Text("فعال", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(10.dp))
        }
        item {
            SettingsCard("وارد کردن پیامک‌های قبلی", "برای ساخت تاریخچه اولیه") {
                OutlinedButton(onClick = {
                    if (!hasSms) { permissionLauncher.launch(smsPermissions); return@OutlinedButton }
                    importing = true
                    kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                        val result = withContext(Dispatchers.IO) { SmsImporter.importInbox(context) }
                        importMessage = "${MoneyFormatter.toPersianDigits(result.imported.toString())} تراکنش وارد شد"
                        importing = false
                    }
                }, enabled = !importing) { Text(if (importing) "در حال بررسی…" else "شروع Import") }
                importMessage?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary) }
            }
            Spacer(Modifier.height(10.dp))
        }
        item {
            SettingsCard("همگام‌سازی سرور", "FastAPI + SQLite؛ گوشی منبع اصلی می‌ماند") {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(url, { url = it }, label = { Text("آدرس HTTPS سرور") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(key, { key = it }, label = { Text("API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.saveServer(url, key); connectionMessage = "تنظیمات ذخیره شد" }) { Text("ذخیره") }
                        OutlinedButton(onClick = { vm.testServer { ok, msg -> connectionMessage = msg } }) { Text("تست اتصال") }
                        IconButton(onClick = vm::syncNow) { Icon(Icons.Rounded.Sync, "Sync") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff, null, tint = if (lastError == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("${MoneyFormatter.toPersianDigits(pendingSync.toString())} مورد منتظر Sync", fontSize = 11.sp)
                    }
                    connectionMessage?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary) }
                    lastError?.let { Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.error) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        item {
            SettingsCard("الگوهای تشخیص پیامک", "برای بانک یا قالب جدید بدون تغییر کد") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${MoneyFormatter.toPersianDigits(patterns.size.toString())} الگوی شخصی", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { showPatternDialog = true }) { Icon(Icons.Rounded.Add, null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("الگوی جدید") }
                    }
                    patterns.take(6).forEach { pattern ->
                        HorizontalDivider(Modifier.padding(vertical = 7.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(pattern.name, fontWeight = FontWeight.Bold, fontSize = 12.sp); Text("${pattern.bankName} · ${pattern.action}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Switch(checked = pattern.enabled, onCheckedChange = { vm.togglePattern(pattern, it) })
                        }
                    }
                }
            }
        }
    }

    if (showPatternDialog) PatternDialog(onDismiss = { showPatternDialog = false }) { name, bank, action, sender, terms, amount, balance, account, unit ->
        vm.addPattern(name, bank, action, sender, terms, amount, balance, account, unit); showPatternDialog = false
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp)); content()
        }
    }
}

@Composable
private fun PatternDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, String, String?, String?, String?, String) -> Unit
) {
    var name by remember { mutableStateOf("") }; var bank by remember { mutableStateOf("") }; var action by remember { mutableStateOf("EXPENSE") }
    var sender by remember { mutableStateOf("") }; var terms by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("مبلغ") }
    var balance by remember { mutableStateOf("مانده") }; var account by remember { mutableStateOf("حساب") }; var unit by remember { mutableStateOf("RIAL") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعریف الگوی جدید", fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(Modifier.fillMaxHeight(.72f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("Regex لازم نیست؛ چند نشانه از متن پیامک کافی است.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item { OutlinedTextField(name, { name = it }, label = { Text("نام الگو") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(bank, { bank = it }, label = { Text("نام بانک") }, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("EXPENSE" to "برداشت", "INCOME" to "واریز", "IGNORE" to "نادیده بگیر").forEach { (value, label) -> AssistChip(onClick = { action = value }, label = { Text(label) }, leadingIcon = if (action == value) {{ Icon(Icons.Rounded.CheckCircle, null, Modifier.size(15.dp)) }} else null) }
                    }
                }
                item { OutlinedTextField(sender, { sender = it }, label = { Text("فرستنده شامل (اختیاری)") }, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(terms, { terms = it }, label = { Text("عبارت‌های ضروری؛ با ، جدا کن") }, modifier = Modifier.fillMaxWidth()) }
                if (action != "IGNORE") {
                    item { OutlinedTextField(amount, { amount = it }, label = { Text("کلمه قبل از مبلغ") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(balance, { balance = it }, label = { Text("کلمه قبل از مانده") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(account, { account = it }, label = { Text("کلمه قبل از حساب") }, modifier = Modifier.fillMaxWidth()) }
                    item { Row { AssistChip(onClick = { unit = "RIAL" }, label = { Text("ریال") }); Spacer(Modifier.width(8.dp)); AssistChip(onClick = { unit = "TOMAN" }, label = { Text("تومان") }) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name, bank, action, sender.takeIf { it.isNotBlank() }, terms, amount.takeIf { it.isNotBlank() }, balance.takeIf { it.isNotBlank() }, account.takeIf { it.isNotBlank() }, unit) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
}
