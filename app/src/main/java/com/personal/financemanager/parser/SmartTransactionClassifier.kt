package com.personal.financemanager.parser

data class SmartTransactionSuggestion(
    val category: String,
    val reason: String,
    val confidence: Double
)

object SmartTransactionClassifier {
    fun classify(kind: String, merchantName: String?, counterpartyHint: String?): SmartTransactionSuggestion? {
        if (kind == "TRANSFER") {
            val hint = counterpartyHint?.trim().orEmpty()
            return SmartTransactionSuggestion(
                category = "انتقال",
                reason = if (hint.isBlank()) "انتقال وجه" else "انتقال وجه به $hint",
                confidence = if (hint.isBlank()) 0.82 else 0.93
            )
        }

        val merchant = GenericBankSmsParser.normalizeText(merchantName.orEmpty()).lowercase().trim()
        if (merchant.isBlank()) return null

        return when {
            merchant.contains("اسنپ فود") || merchant.contains("اسنپ‌فود") ->
                SmartTransactionSuggestion("خوراک", "سفارش غذا از اسنپ‌فود", 0.98)

            merchant == "اسنپ" || merchant.startsWith("اسنپ ") ->
                SmartTransactionSuggestion("حمل‌ونقل", "هزینه رفت‌وآمد با اسنپ", 0.96)

            merchant.contains("کارگزاری مفید") || merchant.contains("کارگزاري مفيد") ->
                SmartTransactionSuggestion("سرمایه‌گذاری", "واریز یا خرید مرتبط با کارگزاری مفید", 0.98)

            merchant.contains("مبین نت") || merchant.contains("مبين نت") ->
                SmartTransactionSuggestion("قبوض و ارتباطات", "هزینه اینترنت مبین‌نت", 0.97)

            merchant.contains("ایرانسل") || merchant.contains("ايرانسل") ->
                SmartTransactionSuggestion("قبوض و ارتباطات", "خرید شارژ یا بسته ایرانسل", 0.95)

            merchant.contains("فراز اس ام اس") ->
                SmartTransactionSuggestion("کسب‌وکار", "هزینه سرویس پیامک فراز اس‌ام‌اس", 0.98)

            merchant.contains("انتشارات") ->
                SmartTransactionSuggestion("آموزش", "خرید کتاب یا محتوای آموزشی", 0.91)

            merchant.contains("باسلام") ->
                SmartTransactionSuggestion("خرید", "خرید اینترنتی از باسلام", 0.93)

            merchant.contains("ترب پی") || merchant.contains("ترب پي") ->
                SmartTransactionSuggestion("خرید", "پرداخت خرید از طریق ترب‌پی", 0.94)

            merchant.contains("دیجی پی") || merchant.contains("ديجي پي") ->
                SmartTransactionSuggestion("خرید", "پرداخت از طریق دیجی‌پی", 0.91)

            merchant.contains("کیف پول") || merchant.contains("کيف پول") ->
                SmartTransactionSuggestion("خرید", "پرداخت از کیف پول", 0.82)

            merchant.contains("لایسنس") || merchant.contains("لايسنس") || merchant.contains("فرالایسنس") ->
                SmartTransactionSuggestion("خرید", "خرید نرم‌افزار یا لایسنس", 0.94)

            merchant.contains("دیجی کالا") || merchant.contains("ديجي کالا") ->
                SmartTransactionSuggestion("خرید", "خرید اینترنتی از دیجی‌کالا", 0.97)

            merchant.contains("آپ") || merchant.contains("سکه") || merchant.contains("۷۲۴") ->
                SmartTransactionSuggestion("پرداخت", "پرداخت از درگاه یا اپ پرداخت", 0.72)

            else -> SmartTransactionSuggestion("خرید", "خرید از ${merchantName?.trim() ?: "پذیرنده"}", 0.68)
        }
    }
}
