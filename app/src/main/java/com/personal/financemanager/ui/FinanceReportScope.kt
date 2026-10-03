package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity

/** A read-only reporting choice. It never confirms, removes, or edits a record. */
internal enum class FinanceReportScope(val label: String) {
    ALL_RECORDED("همهٔ ثبت‌شده‌ها"),
    CONFIRMED_ONLY("فقط تأییدشده‌ها");

    fun includes(row: TransactionEntity): Boolean =
        this == ALL_RECORDED || row.status == "CONFIRMED"
}
