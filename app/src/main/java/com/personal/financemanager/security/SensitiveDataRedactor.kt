
package com.personal.financemanager.security

/** Pure redaction logic; it is deliberately independent from Android for unit testing. */
object SensitiveDataRedactor {
    private val securityKeywords = Regex(
        """(?:رمز\s*(?:پویا|یک(?:بار|\s*بار)\s*مصرف)?|کد\s*(?:تایید|تأیید|فعال(?:سازی|\s*سازی))|otp|one[ -]?time[ -]?password)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val cardLike = Regex(
        """(?<![0-9۰-۹٠-٩])(?:[0-9۰-۹٠-٩][ -]?){12,19}(?![0-9۰-۹٠-٩])"""
    )
    private val longNumber = Regex(
        """(?<![0-9۰-۹٠-٩])[0-9۰-۹٠-٩]{7,}(?![0-9۰-۹٠-٩])"""
    )
    private val shortSecurityCode = Regex(
        """(?<![0-9۰-۹٠-٩])[0-9۰-۹٠-٩]{4,8}(?![0-9۰-۹٠-٩])"""
    )
    private val amountAfterLabel = Regex(
        """((?:مبلغ|برداشت|واریز|مانده|موجودی|خرید|انتقال)\s*[:：-]?\s*)([0-9۰-۹٠-٩][0-9۰-۹٠-٩,٬،.\s]{2,})""",
        setOf(RegexOption.IGNORE_CASE)
    )

    fun redactForSync(input: String?): String {
        val original = input?.trim().orEmpty()
        if (original.isEmpty()) return ""
        if (securityKeywords.containsMatchIn(original)) return "[security message removed]"

        var result = amountAfterLabel.replace(original) { match -> match.groupValues[1] + "[amount removed]" }
        result = cardLike.replace(result) { match ->
            val digits = normalizeDigits(match.value).filter(Char::isDigit)
            val tail = digits.takeLast(4)
            if (tail.isEmpty()) "[identifier removed]" else "**** **** **** $tail"
        }
        result = longNumber.replace(result) { match ->
            val digits = normalizeDigits(match.value).filter(Char::isDigit)
            val tail = digits.takeLast(4)
            if (tail.isEmpty()) "[identifier removed]" else "****$tail"
        }
        return result.take(4_000)
    }

    fun redactSender(input: String?): String {
        val value = input?.trim().orEmpty()
        if (value.isEmpty()) return ""
        val normalized = normalizeDigits(value)
        val digits = normalized.filter(Char::isDigit)
        return if (digits.length >= 6 && normalized.all { it.isDigit() || it == '+' || it == '-' || it == ' ' }) {
            "***" + digits.takeLast(3)
        } else value.take(80)
    }

    fun redactForDisplay(input: String?): String {
        val original = input?.trim().orEmpty()
        if (original.isEmpty()) return ""
        var result = redactForSync(original)
        if (securityKeywords.containsMatchIn(original)) {
            result = shortSecurityCode.replace(result, "[code removed]")
        }
        return result
    }

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(
                when (ch) {
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch
                }
            )
        }
    }
}
