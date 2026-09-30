package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransferCategories

internal val FinanceCategories = listOf(
    "خوراک", "خرید", "حمل‌ونقل", "خانه", "قبوض و ارتباطات", "درمان", "آموزش",
    "سرمایه‌گذاری", "کسب‌وکار", "تفریح", "اقساط و بدهی", TransferReporting.FEE_CATEGORY, "انتقال", "سایر"
)

internal object CategoryCatalog {
    val income = listOf(
        "حقوق",
        "پاداش",
        "فروش",
        "سود سرمایه‌گذاری",
        "بازگشت وجه",
        "انتقال دریافتی",
        TransferCategories.OWN_IN,
        "یارانه",
        "دریافت وام",
        "سایر درآمدها"
    )

    fun forTransaction(transaction: TransactionEntity): List<String> =
        forType(transaction.type, isTransferTransaction(transaction))

    fun forType(type: String, isTransfer: Boolean = type == "TRANSFER"): List<String> = when {
        // A transfer out is either a move to the user's own account or a payment with a real category.
        isTransfer -> listOf(TransferCategories.OWN_OUT) + FinanceCategories.filter { it != TransferCategories.LEGACY }
        type == "INCOME" -> income
        else -> FinanceCategories.filter { it != "انتقال" }
    }
}
