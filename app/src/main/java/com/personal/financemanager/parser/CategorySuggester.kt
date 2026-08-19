package com.personal.financemanager.parser

object CategorySuggester {
    fun suggest(kind: String, merchantName: String?, counterpartyHint: String?): String? {
        if (kind == "TRANSFER") return "انتقال"
        val merchant = GenericBankSmsParser.normalizeText(merchantName.orEmpty()).lowercase()
        if (merchant.isBlank()) return null
        return when {
            merchant.contains("اسنپ فود") || merchant.contains("اسنپ‌فود") -> "خوراک"
            merchant == "اسنپ" || merchant.startsWith("اسنپ ") -> "حمل‌ونقل"
            merchant.contains("کارگزاری مفید") || merchant.contains("کارگزاري مفيد") -> "سرمایه‌گذاری"
            merchant.contains("مبین نت") || merchant.contains("مبين نت") || merchant.contains("ایرانسل") -> "قبوض و ارتباطات"
            merchant.contains("فراز اس ام اس") -> "کسب‌وکار"
            merchant.contains("انتشارات") -> "آموزش"
            merchant.contains("باسلام") || merchant.contains("ترب پی") || merchant.contains("ترب پي") ||
                merchant.contains("دیجی پی") || merchant.contains("ديجي پي") || merchant.contains("کیف پول") ||
                merchant.contains("لایسنس") || merchant.contains("لايسنس") -> "خرید"
            else -> "خرید"
        }
    }
}
