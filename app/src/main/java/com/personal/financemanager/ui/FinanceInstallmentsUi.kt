package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.financemanager.ui.theme.FinanceSpacing
import com.personal.financemanager.ui.theme.FinanceThemeTokens
import java.time.Instant
import java.time.ZoneId

private fun hiddenOr(visible: Boolean, value: String) = if (visible) value else "••••"

internal fun dueLabel(series: InstallmentSeries, nowMillis: Long): String {
    if (series.finished) return "تسویه شده"
    val days = series.daysUntilDue(nowMillis)
    val date = PersianDateFormatter.format(Instant.ofEpochMilli(series.nextDueAt).atZone(ZoneId.systemDefault()).toLocalDate())
    return when {
        series.overdue(nowMillis) -> "${MoneyFormatter.toPersianDigits((-days).toString())} روز از سررسید گذشته"
        days < 0L -> "سررسید همین روزها"
        days == 0L -> "سررسید امروز"
        else -> "قسط بعدی $date · ${MoneyFormatter.toPersianDigits(days.toString())} روز دیگر"
    }
}

/** Totals across active plans: this month's instalments and what is still owed. */
@Composable
internal fun InstallmentSummaryCard(
    series: List<InstallmentSeries>,
    amountsVisible: Boolean,
    remindersEnabled: Boolean = true,
    onRemindersChange: (Boolean) -> Unit = {}
) {
    val active = series.filterNot { it.finished }
    val monthly = active.sumOf { it.amountToman * 30 / it.intervalDays.coerceAtLeast(1) }
    val knownRemaining = active.mapNotNull { it.remainingToman }.sum()
    val unknown = active.count { it.totalCount == null }
    FinanceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.pageHorizontal)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(Icons.Rounded.Payments, contentDescription = null, tone = FinanceTone.WARNING)
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text("اقساط فعال", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${MoneyFormatter.toPersianDigits(active.size.toString())} برنامه قسطی · حدود ${hiddenOr(amountsVisible, MoneyFormatter.fullToman(monthly))} در ماه",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (knownRemaining > 0L || unknown > 0) {
            Spacer(Modifier.height(FinanceSpacing.sm))
            Text(
                buildString {
                    if (knownRemaining > 0L) append("مانده بدهی: ${hiddenOr(amountsVisible, MoneyFormatter.fullToman(knownRemaining))}")
                    if (unknown > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("تعداد کل اقساط ${MoneyFormatter.toPersianDigits(unknown.toString())} برنامه را وارد کنید تا مانده حساب شود")
                    }
                    if (knownRemaining > 0L) {
                        append("\nمانده اقساط جزو بدهی‌ها در ارزش خالص حساب می‌شود؛ اگر همین وام را جداگانه در «دارایی و بدهی» ثبت کرده‌اید، یکی را حذف کنید تا دوبار شمرده نشود.")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(FinanceSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("یادآور سررسید", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "دو روز قبل، روز سررسید و اگر قسطی عقب بیفتد",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = remindersEnabled, onCheckedChange = onRemindersChange)
        }
    }
}

@Composable
internal fun InstallmentCard(
    series: InstallmentSeries,
    amountsVisible: Boolean,
    nowMillis: Long,
    onSetTotal: () -> Unit
) {
    val semantic = FinanceThemeTokens.colors
    val overdue = series.overdue(nowMillis)
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = onSetTotal
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FinanceIconTile(
                icon = when {
                    series.finished -> Icons.Rounded.CheckCircle
                    overdue -> Icons.Rounded.WarningAmber
                    else -> Icons.Rounded.Event
                },
                contentDescription = null,
                tone = when {
                    series.finished -> FinanceTone.SUCCESS
                    overdue -> FinanceTone.ERROR
                    else -> FinanceTone.WARNING
                }
            )
            Spacer(Modifier.width(FinanceSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    MoneyFormatter.toPersianDigits(maskSensitiveSms(series.title)),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    dueLabel(series, nowMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                hiddenOr(amountsVisible, MoneyFormatter.fullToman(series.amountToman)),
                style = MaterialTheme.typography.titleSmall
            )
        }
        Spacer(Modifier.height(FinanceSpacing.sm))
        val total = series.totalCount
        if (total != null) {
            LinearProgressIndicator(
                progress = { (series.paidCount.toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = semantic.gold,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(FinanceSpacing.xs)) {
            FinanceStatusPill(
                text = if (total != null) {
                    "${MoneyFormatter.toPersianDigits(series.paidCount.toString())} از ${MoneyFormatter.toPersianDigits(total.toString())} قسط"
                } else {
                    "${MoneyFormatter.toPersianDigits(series.paidCount.toString())} قسط پرداخت‌شده"
                },
                icon = Icons.Rounded.CheckCircle,
                tone = FinanceTone.NEUTRAL,
                modifier = Modifier.weight(1f)
            )
            FinanceStatusPill(
                text = series.remainingToman?.let { "مانده ${hiddenOr(amountsVisible, MoneyFormatter.fullToman(it))}" }
                    ?: "تعداد کل؟",
                icon = Icons.Rounded.Payments,
                tone = if (total == null) FinanceTone.INFO else FinanceTone.NEUTRAL,
                modifier = Modifier.weight(1f),
                onClick = onSetTotal
            )
        }
    }
}

/** Asks how many instalments the plan has; blank clears it. */
@Composable
internal fun InstallmentTotalDialog(
    series: InstallmentSeries,
    onDismiss: () -> Unit,
    onSave: (Int?, (Boolean) -> Unit) -> Unit,
    payments: List<com.personal.financemanager.data.TransactionEntity> = emptyList(),
    destinations: List<InstallmentSeries> = emptyList(),
    onMove: (Set<String>, String?, Int?, (Boolean) -> Unit) -> Unit = { _, _, _, _ -> },
    legacyTotals: Map<String, Int> = emptyMap(),
    onLegacySave: (String, Int?, (Boolean) -> Unit) -> Unit = { _, _, _ -> }
) {
    var text by remember(series.id) { mutableStateOf(series.totalCount?.toString().orEmpty()) }
    var moving by remember(series.id) { mutableStateOf(false) }
    var selected by remember(series.id) { mutableStateOf(emptySet<String>()) }
    var destination by remember(series.id) { mutableStateOf<String?>(null) }
    var saving by remember(series.id) { mutableStateOf(false) }
    var error by remember(series.id) { mutableStateOf(false) }
    var legacy by remember(series.id) { mutableStateOf<String?>(null) }
    val parsed = GenericDigits.parse(text)
    val minimum = if (moving) selected.size else series.paidCount
    val validTotal = text.isBlank() || (parsed != null && parsed >= minimum && parsed <= 360)
    val valid = !saving && if (moving) selected.isNotEmpty() &&
        (destination != null || selected.size < series.paidCount) && (destination != null || validTotal) else validTotal
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (moving) "تفکیک و جابه‌جایی پرداخت‌ها" else "تعداد کل اقساط") },
        text = {
            Column {
                Text(
                    "${MoneyFormatter.toPersianDigits(maskSensitiveSms(series.title))} · ${MoneyFormatter.toPersianDigits(series.paidCount.toString())} قسط تاکنون پرداخت شده. " +
                        "با تعداد کل، مانده بدهی و قسط‌های باقی‌مانده حساب می‌شود.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(FinanceSpacing.sm))
                if (!moving && legacyTotals.isNotEmpty()) {
                    Text("تعدادهای قبلی زیر نیازمند انتخاب برنامه‌اند؛ مورد مربوط به این قسط را انتخاب کنید.")
                    Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
                        legacyTotals.forEach { (id, total) ->
                            TextButton(onClick = { legacy = id; text = total.toString() }, enabled = !saving) {
                                Text((if (legacy == id) "✓ " else "") + maskSensitiveSms(id.substringBeforeLast('#').substringAfter(':')) +
                                    " · " + MoneyFormatter.toPersianDigits(total.toString()) + " قسط")
                            }
                        }
                    }
                }
                if (moving) {
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        Text("پرداخت‌ها را انتخاب کنید؛ تعداد کل برنامه قبلی را در صورت نیاز جداگانه اصلاح کنید.")
                        payments.forEach { payment ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = payment.id in selected, enabled = !saving, onCheckedChange = { checked ->
                                    selected = if (checked) selected + payment.id else selected - payment.id
                                })
                                Text(PersianDateFormatter.format(Instant.ofEpochMilli(payment.transactionAt)
                                    .atZone(ZoneId.systemDefault()).toLocalDate()))
                            }
                        }
                        TextButton(onClick = { destination = null }, enabled = !saving) {
                            Text(if (destination == null) "✓ برنامه جدید" else "برنامه جدید")
                        }
                        destinations.forEach { plan ->
                            TextButton(onClick = { destination = plan.id }, enabled = !saving) {
                                Text((if (destination == plan.id) "✓ " else "") + maskSensitiveSms(plan.title) + " · " +
                                    PersianDateFormatter.format(Instant.ofEpochMilli(plan.firstPaidAt).atZone(ZoneId.systemDefault()).toLocalDate()))
                            }
                        }
                    }
                }
                if (!moving || destination == null) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value.filter { it.isDigit() }.take(3) },
                    label = { Text("مثلاً ۴ یا ۱۲") },
                    singleLine = true,
                    enabled = !saving,
                    isError = !validTotal,
                    supportingText = if (!validTotal) {
                        { Text("باید بین ${MoneyFormatter.toPersianDigits(minimum.toString())} و ۳۶۰ باشد") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                }
                if (error) Text("اطلاعات تغییر کرده یا همگام‌سازی کامل نشده؛ پس از تکمیل همگام‌سازی پنجره را دوباره باز کنید.", color = MaterialTheme.colorScheme.error)
                if (!moving && payments.isNotEmpty() && (payments.size > 1 || destinations.isNotEmpty())) TextButton(onClick = { moving = true; text = ""; legacy = null }) {
                    Text("تفکیک یا انتقال پرداخت‌ها به برنامه دیگر")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (moving) {
                    saving = true
                    onMove(selected, destination, if (text.isBlank()) null else parsed) { success ->
                        saving = false
                        if (success) onDismiss() else error = true
                    }
                } else if (legacy != null) {
                    saving = true
                    onLegacySave(requireNotNull(legacy), if (text.isBlank()) null else parsed) { success ->
                        saving = false
                        if (success) onDismiss() else error = true
                    }
                } else {
                    saving = true
                    onSave(if (text.isBlank()) null else parsed) { success ->
                        saving = false
                        if (success) onDismiss() else error = true
                    }
                }
            }, enabled = valid) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** Accepts Persian, Arabic or Latin digits. */
internal object GenericDigits {
    fun parse(value: String): Int? = value.map { ch ->
        when (ch) {
            in '0'..'9' -> ch
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> return null
        }
    }.joinToString("").toIntOrNull()
}

/** Home: the next one or two instalments due. */
@Composable
internal fun HomeInstallmentsCard(
    series: List<InstallmentSeries>,
    amountsVisible: Boolean,
    nowMillis: Long,
    onOpen: () -> Unit
) {
    val upcoming = series.filterNot { it.finished }.sortedBy { it.nextDueAt }.take(2)
    if (upcoming.isEmpty()) return
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.pageHorizontal),
        onClick = onOpen
    ) {
        upcoming.forEachIndexed { index, item ->
            if (index > 0) Spacer(Modifier.height(FinanceSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FinanceIconTile(
                    Icons.Rounded.Payments,
                    contentDescription = null,
                    tone = if (item.overdue(nowMillis)) FinanceTone.ERROR else FinanceTone.WARNING
                )
                Spacer(Modifier.width(FinanceSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(MoneyFormatter.toPersianDigits(maskSensitiveSms(item.title)), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        dueLabel(item, nowMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.overdue(nowMillis)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(hiddenOr(amountsVisible, MoneyFormatter.fullToman(item.amountToman)), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
