package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternEntity

enum class SmsProcessingOutcome {
    TRANSACTION,
    CONTEXT,
    IGNORED,
    UNRECOGNIZED,
    NOT_FINANCIAL
}

enum class SmsProcessingReason {
    BUILT_IN_PATTERN,
    CUSTOM_PATTERN,
    CONTEXT_MESSAGE,
    CUSTOM_IGNORE,
    SECURITY_CODE,
    NON_FINANCIAL_BANK_MESSAGE,
    EMPTY_MESSAGE,
    BANK_NOT_FOUND,
    TYPE_NOT_FOUND,
    AMOUNT_NOT_FOUND,
    AMOUNT_INVALID,
    AMOUNT_TOO_SMALL,
    NO_MATCH
}

data class SmsProcessingInspection(
    val outcome: SmsProcessingOutcome,
    val reason: SmsProcessingReason,
    val parsedTransaction: ParsedBankSms? = null,
    val parsedContext: ParsedSmsContext? = null,
    val matchedPatternId: String? = null,
    val matchedPatternName: String? = null,
    val bankCandidate: String? = null,
    val typeCandidate: String? = null,
    val amountCandidate: Long? = null,
    val amountUnitCandidate: String? = null
)

object SmsProcessingInspector {
    private val strongFinancialTerms = listOf(
        "برداشت", "واریز", "واریزی", "خرید", "پرداخت", "کسر", "بدهکار", "بستانکار",
        "مانده", "موجودی", "مبلغ", "ریال", "تومان", "انتقال به", "انتقال وجه", "تراکنش"
    )
    private val weakFinancialTerms = listOf("حساب", "کارت", "سپرده")
    private val numericToken = Regex("[0-9۰-۹٠-٩][0-9۰-۹٠-٩,٬.]{2,}")

    fun inspect(
        sender: String,
        originalBody: String,
        patterns: List<SmsPatternEntity>
    ): SmsProcessingInspection {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val normalizedSender = GenericBankSmsParser.normalizeText(sender)
        if (body.isBlank()) {
            return SmsProcessingInspection(
                outcome = SmsProcessingOutcome.NOT_FINANCIAL,
                reason = SmsProcessingReason.EMPTY_MESSAGE
            )
        }

        val bankCandidate = BankDetector.detect(normalizedSender, body)

        BankSmsContextParser.parse(normalizedSender, body)?.let { context ->
            return SmsProcessingInspection(
                outcome = SmsProcessingOutcome.CONTEXT,
                reason = SmsProcessingReason.CONTEXT_MESSAGE,
                parsedContext = context,
                bankCandidate = context.bankName,
                typeCandidate = "EXPENSE",
                amountCandidate = context.amount,
                amountUnitCandidate = context.amountUnit
            )
        }

        val generic = GenericBankSmsParser.inspect(normalizedSender, body)

        CustomSmsPatternParser.evaluateDetailed(normalizedSender, body, patterns)?.let { match ->
            return when (val decision = match.decision) {
                is PatternDecision.Transaction -> {
                    // Safety classifications always win over a transaction pattern. This prevents a
                    // broad user pattern from turning OTP or service messages into financial records.
                    if (generic.reason == SmsProcessingReason.SECURITY_CODE ||
                        generic.reason == SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE
                    ) {
                        SmsProcessingInspection(
                            outcome = SmsProcessingOutcome.IGNORED,
                            reason = generic.reason,
                            matchedPatternId = match.pattern.id,
                            matchedPatternName = match.pattern.name,
                            bankCandidate = generic.bankCandidate ?: decision.parsed.bankName ?: bankCandidate,
                            typeCandidate = generic.typeCandidate,
                            amountCandidate = generic.amountCandidate,
                            amountUnitCandidate = generic.amountUnitCandidate
                        )
                    } else {
                        SmsProcessingInspection(
                            outcome = SmsProcessingOutcome.TRANSACTION,
                            reason = SmsProcessingReason.CUSTOM_PATTERN,
                            parsedTransaction = decision.parsed,
                            matchedPatternId = match.pattern.id,
                            matchedPatternName = match.pattern.name,
                            bankCandidate = decision.parsed.bankName ?: bankCandidate,
                            typeCandidate = decision.parsed.type,
                            amountCandidate = decision.parsed.amount,
                            amountUnitCandidate = decision.parsed.amountUnit
                        )
                    }
                }

                PatternDecision.Ignore -> SmsProcessingInspection(
                    outcome = SmsProcessingOutcome.IGNORED,
                    reason = SmsProcessingReason.CUSTOM_IGNORE,
                    matchedPatternId = match.pattern.id,
                    matchedPatternName = match.pattern.name,
                    bankCandidate = match.pattern.bankName.takeIf { it.isNotBlank() } ?: bankCandidate,
                    typeCandidate = "IGNORE"
                )
            }
        }
        generic.parsed?.let { parsed ->
            return SmsProcessingInspection(
                outcome = SmsProcessingOutcome.TRANSACTION,
                reason = SmsProcessingReason.BUILT_IN_PATTERN,
                parsedTransaction = parsed,
                bankCandidate = parsed.bankName ?: generic.bankCandidate ?: bankCandidate,
                typeCandidate = parsed.type,
                amountCandidate = parsed.amount,
                amountUnitCandidate = parsed.amountUnit
            )
        }

        if (generic.reason == SmsProcessingReason.SECURITY_CODE ||
            generic.reason == SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE
        ) {
            return SmsProcessingInspection(
                outcome = SmsProcessingOutcome.IGNORED,
                reason = generic.reason,
                bankCandidate = generic.bankCandidate ?: bankCandidate,
                typeCandidate = generic.typeCandidate,
                amountCandidate = generic.amountCandidate,
                amountUnitCandidate = generic.amountUnitCandidate
            )
        }

        val candidate = isPotentialFinancial(normalizedSender, body, bankCandidate)
        return SmsProcessingInspection(
            outcome = if (candidate) SmsProcessingOutcome.UNRECOGNIZED else SmsProcessingOutcome.NOT_FINANCIAL,
            reason = if (candidate) generic.reason else SmsProcessingReason.NO_MATCH,
            bankCandidate = generic.bankCandidate ?: bankCandidate,
            typeCandidate = generic.typeCandidate,
            amountCandidate = generic.amountCandidate,
            amountUnitCandidate = generic.amountUnitCandidate
        )
    }

    fun isPotentialFinancial(sender: String, originalBody: String): Boolean {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val normalizedSender = GenericBankSmsParser.normalizeText(sender)
        return isPotentialFinancial(normalizedSender, body, BankDetector.detect(normalizedSender, body))
    }

    private fun isPotentialFinancial(sender: String, body: String, bank: String?): Boolean {
        if (bank != null) return true
        val lower = "$sender $body".lowercase()
        val hasStrongFinancialTerm = strongFinancialTerms.any(lower::contains)
        val hasWeakFinancialTerm = weakFinancialTerms.any(lower::contains)
        val hasNumber = numericToken.containsMatchIn(body)
        val senderLooksBanking = listOf("bank", "بانک", "bmi", "bsi", "mellat", "sepah", "refah")
            .any(lower::contains)
        val hasCurrency = lower.contains("ریال") || lower.contains("تومان")
        return senderLooksBanking ||
            (hasStrongFinancialTerm && (hasNumber || hasCurrency)) ||
            (hasWeakFinancialTerm && hasCurrency && hasNumber)
    }
}
