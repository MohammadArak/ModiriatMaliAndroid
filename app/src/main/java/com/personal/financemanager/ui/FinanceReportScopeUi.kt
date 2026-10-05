package com.personal.financemanager.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personal.financemanager.ui.theme.FinanceSpacing

@Composable
internal fun FinanceReportScopeControl(
    scope: FinanceReportScope,
    pendingCount: Int,
    onChange: (FinanceReportScope) -> Unit
) {
    FinanceCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = FinanceSpacing.pageHorizontal),
        contentPadding = PaddingValues(FinanceSpacing.md)
    ) {
        Column {
            Text("مبنای اعداد خانه و گزارش‌ها", style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() })
            FinanceReportScope.entries.forEach { choice ->
                FilterChip(
                    selected = scope == choice,
                    onClick = { onChange(choice) },
                    label = { Text(choice.label) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag("report-scope-${choice.name}")
                )
            }
            Text(reportScopeDescription(scope, pendingCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun reportScopeDescription(scope: FinanceReportScope, pendingCount: Int): String {
    val count = MoneyFormatter.toPersianDigits(pendingCount.toString())
    return when (scope) {
        FinanceReportScope.ALL_RECORDED -> if (pendingCount > 0)
            "شامل $count تراکنش منتظر بررسی در این ماه؛ با تأیید یا اصلاح آن‌ها اعداد ممکن است تغییر کنند."
            else "همهٔ تراکنش‌های ثبت‌شده در محاسبه‌اند؛ موجودی حساب‌ها از آخرین پیامک‌هاست."
        FinanceReportScope.CONFIRMED_ONLY -> if (pendingCount > 0)
            "$count تراکنش منتظر بررسی این ماه در محاسبه نیست؛ آخرین ماندهٔ پیامک حساب‌ها تغییر نمی‌کند."
            else "فقط تراکنش‌های تأییدشده در محاسبه‌اند؛ آخرین ماندهٔ پیامک حساب‌ها تغییر نمی‌کند."
    }
}
