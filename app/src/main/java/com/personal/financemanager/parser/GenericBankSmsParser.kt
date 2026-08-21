package com.personal.financemanager.parser

object GenericBankSmsParser {
    private val expenseKeywords = listOf("برداشت", "خرید", "پرداخت", "کسر", "بدهکار", "برداشتی", "withdraw", "purchase")
    private val incomeKeywords = listOf("واریز", "واریزی", "بستانکار", "وصول", "deposit", "credit")

    private val amountPatterns = listOf(
        Regex("(?:مبلغ|مقدار)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE),
        Regex("(?:برداشت|واریز|واریزی|خرید|پرداخت)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE),
        Regex("([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)", RegexOption.IGNORE_CASE)
    )

    private val balancePattern = Regex("(?:مانده|موجودی|موجودي)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE)
    private val accountPattern = Regex("(?:کارت|حساب|سپرده)\\s*(?:شماره)?\\s*[:：\\-]?\\s*([*xX0-9\\-]{4,})", RegexOption.IGNORE_CASE)

    fun parse(sender: String, originalBody: String): ParsedBankSms? {
        if (MehrIranSmsParser.shouldIgnoreAsTransaction(originalBody)) return null
        if (MellatSmsParser.shouldIgnoreAsTransaction(originalBody)) return null
        MehrIranSmsParser.parse(originalBody)?.let { return it }
        MellatSmsParser.parse(originalBody)?.let { return it }

        val body = normalizeText(originalBody)
        val lower = body.lowercase()
        val hasExpense = expenseKeywords.any(lower::contains)
        val hasIncome = incomeKeywords.any(lower::contains)
        val type = when {
            hasExpense && !hasIncome -> "EXPENSE"
            hasIncome && !hasExpense -> "INCOME"
            else -> inferTypeFromKeywordOrder(lower) ?: return null
        }
        val amountMatch = amountPatterns.asSequence().mapNotNull { it.find(body) }.firstOrNull() ?: return null
        val amount = parseNumber(amountMatch.groupValues[1]) ?: return null
        if (amount < 1_000L) return null
        val amountUnit = normalizeUnit(amountMatch.groupValues.getOrNull(2))
        val balanceMatch = balancePattern.find(body)
        val balance = balanceMatch?.groupValues?.getOrNull(1)?.let(::parseNumber)
        val balanceUnit = balanceMatch?.groupValues?.getOrNull(2)?.let(::normalizeUnit)
        val bank = BankDetector.detect(sender, body)
        val accountHint = accountPattern.find(body)?.groupValues?.getOrNull(1)?.takeLast(8)
        var confidence = 0.65
        if (amountUnit != "UNKNOWN") confidence += 0.12
        if (bank != null) confidence += 0.08
        if (balance != null) confidence += 0.05
        if (accountHint != null) confidence += 0.04
        confidence = confidence.coerceAtMost(0.95)
        return ParsedBankSms(type, amount, amountUnit, balance, balanceUnit, bank, accountHint, confidence)
    }

    fun normalizeText(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(when (ch) {
                '۰', '٠' -> '0'; '۱', '١' -> '1'; '۲', '٢' -> '2'; '۳', '٣' -> '3'; '۴', '٤' -> '4'
                '۵', '٥' -> '5'; '۶', '٦' -> '6'; '۷', '٧' -> '7'; '۸', '٨' -> '8'; '۹', '٩' -> '9'
                'ي' -> 'ی'; 'ك' -> 'ک'; '\u200c', '\u200f', '\u200e' -> ' '; '−', '–', '—' -> '-'; '＋' -> '+'; else -> ch
            })
        }
    }.replace(Regex("\\s+"), " ").trim()

    private fun inferTypeFromKeywordOrder(body: String): String? {
        val expenseIndex = expenseKeywords.map(body::indexOf).filter { it >= 0 }.minOrNull()
        val incomeIndex = incomeKeywords.map(body::indexOf).filter { it >= 0 }.minOrNull()
        return when {
            expenseIndex == null && incomeIndex == null -> null
            expenseIndex != null && incomeIndex == null -> "EXPENSE"
            incomeIndex != null && expenseIndex == null -> "INCOME"
            expenseIndex != null && incomeIndex != null && expenseIndex < incomeIndex -> "EXPENSE"
            else -> "INCOME"
        }
    }

    private fun parseNumber(raw: String): Long? = raw.replace(",", "").replace("٬", "").replace(".", "").replace(" ", "").toLongOrNull()
    private fun normalizeUnit(raw: String?): String = when (raw?.trim()) { "ریال" -> "RIAL"; "تومان" -> "TOMAN"; else -> "UNKNOWN" }
}
