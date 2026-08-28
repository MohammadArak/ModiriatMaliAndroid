package com.personal.financemanager.parser

import com.personal.financemanager.data.SmsPatternDraft

data class SmsPatternSuggestion(
    val draft: SmsPatternDraft,
    val notes: List<String>
)

object SmsPatternSuggester {
    private val expenseTerms = listOf("برداشت", "خرید", "پرداخت", "کسر", "بدهکار")
    private val incomeTerms = listOf("واریز", "واریزی", "بستانکار", "وصول")
    private val securityTerms = listOf(
        "رمز پویا", "رمز یکبار مصرف", "رمز یک بار مصرف", "کد تایید", "کد تأیید",
        "کد فعالسازی", "کد فعال سازی", "بازنشانی رمز", "تغییر رمز", "otp"
    )
    private val amountMarkers = listOf(
        "به مبلغ", "بمبلغ", "مبلغ", "مقدار", "برداشت", "واریزی", "واریز", "خرید", "پرداخت", "کسر"
    )
    private val balanceMarkers = listOf("مانده", "موجودی")
    private val accountMarkers = listOf("شماره حساب", "حساب", "سپرده", "کارت")

    fun fromSample(
        sender: String,
        originalBody: String,
        inspection: SmsProcessingInspection
    ): SmsPatternSuggestion {
        val body = GenericBankSmsParser.normalizeText(originalBody)
        val normalizedSender = GenericBankSmsParser.normalizeText(sender)
        val action = inferAction(body, inspection)
        val detectedBank = inspection.parsedTransaction?.bankName
            ?: inspection.parsedContext?.bankName
            ?: inspection.bankCandidate
            ?: BankDetector.detect(normalizedSender, body)
        val bank = detectedBank
            ?.takeIf { it.isNotBlank() }
            ?: normalizedSender.take(40).ifBlank { "بانک جدید" }
        val amountMarker = if (action == "IGNORE") null else findMarkerBeforeNumber(body, amountMarkers) ?: "مبلغ"
        val balanceMarker = if (action == "IGNORE") null else balanceMarkers.firstOrNull { body.contains(it) }
        val accountMarker = if (action == "IGNORE") null else accountMarkers.firstOrNull { body.contains(it) }
        val unit = when {
            inspection.amountUnitCandidate == "TOMAN" -> "TOMAN"
            body.contains("تومان") -> "TOMAN"
            else -> "RIAL"
        }
        val terms = stableTerms(body, action, amountMarker, balanceMarker, normalizedSender)
        val label = when (action) {
            "INCOME" -> "واریز"
            "IGNORE" -> "پیام غیرتراکنشی"
            else -> "برداشت"
        }
        val name = listOf(bank.ifBlank { "بانک جدید" }, label).joinToString(" - ")

        val notes = buildList {
            if (normalizedSender.isNotBlank()) add("فرستنده پیام به‌عنوان شرط اصلی قرار گرفت")
            if (terms.isNotBlank()) add("عبارت‌های ثابت و غیرعددی از متن انتخاب شدند")
            if (action != "IGNORE" && amountMarker == "مبلغ" && !body.contains("مبلغ")) {
                add("کلمه قبل مبلغ با اطمینان پیدا نشد؛ آن را با متن واقعی تطبیق بده")
            }
            if (detectedBank.isNullOrBlank()) {
                add("نام بانک تشخیص داده نشد؛ نام فرستنده موقتاً استفاده شد و قابل ویرایش است")
            }
        }

        return SmsPatternSuggestion(
            draft = SmsPatternDraft(
                name = name,
                bankName = bank,
                action = action,
                senderContains = normalizedSender.takeIf { it.isNotBlank() },
                requiredTerms = terms,
                amountMarker = amountMarker,
                balanceMarker = balanceMarker,
                accountMarker = accountMarker,
                amountUnit = unit
            ),
            notes = notes
        )
    }

    private fun inferAction(body: String, inspection: SmsProcessingInspection): String {
        inspection.parsedTransaction?.type?.let { return it }
        inspection.typeCandidate?.takeIf { it in setOf("EXPENSE", "INCOME", "IGNORE") }?.let { return it }
        if (inspection.reason == SmsProcessingReason.SECURITY_CODE ||
            inspection.reason == SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE ||
            securityTerms.any { body.contains(it, ignoreCase = true) }
        ) return "IGNORE"
        val expenseIndex = expenseTerms.map(body::indexOf).filter { it >= 0 }.minOrNull()
        val incomeIndex = incomeTerms.map(body::indexOf).filter { it >= 0 }.minOrNull()
        return when {
            incomeIndex != null && expenseIndex == null -> "INCOME"
            expenseIndex != null && incomeIndex == null -> "EXPENSE"
            incomeIndex != null && expenseIndex != null && incomeIndex < expenseIndex -> "INCOME"
            else -> "EXPENSE"
        }
    }

    private fun stableTerms(
        body: String,
        action: String,
        amountMarker: String?,
        balanceMarker: String?,
        sender: String
    ): String {
        val candidates = mutableListOf<String>()
        when (action) {
            "INCOME" -> incomeTerms.firstOrNull { body.contains(it) }?.let(candidates::add)
            "IGNORE" -> securityTerms.firstOrNull { body.contains(it, ignoreCase = true) }?.let(candidates::add)
            else -> expenseTerms.firstOrNull { body.contains(it) }?.let(candidates::add)
        }
        amountMarker?.takeIf { body.contains(it) }?.let(candidates::add)
        balanceMarker?.takeIf { body.contains(it) }?.let(candidates::add)
        when {
            body.contains("تومان") -> candidates.add("تومان")
            body.contains("ریال") -> candidates.add("ریال")
        }
        if (sender.isBlank()) {
            accountMarkers.firstOrNull { body.contains(it) }?.let(candidates::add)
        }
        return candidates
            .map(GenericBankSmsParser::normalizeText)
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
            .joinToString(" | ")
    }

    private fun findMarkerBeforeNumber(body: String, markers: List<String>): String? = markers
        .mapNotNull { marker ->
            val regex = Regex(
                "${Regex.escape(marker)}\\s*[:：=\\-]?\\s*[0-9][0-9,٬.]*",
                RegexOption.IGNORE_CASE
            )
            regex.find(body)?.range?.first?.let { index -> marker to index }
        }
        .minByOrNull { it.second }
        ?.first
}
