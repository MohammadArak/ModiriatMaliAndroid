package com.personal.financemanager.parser

object MellatSmsParser {
    private val accountTransactionPattern = Regex(
        "(?:^|\\s)حساب\\s*([0-9]{6,18})\\s*" +
            "(برداشت|واریز)\\s*([0-9][0-9,٬.]*)\\s*" +
            "(?:مانده|موجودی|موجودي)\\s*[:：]?\\s*([0-9][0-9,٬.]*)\\s*" +
            "([0-9]{2}/[0-9]{2}/[0-9]{2})-([0-9]{1,2}:[0-9]{2})",
        RegexOption.IGNORE_CASE
    )

    private val directDebitPattern = Regex(
        "پرداخت\\s+بدهی.*?(?:بمبلغ|به مبلغ|مبلغ)\\s*([0-9][0-9,٬.]*)\\s*ریال.*?حساب\\s*(?:بشماره|به شماره|شماره)?\\s*([0-9]{6,18})",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val subsidyPattern = Regex(
        "واریز\\s+یارانه.*?حساب\\s*([0-9]{6,18}).*?مبلغ\\s*([0-9][0-9,٬.]*)\\s*ریال",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    fun shouldIgnoreAsTransaction(originalBody: String): Boolean {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val otpPurchase = body.contains("رمز پویا") && body.contains("مبلغ") &&
            (body.contains("خرید از") || body.contains("انتقال به کارت"))
        val nonFinancial = listOf("خوش آمدید", "همراه بانک شما", "غیرفعال می شود", "بروزرسانی نمایید", "بروزرسانی نماييد").any(body::contains)
        return otpPurchase || nonFinancial
    }

    fun parse(originalBody: String): ParsedBankSms? {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        accountTransactionPattern.find(body)?.let { match ->
            val account = match.groupValues[1]
            val kind = match.groupValues[2]
            val amount = parseNumber(match.groupValues[3])?.takeIf { it >= 1_000L } ?: return null
            val balance = parseNumber(match.groupValues[4]) ?: return null
            return ParsedBankSms(
                type = if (kind == "واریز") "INCOME" else "EXPENSE",
                amount = amount, amountUnit = "RIAL", balanceAfter = balance, balanceUnit = "RIAL",
                bankName = "ملت", accountHint = "•• ${account.takeLast(4)}", confidence = 0.995
            )
        }
        directDebitPattern.find(body)?.let { match ->
            val amount = parseNumber(match.groupValues[1])?.takeIf { it >= 1_000L } ?: return null
            val account = match.groupValues[2]
            return ParsedBankSms("EXPENSE", amount, "RIAL", null, null, "ملت", "•• ${account.takeLast(4)}", 0.98)
        }
        subsidyPattern.find(body)?.let { match ->
            val account = match.groupValues[1]
            val amount = parseNumber(match.groupValues[2])?.takeIf { it >= 1_000L } ?: return null
            return ParsedBankSms("INCOME", amount, "RIAL", null, null, "ملت", "•• ${account.takeLast(4)}", 0.99)
        }
        return null
    }

    private fun parseNumber(raw: String): Long? = raw.replace(",", "").replace("٬", "").replace(".", "").replace(" ", "").toLongOrNull()
}
