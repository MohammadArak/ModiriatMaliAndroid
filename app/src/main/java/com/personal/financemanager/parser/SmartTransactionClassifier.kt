package com.personal.financemanager.parser

data class SmartTransactionSuggestion(
    val category: String,
    val reason: String,
    val confidence: Double
)

/**
 * Generic, user-independent category hints. The personal model (learned from the
 * user's own confirmations) always takes precedence; this is the fallback for merchants
 * and message kinds the user has not confirmed yet. Unknown merchants return null so
 * the review screen asks instead of guessing.
 */
object SmartTransactionClassifier {
    const val CATEGORY_INSTALLMENTS = "اقساط و بدهی"
    const val CATEGORY_LOAN_RECEIVED = "دریافت وام"
    const val CATEGORY_SUBSIDY = "یارانه"

    private class Rule(
        val category: String,
        val confidence: Double,
        val reason: (String) -> String,
        val matches: (String) -> Boolean
    )

    /** True when [phrase] appears in [text] as whole words (spaces around or string edges). */
    private fun hasPhrase(text: String, phrase: String): Boolean =
        " $text ".contains(" $phrase ")

    private fun any(vararg phrases: String): (String) -> Boolean =
        { text -> phrases.any { hasPhrase(text, it) } }

    private fun anyPart(vararg parts: String): (String) -> Boolean =
        { text -> parts.any(text::contains) }

    // Order matters: the first matching rule wins, so specific names come before broad ones.
    private val merchantRules = listOf(
        // Buy-now-pay-later wallets. Snapp Pay is used almost only for instalment plans;
        // Digipay and Torob Pay also take plain purchases, so they stay low-confidence.
        Rule(CATEGORY_INSTALLMENTS, 0.90, { "قسط یا خرید اقساطی با اسنپ‌پی" }, any("اسنپ پی", "اسنپپی", "snapp pay", "snapppay")),
        Rule(CATEGORY_INSTALLMENTS, 0.60, { "دیجی‌پی؛ ممکن است قسط باشد یا خرید نقدی" }, any("دیجی پی", "دیجیپی", "digipay")),
        Rule(CATEGORY_INSTALLMENTS, 0.60, { "ترب‌پی؛ ممکن است قسط باشد یا خرید نقدی" }, any("ترب پی", "ترب پرداخت")),
        Rule("خوراک", 0.98, { "سفارش غذا از اسنپ‌فود" }, any("اسنپ فود", "اسنپفود", "snappfood")),
        Rule("خرید", 0.93, { "خرید از اسنپ‌مارکت" }, any("اسنپ مارکت", "اسنپمارکت")),
        Rule("حمل‌ونقل", 0.90, { "هزینه رفت‌وآمد با اسنپ" }, { it == "اسنپ" || it == "snapp" || hasPhrase(it, "اسنپ تاکسی") }),
        Rule("حمل‌ونقل", 0.92, { "هزینه رفت‌وآمد با تپسی" }, any("تپسی", "tapsi")),
        Rule("حمل‌ونقل", 0.90, { "جریمه رانندگی" }, anyPart("جرائم راهنمایی", "جرایم راهنمایی", "جریمه")),
        Rule("حمل‌ونقل", 0.88, { "سوخت، پارکینگ یا حمل‌ونقل عمومی" }, anyPart("جایگاه سوخت", "پمپ بنزین", "پارکینگ", "مترو", "اتوبوس", "بلیط", "بلیت")),
        Rule("کسب‌وکار", 0.98, { "هزینه سرویس پیامک فراز اس‌ام‌اس" }, anyPart("فراز اس ام اس")),
        Rule("کسب‌وکار", 0.80, { "نماد اعتماد الکترونیک" }, any("اینماد", "enamad")),
        Rule("قبوض و ارتباطات", 0.97, { "هزینه اینترنت" }, anyPart("مبین نت", "زیرساخت مبین", "زیر ساخت مبین", "شاتل", "پارس آنلاین", "آسیاتک", "های وب")),
        Rule("قبوض و ارتباطات", 0.95, { "شارژ، بسته یا قبض موبایل" }, anyPart("ایرانسل", "همراه اول", "رایتل", "همراه کسب و کار", "مخابرات")),
        Rule("قبوض و ارتباطات", 0.90, { "قبض آب، برق یا گاز" }, anyPart("قبض", "توزیع برق", "شرکت گاز", "آب و فاضلاب", "آبفا")),
        Rule("قبوض و ارتباطات", 0.60, { "شارژ کیف پول همراه" }, anyPart("کیف پول همراه")),
        Rule("سرمایه‌گذاری", 0.98, { "خرید یا واریز به کارگزاری" }, anyPart("کارگزاری", "بورس", "صندوق سرمایه")),
        Rule("درمان", 0.93, { "دارو یا خدمات درمانی" }, anyPart("داروخانه", "بیمارستان", "کلینیک", "درمانگاه", "آزمایشگاه", "دندان", "پزشک", "رادیولوژی")),
        Rule("سایر", 0.75, { "بیمه یا حق بیمه" }, anyPart("سازمان تامین", "تامین اجتماعی", "بیمه")),
        Rule("آموزش", 0.91, { "خرید کتاب یا محتوای آموزشی" }, anyPart("انتشارات", "کتاب", "آموزشگاه", "دانشگاه")),
        Rule("خوراک", 0.88, { "خرید خوراکی یا رستوران" }, anyPart("رستوران", "کافه", "فست فود", "نانوایی", "شیرینی", "سوپرمارکت", "هایپر", "افق کوروش", "رفاه")),
        Rule("تفریح", 0.88, { "سرگرمی یا اشتراک فیلم" }, anyPart("سینما", "فیلیمو", "نماوا", "تیوال", "فیلم نت")),
        Rule("خرید", 0.95, { "خرید اینترنتی" }, anyPart("دیجی کالا", "باسلام", "دیوار", "ترب", "شیپور")),
        Rule("خرید", 0.88, { "خرید نرم‌افزار یا لایسنس" }, anyPart("لایسنس", "لايسنس"))
    )

    fun classify(kind: String, merchantName: String?, counterpartyHint: String?): SmartTransactionSuggestion? {
        when (kind) {
            "TRANSFER" -> {
                val hint = counterpartyHint?.trim().orEmpty()
                return SmartTransactionSuggestion(
                    category = "انتقال",
                    reason = if (hint.isBlank()) "انتقال وجه" else "انتقال وجه به $hint",
                    confidence = if (hint.isBlank()) 0.82 else 0.93
                )
            }
            BankSmsContextParser.KIND_LOAN_REPAYMENT -> return SmartTransactionSuggestion(
                category = CATEGORY_INSTALLMENTS,
                reason = listOfNotNull("پرداخت قسط وام", counterpartyHint).joinToString(" · "),
                confidence = 0.97
            )
            BankSmsContextParser.KIND_LOAN_DISBURSEMENT -> return SmartTransactionSuggestion(
                category = CATEGORY_LOAN_RECEIVED,
                reason = listOfNotNull("واریز تسهیلات بانکی", counterpartyHint).joinToString(" · "),
                confidence = 0.98
            )
        }

        val merchant = normalizeMerchant(merchantName)
        if (merchant.isBlank()) return null
        val rule = merchantRules.firstOrNull { it.matches(merchant) } ?: return null
        return SmartTransactionSuggestion(rule.category, rule.reason(merchant), rule.confidence)
    }

    /** Cues in a balance SMS that has no separate context message, such as a subsidy deposit. */
    fun classifyBody(type: String, body: String): SmartTransactionSuggestion? {
        val text = GenericBankSmsParser.normalizeText(body)
        return when {
            type == "INCOME" && text.contains("یارانه") ->
                SmartTransactionSuggestion(CATEGORY_SUBSIDY, "واریز یارانه", 0.97)
            type == "INCOME" && text.contains("حقوق") ->
                SmartTransactionSuggestion("حقوق", "واریز حقوق", 0.90)
            type == "INCOME" && (text.contains("سود سپرده") || text.contains("سود حساب")) ->
                SmartTransactionSuggestion("سود سرمایه‌گذاری", "سود سپرده بانکی", 0.92)
            type == "EXPENSE" && (text.contains("قسط") || text.contains("اقساط") || text.contains("بدهی")) ->
                SmartTransactionSuggestion(CATEGORY_INSTALLMENTS, "پرداخت قسط یا بدهی", 0.85)
            else -> null
        }
    }

    /** Normalized, lower-case merchant key with ZWNJ-joined words split by a single space. */
    fun normalizeMerchant(value: String?): String =
        GenericBankSmsParser.normalizeText(value.orEmpty()).lowercase().replace(Regex("\\s+"), " ").trim()
}
