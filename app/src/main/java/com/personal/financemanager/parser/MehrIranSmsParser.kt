package com.personal.financemanager.parser

object MehrIranSmsParser {
    private val mainTransactionPattern = Regex(
        "(?:^|\\s)([0-9]{8,18})\\s+([0-9][0-9,٬.]*)\\s*([+-])\\s+" +
            "([0-9]{4}/[0-9]{1,2}/[0-9]{1,2})-([0-9]{1,2}:[0-9]{2})\\s+" +
            "(?:مانده|موجودی|موجودي)\\s*[:：]?\\s*([0-9][0-9,٬.]*)",
        RegexOption.IGNORE_CASE
    )

    private val securityPhrases = listOf("بازنشانی رمز", "بازنشاني رمز", "تغییر رمز", "تغيير رمز")

    fun shouldIgnoreAsTransaction(originalBody: String): Boolean {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val hasOtpShape = body.contains("رمز") && body.contains("اعتبار") &&
            (body.contains("انتقال به") || body.contains("خرید") || body.contains("خريد"))
        return hasOtpShape || securityPhrases.any(body::contains)
    }

    fun parse(originalBody: String): ParsedBankSms? {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val match = mainTransactionPattern.find(body) ?: return null
        val account = match.groupValues[1]
        val amount = parseNumber(match.groupValues[2]) ?: return null
        val sign = match.groupValues[3]
        val balance = parseNumber(match.groupValues[6]) ?: return null
        if (amount < 1_000L || balance < 0L) return null
        return ParsedBankSms(
            type = if (sign == "-") "EXPENSE" else "INCOME",
            amount = amount, amountUnit = "RIAL", balanceAfter = balance, balanceUnit = "RIAL",
            bankName = "مهر ایران", accountHint = "•• ${account.takeLast(4)}", confidence = 0.99
        )
    }

    private fun parseNumber(raw: String): Long? = raw.replace(",", "").replace("٬", "").replace(".", "").replace(" ", "").toLongOrNull()
}
