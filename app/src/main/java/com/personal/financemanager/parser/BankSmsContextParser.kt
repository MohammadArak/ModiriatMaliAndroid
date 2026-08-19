package com.personal.financemanager.parser

object BankSmsContextParser {
    fun parse(sender: String, originalBody: String): ParsedSmsContext? {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        return parseMellat(body) ?: parseMehrIran(body)
    }

    private val mellatPurchase = Regex("(?:محرمانه!\\s*)?خرید از\\s+(.+?)\\s+مبلغ\\s*([0-9][0-9,٬.]*)\\s+رمز پویا", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val mellatTransfer = Regex("انتقال به کارت\\s+([0-9*]{6,20})\\s+مبلغ\\s*([0-9][0-9,٬.]*)\\s+رمز پویا", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val mehrPurchase = Regex("خرید\\s+(.+?)\\s+([0-9][0-9,٬.]*)\\s*ریال\\s+رمز", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val mehrTransfer = Regex("انتقال به\\s+([0-9*]{6,20})\\s+([0-9][0-9,٬.]*)\\s*ریال\\s+رمز", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    private fun parseMellat(body: String): ParsedSmsContext? {
        mellatTransfer.find(body)?.let { m ->
            return ParsedSmsContext("ملت", "TRANSFER", parseNumber(m.groupValues[2]) ?: return null, "RIAL", counterpartyHint = m.groupValues[1].trim(), confidence = 0.995)
        }
        mellatPurchase.find(body)?.let { m ->
            return ParsedSmsContext("ملت", "PURCHASE", parseNumber(m.groupValues[2]) ?: return null, "RIAL", merchantName = cleanMerchant(m.groupValues[1]), confidence = 0.995)
        }
        return null
    }

    private fun parseMehrIran(body: String): ParsedSmsContext? {
        mehrTransfer.find(body)?.let { m ->
            return ParsedSmsContext("مهر ایران", "TRANSFER", parseNumber(m.groupValues[2]) ?: return null, "RIAL", counterpartyHint = m.groupValues[1].trim(), confidence = 0.995)
        }
        mehrPurchase.find(body)?.let { m ->
            return ParsedSmsContext("مهر ایران", "PURCHASE", parseNumber(m.groupValues[2]) ?: return null, "RIAL", merchantName = cleanMerchant(m.groupValues[1]), confidence = 0.995)
        }
        return null
    }

    private fun cleanMerchant(value: String): String = value.replace(Regex("\\s+"), " ").trim(' ', '-', ':')
    private fun parseNumber(raw: String): Long? = raw.replace(",", "").replace("٬", "").replace(".", "").replace(" ", "").toLongOrNull()
}
