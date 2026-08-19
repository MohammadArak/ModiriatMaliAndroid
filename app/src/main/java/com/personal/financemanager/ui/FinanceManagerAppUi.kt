package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

private val Categories = listOf(
    "خوراک",
    "خرید",
    "حمل‌ونقل",
    "خانه",
    "قبوض و ارتباطات",
    "درمان",
    "آموزش",
    "سرمایه‌گذاری",
    "کسب‌وکار",
    "تفریح",
    "انتقال",
    "سایر"
)

private enum class AppTab(val title: String) {
    HOME("خانه"),
    TRANSACTIONS("تراکنش‌ها"),
    REVIEW("بررسی"),
    ANALYTICS("تحلیل"),
    SETTINGS("تنظیمات")
}

@Composable
fun FinanceManagerAppUi(vm: FinanceViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val patterns by vm.patterns.collectAsStateWithLifecycle()
    val serverState by vm.serverState.collectAsStateWithLifecycle()
    val pendingSync by vm.pendingSync.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var selected by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding(),
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            Box {
                                val icon = when (item) {
                                    AppTab.HOME -> Icons.Rounded.Home
                                    AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
                                    AppTab.REVIEW -> Icons.Rounded.NotificationsActive
                                    AppTab.ANALYTICS -> Icons.Rounded.Analytics
                                    AppTab.SETTINGS -> Icons.Rounded.Settings
                                }
                                Icon(icon, contentDescription = item.title)
                                if (item == AppTab.REVIEW && pending.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.TopStart).size(16.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = MoneyFormatter.toPersianDigits(
                                                    pending.size.coerceAtMost(9).toString()
                                                ),
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onError
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        label = { Text(item.title, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    snapshot = snapshot,
                    transactions = transactions,
                    pendingCount = pending.size,
                    onReview = { tab = AppTab.REVIEW }
                )

                AppTab.TRANSACTIONS -> TransactionList(
                    rows = transactions,
                    onClick = { selected = it }
                )

                AppTab.REVIEW -> ReviewList(
                    rows = pending,
                    onClick = { selected = it }
                )

                AppTab.ANALYTICS -> AnalyticsScreen(snapshot)

                AppTab.SETTINGS -> SettingsPage(
                    vm = vm,
                    patterns = patterns,
                    initialUrl = serverState.baseUrl,
                    initialKey = serverState.apiKey,
                    lastError = serverState.lastError,
                    pendingSync = pendingSync
                )
            }
        }
    }

    selected?.let { tx ->
        ReviewSheet(
            transaction = tx,
            onDismiss = { selected = null },
            onAcceptSuggestion = {
                vm.acceptSuggestion(tx)
                selected = null
            },
            onSave = { category, reason ->
                vm.confirm(tx, category, reason)
                selected = null
            }
        )
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
        Surface(
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    snapshot: FinanceSnapshot,
    transactions: List<TransactionEntity>,
    pendingCount: Int,
    onReview: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Header("مدیریت مالی", "پولت کجا می‌رود؟") }
        item {
            Hero(snapshot)
            Spacer(Modifier.height(12.dp))
        }
        if (pendingCount > 0) {
            item {
                PendingCard(pendingCount, onReview)
                Spacer(Modifier.height(14.dp))
            }
        }
        item {
            Section("روند ۷ روز اخیر", "هزینه و درآمد")
            Panel { SevenDayChart(snapshot.days) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            Section("ترکیب هزینه‌ها", "این ماه")
            Panel { CategoryChart(snapshot.categories) }
            Spacer(Modifier.height(16.dp))
        }
        item {
            Section("پیشنهادها", "بر اساس رفتار مالی واقعی")
            Insights(snapshot.insights)
            Spacer(Modifier.height(16.dp))
        }
        item { Section("آخرین تراکنش‌ها", "") }
        items(transactions.take(5), key = { it.id }) { tx ->
            TransactionRow(tx)
        }
    }
}

@Composable
private fun Hero(snapshot: FinanceSnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = "خالص این ماه",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
            )
            Text(
                text = (if (snapshot.netToman >= 0) "+ " else "− ") +
                    MoneyFormatter.compactToman(abs(snapshot.netToman)) + " تومان",
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroMetric("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                HeroMetric("هزینه", snapshot.expenseToman, Modifier.weight(1f))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پس‌انداز",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                    Text(
                        text = MoneyFormatter.percent(snapshot.savingsRate),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, amount: Long, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
            fontSize = 10.sp
        )
        Text(
            text = MoneyFormatter.compactToman(amount),
            color = MaterialTheme.colorScheme.onPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun PendingCard(count: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${MoneyFormatter.toPersianDigits(count.toString())} تراکنش نیازمند بررسی",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "پیشنهاد هوشمند را تأیید یا اصلاح کن",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun Section(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 7.dp)
    ) {
        Text(text = title, fontWeight = FontWeight.ExtraBold)
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp)
    ) {
        Box(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
private fun SevenDayChart(days: List<DayPoint>) {
    val expenseColor = MaterialTheme.colorScheme.primary
    val incomeColor = MaterialTheme.colorScheme.primaryContainer
    val maxValue = max(
        1L,
        days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val groupWidth = size.width / max(1, days.size)
            val maxHeight = size.height - 8.dp.toPx()
            days.forEachIndexed { index, day ->
                val center = groupWidth * index + groupWidth / 2
                val barWidth = minOf(12.dp.toPx(), groupWidth * 0.2f)
                val expenseHeight = day.expenseToman.toFloat() / maxValue * maxHeight
                val incomeHeight = day.incomeToman.toFloat() / maxValue * maxHeight

                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(center - barWidth - 2.dp.toPx(), size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(center + 2.dp.toPx(), size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(5.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            days.forEach { day ->
                Text(
                    text = day.label,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legend(expenseColor, "هزینه")
            Legend(incomeColor, "درآمد")
        }
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = text, fontSize = 10.sp)
    }
}

@Composable
private fun CategoryChart(categories: List<CategorySlice>) {
    if (categories.isEmpty()) {
        EmptyState("هنوز داده کافی نداریم")
        return
    }

    val total = categories.sumOf { it.amountToman }.coerceAtLeast(1)
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        Color(0xFF46B996),
        Color(0xFF81CDB4),
        Color(0xFFB7DFD2),
        Color(0xFF607D74),
        Color(0xFFA7B8B2)
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                var start = -90f
                categories.take(6).forEachIndexed { index, category ->
                    val sweep = category.amountToman.toFloat() / total * 360f
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(16.dp.toPx(), cap = StrokeCap.Butt)
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "کل",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyFormatter.compactToman(total),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.width(17.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.take(5).forEachIndexed { index, category ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(colors[index % colors.size], CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = category.name,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = MoneyFormatter.percent(
                            category.amountToman.toDouble() / total * 100
                        ),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun Insights(items: List<FinanceInsight>) {
    if (items.isEmpty()) {
        Panel { EmptyState("بعد از چند تراکنش، پیشنهادها اینجا ظاهر می‌شوند") }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items.forEach { insight ->
            val background = when (insight.tone) {
                InsightTone.GOOD -> Color(0xFFE0F5EC)
                InsightTone.WARNING -> Color(0xFFFFF0DC)
                InsightTone.INFO -> MaterialTheme.colorScheme.surfaceVariant
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = background
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text(
                            text = insight.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = insight.body,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionList(
    rows: List<TransactionEntity>,
    onClick: (TransactionEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Header("تراکنش‌ها", "تمام ورود و خروج‌ها")
        if (rows.isEmpty()) {
            EmptyState("هنوز تراکنشی نداریم")
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                items(rows, key = { it.id }) { tx ->
                    TransactionRow(
                        tx = tx,
                        modifier = Modifier.clickable { onClick(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewList(
    rows: List<TransactionEntity>,
    onClick: (TransactionEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Header("بررسی", "حدس هوشمند را تأیید کن")
        if (rows.isEmpty()) {
            EmptyState("همه تراکنش‌ها بررسی شده‌اند")
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                items(rows, key = { it.id }) { tx ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .clickable { onClick(tx) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = MoneyFormatter.display(tx.amount, tx.amountUnit),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = tx.merchantName ?: tx.bankName ?: "تراکنش بانکی",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssistChip(
                                    onClick = { onClick(tx) },
                                    label = { Text("بررسی") }
                                )
                            }
                            tx.suggestedReason?.let { suggestion ->
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider()
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "حدس: $suggestion",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${tx.suggestedCategory.orEmpty()} · اطمینان ${MoneyFormatter.percent((tx.suggestionConfidence ?: 0.0) * 100)}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(
    tx: TransactionEntity,
    modifier: Modifier = Modifier
) {
    val isIncome = tx.type == "INCOME"
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = if (isIncome) Color(0xFFE0F5EC) else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isIncome) Icons.Rounded.CheckCircle else Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = if (isIncome) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.merchantName ?: tx.note ?: tx.suggestedReason ?: tx.bankName ?: "تراکنش",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tx.category ?: tx.suggestedCategory ?: if (tx.status == "PENDING") "نیازمند بررسی" else "بدون دسته",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = (if (isIncome) "+ " else "− ") + MoneyFormatter.display(tx.amount, tx.amountUnit),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp,
                color = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AnalyticsScreen(snapshot: FinanceSnapshot) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Header("تحلیل مالی", "نمودار و پیشنهادهای قابل اقدام") }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                MetricCard("درآمد", snapshot.incomeToman, Modifier.weight(1f))
                MetricCard("هزینه", snapshot.expenseToman, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                MetricCard("خالص", snapshot.netToman, Modifier.weight(1f))
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.padding(15.dp)) {
                        Text(
                            text = "پس‌انداز",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = MoneyFormatter.percent(snapshot.savingsRate),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        item {
            Section("روند هفتگی", "")
            Panel { SevenDayChart(snapshot.days) }
            Spacer(Modifier.height(15.dp))
        }
        item {
            Section("سهم دسته‌ها", "")
            Panel { CategoryChart(snapshot.categories) }
            Spacer(Modifier.height(15.dp))
        }
        item {
            Section("پیشنهادها", "نکاتی که ارزش بررسی دارند")
            Insights(snapshot.insights)
        }
    }
}

@Composable
private fun MetricCard(title: String, amount: Long, modifier: Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(
                text = title,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = (if (amount < 0) "− " else "") + MoneyFormatter.compactToman(abs(amount)),
                fontSize = 18.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "تومان",
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSheet(
    transaction: TransactionEntity,
    onDismiss: () -> Unit,
    onAcceptSuggestion: () -> Unit,
    onSave: (String, String?) -> Unit
) {
    var category by remember(transaction.id) {
        mutableStateOf(transaction.suggestedCategory ?: transaction.category.orEmpty())
    }
    var reason by remember(transaction.id) {
        mutableStateOf(transaction.suggestedReason ?: transaction.note.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Text(
                text = "این تراکنش بابت چی بود؟",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = MoneyFormatter.display(transaction.amount, transaction.amountUnit),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = transaction.merchantName
                    ?: transaction.counterpartyHint
                    ?: transaction.bankName.orEmpty(),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (transaction.suggestedCategory != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("پیشنهاد هوشمند", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            transaction.suggestionConfidence?.let { confidence ->
                                Text(
                                    text = MoneyFormatter.percent(confidence * 100),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${transaction.suggestedCategory} · ${transaction.suggestedReason.orEmpty()}",
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        FilledTonalButton(onClick = onAcceptSuggestion) {
                            Text("همین درسته")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(Categories) { item ->
                    AssistChip(
                        onClick = { category = item },
                        label = { Text(item) },
                        leadingIcon = if (category == item) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("علت / توضیح") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    onSave(category, reason.takeIf { it.isNotBlank() })
                },
                enabled = category.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("ثبت و تأیید", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SettingsPage(
    vm: FinanceViewModel,
    patterns: List<SmsPatternEntity>,
    initialUrl: String,
    initialKey: String,
    lastError: String?,
    pendingSync: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var key by remember(initialKey) { mutableStateOf(initialKey) }
    var showPattern by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val permissions = buildList {
        add(Manifest.permission.READ_SMS)
        add(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    val hasSmsPermission =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Header("تنظیمات", "SMS، الگوها و Sync") }

        item {
            SettingCard("دسترسی پیامک", "خواندن خودکار تراکنش‌های بانکی") {
                if (hasSmsPermission) {
                    Text(
                        text = "فعال ✓",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Button(onClick = { permissionLauncher.launch(permissions) }) {
                        Text("فعال‌سازی")
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            SettingCard("وارد کردن پیامک‌های قبلی", "تاریخچه مالی را از Inbox بساز") {
                OutlinedButton(
                    onClick = {
                        if (!hasSmsPermission) {
                            permissionLauncher.launch(permissions)
                        } else {
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    SmsImporter.importInbox(context)
                                }
                                status = "${MoneyFormatter.toPersianDigits(result.imported.toString())} تراکنش وارد شد"
                            }
                        }
                    }
                ) {
                    Text("Import SMS")
                }
                status?.let { message ->
                    Text(
                        text = message,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            SettingCard("پشتیبان سرور", "FastAPI + SQLite") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("HTTPS Server URL") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it },
                        label = { Text("API Key") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Button(
                            onClick = {
                                vm.saveServer(url, key)
                                status = "ذخیره شد"
                            }
                        ) { Text("ذخیره") }
                        OutlinedButton(
                            onClick = {
                                vm.testServer { _, message -> status = message }
                            }
                        ) { Text("تست") }
                        IconButton(onClick = vm::syncNow) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Sync")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (lastError == null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (lastError == null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${MoneyFormatter.toPersianDigits(pendingSync.toString())} منتظر Sync",
                            fontSize = 10.sp
                        )
                    }
                    lastError?.let { error ->
                        Text(
                            text = error,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        item {
            SettingCard("الگوهای تشخیص", "بانک جدید را بدون کدنویسی اضافه کن") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${MoneyFormatter.toPersianDigits(patterns.size.toString())} الگو",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold
                    )
                    FilledTonalButton(onClick = { showPattern = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(" جدید")
                    }
                }
                patterns.take(6).forEach { pattern ->
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pattern.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = pattern.bankName,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pattern.enabled,
                            onCheckedChange = { vm.togglePattern(pattern, it) }
                        )
                    }
                }
            }
        }
    }

    if (showPattern) {
        PatternDialog(
            onDismiss = { showPattern = false },
            onSave = { name, bank, action, sender, terms, amount, balance, account, unit ->
                vm.addPattern(
                    name,
                    bank,
                    action,
                    sender,
                    terms,
                    amount,
                    balance,
                    account,
                    unit
                )
                showPattern = false
            }
        )
    }
}

@Composable
private fun SettingCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, fontWeight = FontWeight.ExtraBold)
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun PatternDialog(
    onDismiss: () -> Unit,
    onSave: (
        String,
        String,
        String,
        String?,
        String,
        String?,
        String?,
        String?,
        String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("EXPENSE") }
    var sender by remember { mutableStateOf("") }
    var terms by remember { mutableStateOf("") }
    var amountMarker by remember { mutableStateOf("مبلغ") }
    var balanceMarker by remember { mutableStateOf("مانده") }
    var accountMarker by remember { mutableStateOf("حساب") }
    var unit by remember { mutableStateOf("RIAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الگوی جدید", fontWeight = FontWeight.Black) },
        text = {
            LazyColumn(
                modifier = Modifier.height(480.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item {
                    Text(
                        text = "Regex لازم نیست؛ عبارت‌های ثابت پیامک را وارد کن.",
                        fontSize = 10.sp
                    )
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("نام الگو") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bank,
                        onValueChange = { bank = it },
                        label = { Text("بانک") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            "EXPENSE" to "برداشت",
                            "INCOME" to "واریز",
                            "IGNORE" to "نادیده"
                        ).forEach { (value, label) ->
                            AssistChip(
                                onClick = { action = value },
                                label = { Text(label) },
                                leadingIcon = if (action == value) {
                                    {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = sender,
                        onValueChange = { sender = it },
                        label = { Text("فرستنده شامل") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = terms,
                        onValueChange = { terms = it },
                        label = { Text("عبارت‌های ضروری؛ با | جدا کن") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = amountMarker,
                        onValueChange = { amountMarker = it },
                        label = { Text("کلمه قبل مبلغ") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = balanceMarker,
                        onValueChange = { balanceMarker = it },
                        label = { Text("کلمه قبل مانده") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = accountMarker,
                        onValueChange = { accountMarker = it },
                        label = { Text("کلمه قبل حساب") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        AssistChip(
                            onClick = { unit = "RIAL" },
                            label = { Text("ریال") },
                            leadingIcon = if (unit == "RIAL") {
                                { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp)) }
                            } else null
                        )
                        AssistChip(
                            onClick = { unit = "TOMAN" },
                            label = { Text("تومان") },
                            leadingIcon = if (unit == "TOMAN") {
                                { Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp)) }
                            } else null
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        name.trim(),
                        bank.trim(),
                        action,
                        sender.trim().takeIf { it.isNotEmpty() },
                        terms.trim(),
                        amountMarker.trim().takeIf { it.isNotEmpty() },
                        balanceMarker.trim().takeIf { it.isNotEmpty() },
                        accountMarker.trim().takeIf { it.isNotEmpty() },
                        unit
                    )
                },
                enabled = name.isNotBlank() && bank.isNotBlank()
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun EmptyState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}
