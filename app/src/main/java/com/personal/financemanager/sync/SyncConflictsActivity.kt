package com.personal.financemanager.sync

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.personal.financemanager.security.AppSecurityCoordinator
import com.personal.financemanager.security.PrivacyPreferences
import com.personal.financemanager.ui.theme.FinanceManagerTheme
import com.personal.financemanager.ui.MoneyFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Internal activity. The security bootstrap opens the biometric gate; this screen
 * remains opaque until authentication succeeds, including the first resume frame.
 */
class SyncConflictsActivity : ComponentActivity() {
    private var locked by mutableStateOf(true)
    private var busy by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var conflicts by mutableStateOf<List<SyncV2Coordinator.ConflictView>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        locked = AppSecurityCoordinator.shouldAuthenticate(PrivacyPreferences.get(this))
        setContent {
            FinanceManagerTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) {
                        if (locked) {
                            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) { Text("برنامه قفل است") }
                        } else {
                            val hideAmounts = PrivacyPreferences.get(this).hideAmounts
                            LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                item {
                                    Text("بررسی تعارض‌ها", style = MaterialTheme.typography.headlineSmall)
                                    Text("هر دو نسخه حفظ شده‌اند. نسخه‌ای را که باید برای همگام‌سازی استفاده شود انتخاب کنید؛ نسخهٔ دیگر در سابقهٔ تعارض سرور باقی می‌ماند.")
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        TextButton(onClick = ::reload, enabled = !busy) { Text("بارگذاری دوباره") }
                                        TextButton(onClick = { finish() }) { Text("بازگشت") }
                                    }
                                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                    if (!busy && error == null && conflicts.isEmpty()) Text("تعارضی برای بررسی وجود ندارد.")
                                }
                                items(conflicts, key = { it.record.getString("id") }) { view ->
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(kindTitle(view.local.kind, view.local.payload), style = MaterialTheme.typography.titleMedium)
                                            Text("نسخهٔ دستگاه", style = MaterialTheme.typography.titleSmall)
                                            Text(payloadSummary(view.local.payload, hideAmounts))
                                            HorizontalDivider()
                                            Text("نسخهٔ فعلی سرور", style = MaterialTheme.typography.titleSmall)
                                            Text(payloadSummary(view.record.optJSONObject("server_payload"), hideAmounts))
                                            Button(onClick = { choose(view, "local") }, enabled = !busy,
                                                modifier = Modifier.fillMaxWidth()) { Text("انتخاب نسخهٔ دستگاه") }
                                            OutlinedButton(onClick = { choose(view, "server") },
                                                enabled = !busy && !view.record.isNull("server_payload"),
                                                modifier = Modifier.fillMaxWidth()) { Text("انتخاب نسخهٔ سرور") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        locked = AppSecurityCoordinator.shouldAuthenticate(PrivacyPreferences.get(this))
        if (!locked) reload()
    }

    override fun onPause() {
        locked = true
        super.onPause()
    }

    private fun reload() {
        if (busy || locked) return
        busy = true
        error = null
        lifecycleScope.launch {
            try {
                conflicts = withContext(Dispatchers.IO) { SyncV2Coordinator.conflicts(applicationContext) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = SyncV2Coordinator.errorMessage(failure)
            } catch (_: LinkageError) {
                error = "باز کردن پایگاه دادهٔ رمزگذاری‌شده ممکن نشد."
            } finally { busy = false }
        }
    }

    private fun choose(view: SyncV2Coordinator.ConflictView, choice: String) {
        if (busy || locked) return
        busy = true
        error = null
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    SyncV2Coordinator.resolve(applicationContext, view, choice)
                    SyncScheduler.enqueueNow(applicationContext)
                }
                conflicts = conflicts.filter { it.record.getString("id") != view.record.getString("id") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = SyncV2Coordinator.errorMessage(failure)
            } catch (_: LinkageError) {
                error = "باز کردن پایگاه دادهٔ رمزگذاری‌شده ممکن نشد."
            } finally { busy = false }
        }
    }
}

private fun kindTitle(kind: String, payload: JSONObject): String = when (kind) {
    "transactions" -> "تراکنش"
    "learning_rules" -> when (payload.optString("match_type")) {
        "INSTALLMENT_PAYMENT" -> "انتخاب برنامهٔ قسطی"
        "INSTALLMENT_PLAN" -> "تعداد کل اقساط"
        else -> "قانون دسته‌بندی"
    }
    "budgets" -> "بودجه"
    "wealth_items" -> "دارایی، بدهی یا طلب"
    "financial_goals" -> "هدف مالی"
    else -> "جابه‌جایی هدف مالی"
}

private val conflictLabels = linkedMapOf(
    "title" to "عنوان", "type" to "نوع تراکنش", "kind" to "نوع دارایی", "amount" to "مبلغ",
    "amount_unit" to "واحد مبلغ", "amount_toman" to "مبلغ (تومان)", "monthly_limit_toman" to "سقف ماهانه (تومان)",
    "target_amount_toman" to "مبلغ هدف (تومان)", "balance_after" to "مانده", "balance_unit" to "واحد مانده",
    "bank_name" to "بانک", "account_hint" to "حساب", "transaction_at" to "تاریخ تراکنش", "occurred_at" to "تاریخ جابه‌جایی",
    "target_date_at" to "مهلت هدف", "category" to "دسته", "subcategory" to "زیردسته", "note" to "یادداشت",
    "status" to "وضعیت", "source" to "منبع", "merchant_name" to "فروشنده", "counterparty_hint" to "طرف حساب",
    "context_kind" to "نوع ارتباط", "context_amount" to "مبلغ مرتبط", "context_amount_unit" to "واحد مبلغ مرتبط",
    "fee_amount" to "کارمزد", "tags" to "برچسب‌ها", "splits" to "تقسیم مبلغ", "priority" to "اولویت",
    "enabled" to "فعال", "include_in_net_worth" to "محاسبه در خالص دارایی", "match_type" to "نوع تطبیق",
    "display_value" to "عنوان تطبیق", "match_value" to "مقدار تطبیق", "reason" to "دلیل",
    "confirmations" to "تأییدها", "corrections" to "اصلاح‌ها", "confidence" to "اطمینان",
    "suggested_category" to "دستهٔ پیشنهادی", "suggested_reason" to "دلیل پیشنهاد", "suggestion_confidence" to "اطمینان پیشنهاد",
    "received_at" to "تاریخ دریافت", "created_at" to "تاریخ ایجاد", "updated_at" to "تاریخ ویرایش", "deleted_at" to "حذف شده در",
    "goal_id" to "شناسهٔ هدف مرتبط", "sender" to "فرستندهٔ پیام", "raw_sms" to "متن پاک‌سازی‌شدهٔ پیام"
)
private val moneyFields = setOf("amount", "amount_toman", "monthly_limit_toman", "target_amount_toman", "balance_after", "context_amount", "fee_amount", "splits")

private fun payloadSummary(payload: JSONObject?, hideAmounts: Boolean): String {
    if (payload == null) return "رکورد موجود نیست؛ بازیابی سرور نیازمند بررسی است."
    val installment = payload.optString("match_type") in setOf("INSTALLMENT_PAYMENT", "INSTALLMENT_PLAN")
    return conflictLabels.entries.filter { payload.has(it.key) &&
        !(payload.optString("match_type") == "INSTALLMENT_PAYMENT" && it.key == "confirmations") &&
        (!installment || it.key !in setOf("match_type", "match_value", "reason", "corrections", "confidence")) }.joinToString("\n") { (key, defaultLabel) ->
        val label = if (installment && key == "display_value") "برنامهٔ قسطی"
            else if (installment && key == "confirmations") "تعداد کل اقساط" else defaultLabel
        val value = when {
            payload.isNull(key) -> if (key == "deleted_at") "حذف نشده" else "—"
            hideAmounts && key in moneyFields -> "••••"
            key.endsWith("_at") -> java.text.SimpleDateFormat("yyyy/MM/dd HH:mm:ss", java.util.Locale("fa")).format(java.util.Date(payload.getLong(key)))
            key == "enabled" || key == "include_in_net_worth" -> if (payload.optString(key) in listOf("true", "1")) "بله" else "خیر"
            else -> MoneyFormatter.toPersianDigits(conflictValueLabel(key, payload.get(key).toString()))
        }
        "$label: $value"
    }
}

private fun conflictValueLabel(key: String, value: String): String {
    if (key !in setOf("type", "kind", "amount_unit", "balance_unit", "context_amount_unit", "status", "source", "priority")) return value
    return when (value) {
        "EXPENSE" -> "هزینه"; "INCOME" -> "درآمد"; "TRANSFER" -> "انتقال"
        "RIAL" -> "ریال"; "TOMAN" -> "تومان"; "UNKNOWN" -> "نامشخص"
        "ASSET" -> "دارایی"; "LIABILITY" -> "بدهی"; "RECEIVABLE" -> "طلب"
        "CONFIRMED" -> "تأیید شده"; "PENDING" -> "در انتظار بررسی"; "REJECTED" -> "رد شده"
        "ACTIVE" -> "فعال"; "COMPLETED" -> "تکمیل شده"; "CANCELLED" -> "لغو شده"
        "HIGH" -> "بالا"; "MEDIUM" -> "متوسط"; "LOW" -> "کم"
        "SMS" -> "پیامک"; "MANUAL" -> "دستی"
        else -> value
    }
}
