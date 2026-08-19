package com.personal.financemanager.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.weight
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

private val Categories = listOf("خوراک", "خرید", "حمل‌ونقل", "خانه", "قبوض و ارتباطات", "درمان", "آموزش", "سرمایه‌گذاری", "کسب‌وکار", "تفریح", "انتقال", "سایر")
private enum class AppTab(val title: String) { HOME("خانه"), TRANSACTIONS("تراکنش‌ها"), REVIEW("بررسی"), ANALYTICS("تحلیل"), SETTINGS("تنظیمات") }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
            NavigationBar(modifier = Modifier.navigationBarsPadding(), tonalElevation = 0.dp) {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = {
                            Box {
                                Icon(when (item) {
                                    AppTab.HOME -> Icons.Rounded.Home
                                    AppTab.TRANSACTIONS -> Icons.Rounded.ReceiptLong
                                    AppTab.REVIEW -> Icons.Rounded.NotificationsActive
                                    AppTab.ANALYTICS -> Icons.Rounded.Analytics
                                    AppTab.SETTINGS -> Icons.Rounded.Settings
                                }, contentDescription = item.title)
                                if (item == AppTab.REVIEW && pending.isNotEmpty()) {
                                    Surface(Modifier.align(Alignment.TopStart).size(16.dp), shape = CircleShape, color = MaterialTheme.colorScheme.error) {
                                        Box(contentAlignment = Alignment.Center) { Text(MoneyFormatter.toPersianDigits(pending.size.coerceAtMost(9).toString()), fontSize = 9.sp, color = MaterialTheme.colorScheme.onError) }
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
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                AppTab.HOME -> Home(snapshot, transactions, pending.size) { tab = AppTab.REVIEW }
                AppTab.TRANSACTIONS -> TransactionList(transactions) { selected = it }
                AppTab.REVIEW -> ReviewList(pending) { selected = it }
                AppTab.ANALYTICS -> Analytics(snapshot)
                AppTab.SETTINGS -> SettingsPage(vm, patterns, serverState.baseUrl, serverState.apiKey, serverState.lastError, pendingSync)
            }
        }
    }

    selected?.let { tx ->
        ReviewSheet(tx, onDismiss = { selected = null }, onAccept = { vm.acceptSuggestion(tx); selected = null }) { category, reason ->
            vm.confirm(tx, category, reason); selected = null
        }
    }
}

@Composable private fun Header(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Surface(Modifier.size(44.dp), shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.AccountBalanceWallet, null, tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable private fun Home(snapshot: FinanceSnapshot, transactions: List<TransactionEntity>, pending: Int, onReview: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Header("مدیریت مالی", "پولت کجا می‌رود؟") }
        item { Hero(snapshot); Spacer(Modifier.height(12.dp)) }
        if (pending > 0) item { PendingCard(pending, onReview); Spacer(Modifier.height(14.dp)) }
        item { Section("روند ۷ روز اخیر", "هزینه و درآمد"); Panel { SevenDayChart(snapshot.days) }; Spacer(Modifier.height(16.dp)) }
        item { Section("ترکیب هزینه‌ها", "این ماه"); Panel { CategoryChart(snapshot.categories) }; Spacer(Modifier.height(16.dp)) }
        item { Section("Suggestion", "بر اساس رفتار مالی واقعی"); Insights(snapshot.insights); Spacer(Modifier.height(16.dp)) }
        item { Section("آخرین تراکنش‌ها", "") }
        items(transactions.take(5), key = { it.id }) { TransactionRow(it) }
    }
}

@Composable private fun Hero(snapshot: FinanceSnapshot) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
        Column(Modifier.padding(22.dp)) {
            Text("خالص این ماه", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .75f))
            Text((if (snapshot.netToman >= 0) "+ " else "− ") + MoneyFormatter.compactToman(abs(snapshot.netToman)) + " تومان", color = MaterialTheme.colorScheme.onPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroMetric("درآمد", snapshot.incomeToman, Modifier.weight(1f)); HeroMetric("هزینه", snapshot.expenseToman, Modifier.weight(1f))
                Column(Modifier.weight(1f)) { Text("پس‌انداز", color = MaterialTheme.colorScheme.onPrimary.copy(alpha=.7f), fontSize=10.sp); Text(MoneyFormatter.percent(snapshot.savingsRate), color=MaterialTheme.colorScheme.onPrimary, fontWeight=FontWeight.Bold) }
            }
        }
    }
}
@Composable private fun HeroMetric(label: String, amount: Long, modifier: Modifier) = Column(modifier) { Text(label, color=MaterialTheme.colorScheme.onPrimary.copy(alpha=.7f), fontSize=10.sp); Text(MoneyFormatter.compactToman(amount), color=MaterialTheme.colorScheme.onPrimary, fontWeight=FontWeight.Bold) }

@Composable private fun PendingCard(count: Int, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp).clickable(onClick=onClick), shape=RoundedCornerShape(20.dp), color=MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint=MaterialTheme.colorScheme.primary); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text("${MoneyFormatter.toPersianDigits(count.toString())} تراکنش نیازمند بررسی", fontWeight=FontWeight.Bold); Text("پیشنهاد هوشمند را تأیید یا اصلاح کن", fontSize=11.sp, color=MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint=MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable private fun Section(title: String, subtitle: String) { Column(Modifier.fillMaxWidth().padding(horizontal=20.dp, vertical=7.dp)) { Text(title, fontWeight=FontWeight.ExtraBold); if (subtitle.isNotBlank()) Text(subtitle, fontSize=10.sp, color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun Panel(content: @Composable () -> Unit) = Card(Modifier.fillMaxWidth().padding(horizontal=16.dp), shape=RoundedCornerShape(24.dp)) { Box(Modifier.padding(18.dp)) { content() } }

@Composable private fun SevenDayChart(days: List<DayPoint>) {
    val expense = MaterialTheme.colorScheme.primary; val income = MaterialTheme.colorScheme.primaryContainer
    val maxValue = max(1L, days.maxOfOrNull { max(it.expenseToman, it.incomeToman) } ?: 1L)
    Column(Modifier.fillMaxWidth().height(190.dp)) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val w = size.width / max(1, days.size); val maxH = size.height - 8.dp.toPx()
            days.forEachIndexed { i, d ->
                val center = w*i + w/2; val bw = minOf(12.dp.toPx(), w*.2f)
                val eh = d.expenseToman.toFloat()/maxValue*maxH; val ih = d.incomeToman.toFloat()/maxValue*maxH
                drawRoundRect(expense, Offset(center-bw-2.dp.toPx(), size.height-eh), Size(bw, eh), CornerRadius(5.dp.toPx()))
                drawRoundRect(income, Offset(center+2.dp.toPx(), size.height-ih), Size(bw, ih), CornerRadius(5.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceAround) { days.forEach { Text(it.label, fontSize=9.sp, color=MaterialTheme.colorScheme.onSurfaceVariant) } }
        Spacer(Modifier.height(7.dp)); Row(horizontalArrangement=Arrangement.spacedBy(14.dp)) { Legend(expense,"هزینه"); Legend(income,"درآمد") }
    }
}
@Composable private fun Legend(color: Color, text: String) = Row(verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(color, CircleShape)); Spacer(Modifier.width(5.dp)); Text(text,fontSize=10.sp) }

@Composable private fun CategoryChart(categories: List<CategorySlice>) {
    if (categories.isEmpty()) { Empty("هنوز داده کافی نداریم"); return }
    val total = categories.sumOf { it.amountToman }.coerceAtLeast(1); val colors = listOf(MaterialTheme.colorScheme.primary,Color(0xFF46B996),Color(0xFF81CDB4),Color(0xFFB7DFD2),Color(0xFF607D74),Color(0xFFA7B8B2))
    Row(verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(120.dp), contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { var start=-90f; categories.take(6).forEachIndexed { i,c -> val sweep=c.amountToman.toFloat()/total*360f; drawArc(colors[i%colors.size],start,sweep,false,style=Stroke(16.dp.toPx(),cap=StrokeCap.Butt)); start+=sweep } }
            Column(horizontalAlignment=Alignment.CenterHorizontally) { Text("کل",fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant); Text(MoneyFormatter.compactToman(total),fontWeight=FontWeight.Bold,fontSize=12.sp) }
        }
        Spacer(Modifier.width(17.dp)); Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) { categories.take(5).forEachIndexed { i,c -> Row(verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(8.dp).background(colors[i%colors.size],CircleShape)); Spacer(Modifier.width(6.dp)); Text(c.name,Modifier.weight(1f),fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis); Text(MoneyFormatter.percent(c.amountToman.toDouble()/total*100),fontSize=10.sp,fontWeight=FontWeight.Bold) } } }
    }
}

@Composable private fun Insights(items: List<FinanceInsight>) {
    if (items.isEmpty()) { Panel { Empty("بعد از چند تراکنش، پیشنهادها اینجا ظاهر می‌شوند") }; return }
    Column(verticalArrangement=Arrangement.spacedBy(9.dp)) { items.forEach { insight ->
        val bg = when(insight.tone){ InsightTone.GOOD->Color(0xFFE0F5EC); InsightTone.WARNING->Color(0xFFFFF0DC); InsightTone.INFO->MaterialTheme.colorScheme.surfaceVariant }
        Surface(Modifier.fillMaxWidth().padding(horizontal=16.dp),shape=RoundedCornerShape(20.dp),color=bg) { Row(Modifier.padding(15.dp),verticalAlignment=Alignment.Top) { Icon(Icons.Rounded.AutoAwesome,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(20.dp)); Spacer(Modifier.width(9.dp)); Column { Text(insight.title,fontWeight=FontWeight.Bold,fontSize=12.sp); Text(insight.body,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=17.sp) } } }
    } }
}

@Composable private fun TransactionList(rows: List<TransactionEntity>, onClick:(TransactionEntity)->Unit) = Column(Modifier.fillMaxSize()) { Header("تراکنش‌ها","تمام ورود و خروج‌ها"); if(rows.isEmpty()) Empty("هنوز تراکنشی نداریم") else LazyColumn(contentPadding=PaddingValues(bottom=20.dp)){ items(rows,key={it.id}){ TransactionRow(it,Modifier.clickable{onClick(it)}) } } }
@Composable private fun ReviewList(rows: List<TransactionEntity>, onClick:(TransactionEntity)->Unit) = Column(Modifier.fillMaxSize()) { Header("بررسی","حدس هوشمند را تأیید کن"); if(rows.isEmpty()) Empty("همه تراکنش‌ها بررسی شده‌اند") else LazyColumn(contentPadding=PaddingValues(bottom=20.dp)){ items(rows,key={it.id}){ tx -> Card(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp).clickable{onClick(tx)},shape=RoundedCornerShape(20.dp)){ Column(Modifier.padding(16.dp)){ Row(verticalAlignment=Alignment.CenterVertically){ Column(Modifier.weight(1f)){Text(MoneyFormatter.display(tx.amount,tx.amountUnit),fontSize=17.sp,fontWeight=FontWeight.Black);Text(tx.merchantName?:tx.bankName?:"تراکنش بانکی",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}; AssistChip(onClick={onClick(tx)},label={Text("بررسی")})}; tx.suggestedReason?.let{ Spacer(Modifier.height(10.dp)); HorizontalDivider(); Spacer(Modifier.height(8.dp)); Text("حدس: $it",fontSize=11.sp,fontWeight=FontWeight.Bold); Text("${tx.suggestedCategory.orEmpty()} · اطمینان ${MoneyFormatter.percent((tx.suggestionConfidence?:0.0)*100)}",fontSize=10.sp,color=MaterialTheme.colorScheme.primary) } } } } } }

@Composable private fun TransactionRow(tx:TransactionEntity,modifier:Modifier=Modifier){ val income=tx.type=="INCOME"; Surface(modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),shape=RoundedCornerShape(18.dp)){ Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){ Surface(Modifier.size(40.dp),shape=CircleShape,color=if(income)Color(0xFFE0F5EC) else MaterialTheme.colorScheme.surfaceVariant){Box(contentAlignment=Alignment.Center){Icon(if(income)Icons.Rounded.CheckCircle else Icons.Rounded.ReceiptLong,null,tint=if(income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)}}; Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)){Text(tx.merchantName?:tx.note?:tx.suggestedReason?:tx.bankName?:"تراکنش",fontWeight=FontWeight.Bold,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis);Text(tx.category?:tx.suggestedCategory?:if(tx.status=="PENDING")"نیازمند بررسی" else "بدون دسته",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}; Text((if(income)"+ " else "− ")+MoneyFormatter.display(tx.amount,tx.amountUnit),fontWeight=FontWeight.ExtraBold,fontSize=12.sp,color=if(income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) } } }

@Composable private fun Analytics(snapshot:FinanceSnapshot)=LazyColumn(contentPadding=PaddingValues(bottom=24.dp)){ item{Header("تحلیل مالی","نمودار و پیشنهادهای قابل اقدام")}; item{Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)){Metric("درآمد",snapshot.incomeToman,Modifier.weight(1f));Metric("هزینه",snapshot.expenseToman,Modifier.weight(1f))};Spacer(Modifier.height(10.dp));Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)){Metric("خالص",snapshot.netToman,Modifier.weight(1f));Card(Modifier.weight(1f),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(15.dp)){Text("پس‌انداز",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(MoneyFormatter.percent(snapshot.savingsRate),fontSize=20.sp,fontWeight=FontWeight.Black)}}};Spacer(Modifier.height(16.dp))}; item{Section("روند هفتگی","");Panel{SevenDayChart(snapshot.days)};Spacer(Modifier.height(15.dp))};item{Section("سهم دسته‌ها","");Panel{CategoryChart(snapshot.categories)};Spacer(Modifier.height(15.dp))};item{Section("Suggestion","نکاتی که ارزش بررسی دارند");Insights(snapshot.insights)} }
@Composable private fun Metric(title:String,amount:Long,modifier:Modifier)=Card(modifier,shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(15.dp)){Text(title,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text((if(amount<0)"− " else "")+MoneyFormatter.compactToman(abs(amount)),fontSize=18.sp,fontWeight=FontWeight.Black);Text("تومان",fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ReviewSheet(tx:TransactionEntity,onDismiss:()->Unit,onAccept:()->Unit,onSave:(String,String?)->Unit){ var cat by remember(tx.id){mutableStateOf(tx.suggestedCategory?:tx.category.orEmpty())};var reason by remember(tx.id){mutableStateOf(tx.suggestedReason?:tx.note.orEmpty())};ModalBottomSheet(onDismissRequest=onDismiss,shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp)){Column(Modifier.padding(horizontal=20.dp).padding(bottom=30.dp)){Text("این تراکنش بابت چی بود؟",fontSize=20.sp,fontWeight=FontWeight.Black);Text(MoneyFormatter.display(tx.amount,tx.amountUnit),fontSize=24.sp,fontWeight=FontWeight.Black,color=MaterialTheme.colorScheme.primary);Text(tx.merchantName?:tx.counterpartyHint?:tx.bankName.orEmpty(),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);if(tx.suggestedCategory!=null){Spacer(Modifier.height(14.dp));Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.primaryContainer){Column(Modifier.padding(14.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.AutoAwesome,null,tint=MaterialTheme.colorScheme.primary);Spacer(Modifier.width(7.dp));Text("پیشنهاد هوشمند",fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));tx.suggestionConfidence?.let{Text(MoneyFormatter.percent(it*100),fontSize=11.sp,fontWeight=FontWeight.Bold)}};Text("${tx.suggestedCategory} · ${tx.suggestedReason.orEmpty()}",fontSize=12.sp);Spacer(Modifier.height(6.dp));FilledTonalButton(onClick=onAccept){Text("همین درسته")}}}};Spacer(Modifier.height(14.dp));FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Categories.forEach{item->AssistChip(onClick={cat=item},label={Text(item)},leadingIcon=if(cat==item){{Icon(Icons.Rounded.CheckCircle,null,Modifier.size(15.dp))}}else null)}};Spacer(Modifier.height(12.dp));OutlinedTextField(reason,{reason=it},label={Text("علت / توضیح")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp));Spacer(Modifier.height(12.dp));Button(onClick={if(cat.isNotBlank())onSave(cat,reason.takeIf{it.isNotBlank()})},enabled=cat.isNotBlank(),modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(16.dp)){Text("ثبت و تأیید",fontWeight=FontWeight.Bold)}}}}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SettingsPage(vm:FinanceViewModel,patterns:List<SmsPatternEntity>,initialUrl:String,initialKey:String,lastError:String?,pendingSync:Int){val context=LocalContext.current;val scope= rememberCoroutineScope();var url by remember(initialUrl){mutableStateOf(initialUrl)};var key by remember(initialKey){mutableStateOf(initialKey)};var showPattern by remember{mutableStateOf(false)};var status by remember{mutableStateOf<String?>(null)};val perms=buildList{add(Manifest.permission.READ_SMS);add(Manifest.permission.RECEIVE_SMS);if(Build.VERSION.SDK_INT>=33)add(Manifest.permission.POST_NOTIFICATIONS)}.toTypedArray();val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){};val hasSms=ContextCompat.checkSelfPermission(context,Manifest.permission.READ_SMS)==PackageManager.PERMISSION_GRANTED&&ContextCompat.checkSelfPermission(context,Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED;LazyColumn(contentPadding=PaddingValues(bottom=24.dp)){item{Header("تنظیمات","SMS، الگوها و Sync")};item{SettingCard("دسترسی پیامک","خواندن خودکار تراکنش‌های بانکی"){if(hasSms)Text("فعال ✓",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)else Button(onClick={launcher.launch(perms)}){Text("فعال‌سازی")}};Spacer(Modifier.height(9.dp))};item{SettingCard("وارد کردن پیامک‌های قبلی","تاریخچه مالی را از Inbox بساز"){OutlinedButton(onClick={if(!hasSms)launcher.launch(perms)else scope.launch{val r=withContext(Dispatchers.IO){SmsImporter.importInbox(context)};status="${MoneyFormatter.toPersianDigits(r.imported.toString())} تراکنش وارد شد"}}){Text("Import SMS")};status?.let{Text(it,fontSize=10.sp,color=MaterialTheme.colorScheme.primary)}};Spacer(Modifier.height(9.dp))};item{SettingCard("پشتیبان سرور","FastAPI + SQLite"){Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(url,{url=it},label={Text("HTTPS Server URL")},modifier=Modifier.fillMaxWidth(),singleLine=true);OutlinedTextField(key,{key=it},label={Text("API Key")},modifier=Modifier.fillMaxWidth(),singleLine=true);Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){Button(onClick={vm.saveServer(url,key);status="ذخیره شد"}){Text("ذخیره")};OutlinedButton(onClick={vm.testServer{_,m->status=m}}){Text("تست")};IconButton(onClick=vm::syncNow){Icon(Icons.Rounded.Sync,null)}};Row(verticalAlignment=Alignment.CenterVertically){Icon(if(lastError==null)Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,null,tint=if(lastError==null)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Spacer(Modifier.width(6.dp));Text("${MoneyFormatter.toPersianDigits(pendingSync.toString())} منتظر Sync",fontSize=10.sp)};lastError?.let{Text(it,fontSize=9.sp,color=MaterialTheme.colorScheme.error)}}};Spacer(Modifier.height(9.dp))};item{SettingCard("الگوهای تشخیص","بانک جدید را بدون کدنویسی اضافه کن"){Row(verticalAlignment=Alignment.CenterVertically){Text("${MoneyFormatter.toPersianDigits(patterns.size.toString())} الگو",Modifier.weight(1f),fontWeight=FontWeight.Bold);FilledTonalButton(onClick={showPattern=true}){Icon(Icons.Rounded.Add,null,Modifier.size(16.dp));Text(" جدید")}};patterns.take(6).forEach{p->HorizontalDivider(Modifier.padding(vertical=6.dp));Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name,fontSize=11.sp,fontWeight=FontWeight.Bold);Text(p.bankName,fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)};Switch(p.enabled,{vm.togglePattern(p,it)})}}}}};if(showPattern)PatternDialog(onDismiss={showPattern=false}){n,b,a,s,t,am,bm,ac,u->vm.addPattern(n,b,a,s,t,am,bm,ac,u);showPattern=false}}

@Composable private fun SettingCard(title:String,subtitle:String,content:@Composable()->Unit)=Card(Modifier.fillMaxWidth().padding(horizontal=16.dp),shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(16.dp)){Text(title,fontWeight=FontWeight.ExtraBold);Text(subtitle,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(10.dp));content()}}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun PatternDialog(onDismiss:()->Unit,onSave:(String,String,String,String?,String,String?,String?,String?,String)->Unit){var name by remember{mutableStateOf("")};var bank by remember{mutableStateOf("")};var action by remember{mutableStateOf("EXPENSE")};var sender by remember{mutableStateOf("")};var terms by remember{mutableStateOf("")};var amount by remember{mutableStateOf("مبلغ")};var balance by remember{mutableStateOf("مانده")};var account by remember{mutableStateOf("حساب")};var unit by remember{mutableStateOf("RIAL")};AlertDialog(onDismissRequest=onDismiss,title={Text("الگوی جدید",fontWeight=FontWeight.Black)},text={LazyColumn(verticalArrangement=Arrangement.spacedBy(7.dp)){item{Text("Regex لازم نیست؛ عبارت‌های ثابت پیامک را وارد کن.",fontSize=10.sp)};item{OutlinedTextField(name,{name=it},label={Text("نام الگو")})};item{OutlinedTextField(bank,{bank=it},label={Text("بانک")})};item{FlowRow(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("EXPENSE" to "برداشت","INCOME" to "واریز","IGNORE" to "نادیده").forEach{(v,l)->AssistChip(onClick={action=v},label={Text(l)})}}};item{OutlinedTextField(sender,{sender=it},label={Text("فرستنده شامل")})};item{OutlinedTextField(terms,{terms=it},label={Text("عبارت‌های ضروری")})};if(action!="IGNORE"){item{OutlinedTextField(amount,{amount=it},label={Text("کلمه قبل مبلغ")})};item{OutlinedTextField(balance,{balance=it},label={Text("کلمه قبل مانده")})};item{OutlinedTextField(account,{account=it},label={Text("کلمه قبل حساب")})};item{Row{AssistChip(onClick={unit="RIAL"},label={Text("ریال")});Spacer(Modifier.width(6.dp));AssistChip(onClick={unit="TOMAN"},label={Text("تومان")})}}}}},confirmButton={TextButton(onClick={if(name.isNotBlank())onSave(name,bank,action,sender.takeIf{it.isNotBlank()},terms,amount.takeIf{it.isNotBlank()},balance.takeIf{it.isNotBlank()},account.takeIf{it.isNotBlank()},unit)}){Text("ذخیره")}},dismissButton={TextButton(onClick=onDismiss){Text("انصراف")}})}

@Composable private fun Empty(text:String)=Box(Modifier.fillMaxWidth().padding(30.dp),contentAlignment=Alignment.Center){Text(text,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=11.sp)}
