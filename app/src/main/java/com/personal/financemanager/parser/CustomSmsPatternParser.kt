package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternValidation

sealed interface PatternDecision {
    data class Transaction(val parsed: ParsedBankSms) : PatternDecision
    data object Ignore : PatternDecision
}

enum class PatternTestReason {
    MATCHED,
    INVALID_PATTERN,
    SENDER_MISMATCH,
    REQUIRED_TERM_MISSING,
    AMOUNT_MARKER_MISSING,
    AMOUNT_NOT_FOUND,
    AMOUNT_TOO_SMALL
}

sealed interface PatternTestResult {
    val reason: PatternTestReason

    data class Transaction(
        val parsed: ParsedBankSms
    ) : PatternTestResult {
        override val reason: PatternTestReason = PatternTestReason.MATCHED
    }

    data object Ignore : PatternTestResult {
        override val reason: PatternTestReason = PatternTestReason.MATCHED
    }

    data class NoMatch(
        override val reason: PatternTestReason,
        val detail: String? = null
    ) : PatternTestResult
}

data class PatternMatch(
    val pattern: SmsPatternEntity,
    val decision: PatternDecision
)

object CustomSmsPatternParser {
    fun evaluate(sender: String, originalBody: String, patterns: List<SmsPatternEntity>): PatternDecision? =
        evaluateDetailed(sender, originalBody, patterns)?.decision

    fun evaluateDetailed(
        sender: String,
        originalBody: String,
        patterns: List<SmsPatternEntity>
    ): PatternMatch? {
        for (pattern in patterns) {
            when (val result = testPattern(sender, originalBody, pattern)) {
                is PatternTestResult.Transaction -> return PatternMatch(
                    pattern = pattern,
                    decision = PatternDecision.Transaction(result.parsed)
                )

                PatternTestResult.Ignore -> return PatternMatch(
                    pattern = pattern,
                    decision = PatternDecision.Ignore
                )

                is PatternTestResult.NoMatch -> Unit
            }
        }
        return null
    }

    fun testPattern(
        sender: String,
        originalBody: String,
        pattern: SmsPatternEntity
    ): PatternTestResult {
        val validationError = SmsPatternValidation.error(
            name = pattern.name,
            bankName = pattern.bankName,
            action = pattern.action,
            senderContains = pattern.senderContains,
            requiredTerms = pattern.requiredTerms,
            amountMarker = pattern.amountMarker,
            amountUnit = pattern.amountUnit
        )
        if (validationError != null) {
            return PatternTestResult.NoMatch(PatternTestReason.INVALID_PATTERN, validationError)
        }

        val body = GenericBankSmsParser.normalizeText(originalBody)
        val normalizedSender = GenericBankSmsParser.normalizeText(sender)
        val senderRule = pattern.senderContains
            ?.let(GenericBankSmsParser::normalizeText)
            ?.takeIf { it.isNotBlank() }
        if (senderRule != null && !normalizedSender.contains(senderRule, ignoreCase = true)) {
            return PatternTestResult.NoMatch(
                PatternTestReason.SENDER_MISMATCH,
                "فرستنده شامل «$senderRule» نیست"
            )
        }

        val terms = SmsPatternValidation.requiredTermsList(pattern.requiredTerms)
            .map(GenericBankSmsParser::normalizeText)
            .filter { it.isNotBlank() }
        val missingTerm = terms.firstOrNull { !body.contains(it, ignoreCase = true) }
        if (missingTerm != null) {
            return PatternTestResult.NoMatch(
                PatternTestReason.REQUIRED_TERM_MISSING,
                "عبارت «$missingTerm» در پیام پیدا نشد"
            )
        }

        if (senderRule == null && terms.isEmpty()) {
            return PatternTestResult.NoMatch(
                PatternTestReason.INVALID_PATTERN,
                "الگو باید حداقل فرستنده یا یک عبارت ضروری داشته باشد"
            )
        }

        if (pattern.action == "IGNORE") return PatternTestResult.Ignore

        val amountMarker = pattern.amountMarker?.takeIf { it.isNotBlank() }
            ?: return PatternTestResult.NoMatch(
                PatternTestReason.AMOUNT_MARKER_MISSING,
                "کلمه قبل مبلغ مشخص نشده است"
            )
        val amount = extractNumberAfterMarker(body, amountMarker)
            ?: return PatternTestResult.NoMatch(
                PatternTestReason.AMOUNT_NOT_FOUND,
                "بعد از «${GenericBankSmsParser.normalizeText(amountMarker)}» عددی پیدا نشد"
            )
        if (amount < 1_000L) {
            return PatternTestResult.NoMatch(
                PatternTestReason.AMOUNT_TOO_SMALL,
                "مبلغ پیدا شد اما کمتر از حد امن تشخیص است"
            )
        }

        val balance = pattern.balanceMarker
            ?.takeIf { it.isNotBlank() }
            ?.let { extractNumberAfterMarker(body, it) }
        val account = pattern.accountMarker
            ?.takeIf { it.isNotBlank() }
            ?.let { extractAccountAfterMarker(body, it) }
        return PatternTestResult.Transaction(
            ParsedBankSms(
                type = pattern.action,
                amount = amount,
                amountUnit = pattern.amountUnit,
                balanceAfter = balance,
                balanceUnit = if (balance != null) pattern.amountUnit else null,
                bankName = pattern.bankName.takeIf { it.isNotBlank() },
                accountHint = account?.let { "•• ${it.filter(Char::isDigit).takeLast(4)}" },
                confidence = 0.98
            )
        )
    }

    private fun extractNumberAfterMarker(body: String, marker: String): Long? {
        val safeMarker = Regex.escape(GenericBankSmsParser.normalizeText(marker))
        val regex = Regex("$safeMarker\\s*[:：=\\-]?\\s*([0-9][0-9,٬.]*)", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)?.let(::parseNumber)
    }

    private fun extractAccountAfterMarker(body: String, marker: String): String? {
        val safeMarker = Regex.escape(GenericBankSmsParser.normalizeText(marker))
        val regex = Regex("$safeMarker\\s*[:：=\\-]?\\s*([*xX0-9\\-]{4,})", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)
    }

    private fun parseNumber(raw: String): Long? = raw
        .replace(",", "")
        .replace("٬", "")
        .replace(".", "")
        .replace(" ", "")
        .toLongOrNull()
}
