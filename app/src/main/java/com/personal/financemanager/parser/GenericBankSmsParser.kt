package com.personal.financemanager.parser

data class GenericBankSmsInspection(
    val parsed: ParsedBankSms?,
    val reason: SmsProcessingReason,
    val bankCandidate: String? = null,
    val typeCandidate: String? = null,
    val amountCandidate: Long? = null,
    val amountUnitCandidate: String? = null
)

object GenericBankSmsParser {
    private val expenseKeywords = listOf(
        "برداشت", "خرید", "پرداخت", "کسر", "بدهکار", "برداشتی", "withdraw", "purchase"
    )
    private val incomeKeywords = listOf(
        "واریز", "واریزی", "بستانکار", "وصول", "deposit", "credit"
    )

    private val amountPatterns = listOf(
        Regex("(?:مبلغ|مقدار)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE),
        Regex("(?:برداشت|واریز|واریزی|خرید|پرداخت)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?", RegexOption.IGNORE_CASE),
        Regex("([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)", RegexOption.IGNORE_CASE)
    )

    private val balancePattern = Regex(
        "(?:مانده|موجودی|موجودي)\\s*[:：\\-]?\\s*([0-9][0-9,٬\\.]*)\\s*(ریال|تومان)?",
        RegexOption.IGNORE_CASE
    )
    private val accountPattern = Regex(
        "(?:کارت|حساب|سپرده)\\s*(?:شماره)?\\s*[:：\\-]?\\s*([*xX0-9\\-]{4,})",
        RegexOption.IGNORE_CASE
    )
    private val explicitSecurityPhrases = listOf(
        "رمز پویا", "رمز یکبار مصرف", "رمز یک بار مصرف", "کد تایید", "کد تأیید",
        "کد فعالسازی", "کد فعال سازی", "otp", "بازنشانی رمز", "بازنشاني رمز",
        "تغییر رمز", "تغيير رمز"
    )
    private val knownNonFinancialPhrases = listOf(
        "خوش آمدید", "همراه بانک شما", "غیرفعال می شود", "غیرفعال می‌شود",
        "بروزرسانی نمایید", "بروزرسانی نماييد", "نسخه جدید همراه بانک",
        // Loan workflow notices: the money itself arrives in a separate balance SMS.
        "ثبت قرارداد شد", "تصویب شد", "درخواست وام", "احراز هویت", "وضعیت حساب شما"
    )

    fun parse(sender: String, originalBody: String): ParsedBankSms? =
        inspect(sender, originalBody).parsed

    fun inspect(sender: String, originalBody: String): GenericBankSmsInspection {
        val body = normalizeText(originalBody)
        val normalizedSender = normalizeText(sender)
        val bank = BankDetector.detectTransactionBank(normalizedSender, body)
        if (body.isBlank()) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.EMPTY_MESSAGE,
                bankCandidate = bank
            )
        }

        if (looksLikeSecurityCode(body)) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.SECURITY_CODE,
                bankCandidate = bank,
                typeCandidate = inferTypeFromKeywordOrder(body.lowercase()),
                amountCandidate = firstAmount(body)?.first,
                amountUnitCandidate = firstAmount(body)?.second
            )
        }

        if (knownNonFinancialPhrases.any(body::contains) ||
            MehrIranSmsParser.shouldIgnoreAsTransaction(body) ||
            MellatSmsParser.shouldIgnoreAsTransaction(body)
        ) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE,
                bankCandidate = bank
            )
        }

        MehrIranSmsParser.parse(body)?.let { parsed ->
            return GenericBankSmsInspection(
                parsed = parsed,
                reason = SmsProcessingReason.BUILT_IN_PATTERN,
                bankCandidate = parsed.bankName,
                typeCandidate = parsed.type,
                amountCandidate = parsed.amount,
                amountUnitCandidate = parsed.amountUnit
            )
        }
        MellatSmsParser.parse(body)?.let { parsed ->
            return GenericBankSmsInspection(
                parsed = parsed,
                reason = SmsProcessingReason.BUILT_IN_PATTERN,
                bankCandidate = parsed.bankName,
                typeCandidate = parsed.type,
                amountCandidate = parsed.amount,
                amountUnitCandidate = parsed.amountUnit
            )
        }

        val lower = body.lowercase()
        val hasExpense = expenseKeywords.any(lower::contains)
        val hasIncome = incomeKeywords.any(lower::contains)
        val type = when {
            hasExpense && !hasIncome -> "EXPENSE"
            hasIncome && !hasExpense -> "INCOME"
            else -> inferTypeFromKeywordOrder(lower)
        }
        val amountInfo = firstAmount(body)

        if (type == null) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.TYPE_NOT_FOUND,
                bankCandidate = bank,
                amountCandidate = amountInfo?.first,
                amountUnitCandidate = amountInfo?.second
            )
        }
        if (amountInfo == null) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.AMOUNT_NOT_FOUND,
                bankCandidate = bank,
                typeCandidate = type
            )
        }

        val amount = amountInfo.first
        val amountUnit = amountInfo.second
        if (amount <= 0L) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.AMOUNT_INVALID,
                bankCandidate = bank,
                typeCandidate = type,
                amountCandidate = amount,
                amountUnitCandidate = amountUnit
            )
        }
        if (amount < 1_000L) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.AMOUNT_TOO_SMALL,
                bankCandidate = bank,
                typeCandidate = type,
                amountCandidate = amount,
                amountUnitCandidate = amountUnit
            )
        }
        if (bank == null) {
            return GenericBankSmsInspection(
                parsed = null,
                reason = SmsProcessingReason.BANK_NOT_FOUND,
                typeCandidate = type,
                amountCandidate = amount,
                amountUnitCandidate = amountUnit
            )
        }

        val balanceMatch = balancePattern.find(body)
        val balance = balanceMatch?.groupValues?.getOrNull(1)?.let(::parseNumber)
        val balanceUnit = balanceMatch?.groupValues?.getOrNull(2)?.let(::normalizeUnit)
        val accountHint = accountPattern.find(body)?.groupValues?.getOrNull(1)?.takeLast(8)
        var confidence = 0.73
        if (amountUnit != "UNKNOWN") confidence += 0.12
        if (balance != null) confidence += 0.05
        if (accountHint != null) confidence += 0.04
        confidence = confidence.coerceAtMost(0.95)

        val parsed = ParsedBankSms(
            type = type,
            amount = amount,
            amountUnit = amountUnit,
            balanceAfter = balance,
            balanceUnit = balanceUnit,
            bankName = bank,
            accountHint = accountHint,
            confidence = confidence
        )
        return GenericBankSmsInspection(
            parsed = parsed,
            reason = SmsProcessingReason.BUILT_IN_PATTERN,
            bankCandidate = bank,
            typeCandidate = type,
            amountCandidate = amount,
            amountUnitCandidate = amountUnit
        )
    }

    private fun looksLikeSecurityCode(body: String): Boolean {
        val normalized = body.lowercase()
        val explicit = explicitSecurityPhrases.any(normalized::contains)
        val expiringPassword = normalized.contains("رمز") &&
            (normalized.contains("اعتبار") || normalized.contains("دقیقه") || normalized.contains("ثانیه"))
        return explicit || expiringPassword
    }

    fun normalizeText(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(
                when (ch) {
                    '۰', '٠' -> '0'
                    '۱', '١' -> '1'
                    '۲', '٢' -> '2'
                    '۳', '٣' -> '3'
                    '۴', '٤' -> '4'
                    '۵', '٥' -> '5'
                    '۶', '٦' -> '6'
                    '۷', '٧' -> '7'
                    '۸', '٨' -> '8'
                    '۹', '٩' -> '9'
                    'ي' -> 'ی'
                    'ك' -> 'ک'
                    // ZWNJ, direction marks, and bidi embedding/isolate controls. Banks such
                    // as Mehr Iran wrap account numbers in U+202A..U+202C, which would
                    // otherwise glue the number to its neighbours and break every pattern.
                    '\u200c', '\u200f', '\u200e', '\u061c', '\ufeff',
                    '\u202a', '\u202b', '\u202c', '\u202d', '\u202e',
                    '\u2066', '\u2067', '\u2068', '\u2069' -> ' '
                    '−', '–', '—' -> '-'
                    '＋' -> '+'
                    else -> ch
                }
            )
        }
    }.replace(Regex("\\s+"), " ").trim()

    private fun firstAmount(body: String): Pair<Long, String>? {
        val match = amountPatterns.asSequence().mapNotNull { it.find(body) }.firstOrNull() ?: return null
        val amount = parseNumber(match.groupValues.getOrNull(1).orEmpty()) ?: return null
        return amount to normalizeUnit(match.groupValues.getOrNull(2))
    }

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

    private fun parseNumber(raw: String): Long? = raw
        .replace(",", "")
        .replace("٬", "")
        .replace(".", "")
        .replace(" ", "")
        .toLongOrNull()

    private fun normalizeUnit(raw: String?): String = when (raw?.trim()) {
        "ریال" -> "RIAL"
        "تومان" -> "TOMAN"
        else -> "UNKNOWN"
    }
}
