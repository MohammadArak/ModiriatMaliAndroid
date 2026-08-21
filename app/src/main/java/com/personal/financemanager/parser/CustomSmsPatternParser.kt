package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternEntity

sealed interface PatternDecision {
    data class Transaction(val parsed: ParsedBankSms) : PatternDecision
    data object Ignore : PatternDecision
}

object CustomSmsPatternParser {
    fun evaluate(sender: String, originalBody: String, patterns: List<SmsPatternEntity>): PatternDecision? {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val normalizedSender = GenericBankSmsParser.normalizeText(sender)
        for (pattern in patterns) {
            if (!matches(pattern, normalizedSender, body)) continue
            if (pattern.action == "IGNORE") return PatternDecision.Ignore
            val amountMarker = pattern.amountMarker?.takeIf { it.isNotBlank() } ?: continue
            val amount = extractNumberAfterMarker(body, amountMarker) ?: continue
            if (amount < 1_000L) continue
            val balance = pattern.balanceMarker?.takeIf { it.isNotBlank() }?.let { extractNumberAfterMarker(body, it) }
            val account = pattern.accountMarker?.takeIf { it.isNotBlank() }?.let { extractAccountAfterMarker(body, it) }
            return PatternDecision.Transaction(
                ParsedBankSms(
                    type = pattern.action,
                    amount = amount,
                    amountUnit = pattern.amountUnit,
                    balanceAfter = balance,
                    balanceUnit = if (balance != null) pattern.amountUnit else null,
                    bankName = pattern.bankName.takeIf { it.isNotBlank() },
                    accountHint = account?.let { "•• ${it.takeLast(4)}" },
                    confidence = 0.98
                )
            )
        }
        return null
    }

    private fun matches(pattern: SmsPatternEntity, sender: String, body: String): Boolean {
        val senderRule = pattern.senderContains?.let(GenericBankSmsParser::normalizeText)
        if (!senderRule.isNullOrBlank() && !sender.contains(senderRule, ignoreCase = true)) return false
        val terms = pattern.requiredTerms.split('\n', ',', '،', '|').map { GenericBankSmsParser.normalizeText(it) }.filter { it.isNotBlank() }
        return terms.all { body.contains(it, ignoreCase = true) }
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

    private fun parseNumber(raw: String): Long? = raw.replace(",", "").replace("٬", "").replace(".", "").replace(" ", "").toLongOrNull()
}
