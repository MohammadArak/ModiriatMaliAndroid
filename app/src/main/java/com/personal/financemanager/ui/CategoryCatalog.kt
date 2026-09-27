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
        "یارانه",
        "دریافت وام",
        "سایر درآمدها"
    )

    fun forTransaction(transaction: TransactionEntity): List<String> =
        forType(transaction.type, isTransferTransaction(transaction))

    fun forType(type: String, isTransfer: Boolean = type == "TRANSFER"): List<String> = when {
        isTransfer -> listOf("انتقال")
        type == "INCOME" -> income
        else -> FinanceCategories.filter { it != "انتقال" }
    }
}
