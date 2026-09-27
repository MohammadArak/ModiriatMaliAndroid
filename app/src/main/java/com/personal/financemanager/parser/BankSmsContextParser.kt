package com.personal.financemanager.parser

object BankSmsContextParser {
    fun parse(sender: String, originalBody: String): ParsedSmsContext? {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        return parseLoan(body) ?: parseMellat(body) ?: parseMehrIran(body)
    }

    /** Kinds that describe money owed rather than a purchase or a transfer. */
    const val KIND_LOAN_REPAYMENT = "LOAN_REPAYMENT"
    const val KIND_LOAN_DISBURSEMENT = "LOAN_DISBURSEMENT"

    // "پرداخت بدهی ش.ق 14…05 بمبلغ 5,241,000 ریال از محل حساب …" arrives minutes after the
    // withdrawal SMS for the same money, so it only labels that withdrawal.
    private val loanRepayment = Regex(
        "پرداخت بدهی\\s*(?:ش\\s*\\.?\\s*ق\\s*\\.?|قرارداد|تسهیلات)?\\s*([0-9*]{4,})?\\s*ب?\\s*مبلغ\\s*([0-9][0-9,٬.]*)\\s*ریال",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    // "تسهیلات درخواستی شما به شماره … به مبلغ 30,000,000 ریال به حساب … شما واریز شد" can
    // arrive hours after the deposit SMS; it marks that deposit as a loan, not income.
    private val loanDisbursement = Regex(
        "تسهیلات(?:\\s*درخواستی)?\\s*شما\\s*به شماره\\s*([0-9*]{4,})\\s*به مبلغ\\s*([0-9][0-9,٬.]*)\\s*ریال\\s*به حساب.*?واریز شد",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private fun parseLoan(body: String): ParsedSmsContext? {
        val bank = if (body.contains("ملت") || body.contains("دیما")) "ملت" else null
        loanRepayment.find(body)?.let { m ->
            return ParsedSmsContext(
                bankName = bank ?: return null,
                kind = KIND_LOAN_REPAYMENT,
                amount = parseNumber(m.groupValues[2]) ?: return null,
                amountUnit = "RIAL",
                counterpartyHint = contractHint(m.groupValues[1]),
                confidence = 0.99
            )
        }
        loanDisbursement.find(body)?.let { m ->
            return ParsedSmsContext(
                bankName = bank ?: return null,
                kind = KIND_LOAN_DISBURSEMENT,
                amount = parseNumber(m.groupValues[2]) ?: return null,
                amountUnit = "RIAL",
                counterpartyHint = contractHint(m.groupValues[1]),
                confidence = 0.99
            )
        }
        return null
    }

    private fun contractHint(raw: String): String? =
        raw.filter { it.isDigit() }.takeLast(4).takeIf { it.isNotEmpty() }?.let { "قرارداد …$it" }

    private val mellatPurchase = Regex("(?:محرمانه!\\s*)?خرید از\\s+(.+?)\\s+مبلغ\\s*([0-9][0-9,٬.]*)\\s+رمز پویا", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    // Bill and service payments: "پرداخت ⏎ جرائم راهنمایی و ران ⏎ مبلغ 3,000,000 ⏎ رمز پویا"
    private val mellatPayment = Regex("^پرداخت\\s+(?!بدهی)(.+?)\\s+مبلغ\\s*([0-9][0-9,٬.]*)\\s+رمز پویا", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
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
        mellatPayment.find(body)?.let { m ->
            return ParsedSmsContext("ملت", "PURCHASE", parseNumber(m.groupValues[2]) ?: return null, "RIAL", merchantName = cleanMerchant(m.groupValues[1]), confidence = 0.99)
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
