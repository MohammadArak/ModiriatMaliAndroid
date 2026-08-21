package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity

internal object CategoryCatalog {
    val income = listOf(
        "حقوق",
        "پاداش",
        "فروش",
        "سود سرمایه‌گذاری",
        "بازگشت وجه",
        "انتقال دریافتی",
        "سایر درآمدها"
    )

    fun forTransaction(transaction: TransactionEntity): List<String> =
        when (transaction.type) {
            "INCOME" -> income
            "TRANSFER" -> listOf("انتقال")
            else -> FinanceCategories.filter { it != "انتقال" }
        }
}
