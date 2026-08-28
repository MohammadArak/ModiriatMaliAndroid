package com.personal.financemanager.data

object SmsPatternValidation {
    private val allowedActions = setOf("EXPENSE", "INCOME", "IGNORE")
    private val allowedUnits = setOf("RIAL", "TOMAN")

    fun error(draft: SmsPatternDraft): String? = error(
        name = draft.name,
        bankName = draft.bankName,
        action = draft.action,
        senderContains = draft.senderContains,
        requiredTerms = draft.requiredTerms,
        amountMarker = draft.amountMarker,
        amountUnit = draft.amountUnit
    )

    fun error(
        name: String,
        bankName: String,
        action: String,
        senderContains: String?,
        requiredTerms: String,
        amountMarker: String?,
        amountUnit: String
    ): String? {
        if (name.isBlank()) return "نام الگو را وارد کن"
        if (bankName.isBlank()) return "نام بانک را وارد کن"
        if (action !in allowedActions) return "نوع پیام معتبر نیست"
        if (amountUnit !in allowedUnits) return "واحد مبلغ معتبر نیست"
        if (senderContains.isNullOrBlank() && requiredTermsList(requiredTerms).isEmpty()) {
            return "حداقل فرستنده یا یک عبارت ضروری را وارد کن"
        }
        if (action != "IGNORE" && amountMarker.isNullOrBlank()) {
            return "برای تراکنش، کلمه قبل مبلغ لازم است"
        }
        return null
    }

    fun requiredTermsList(value: String): List<String> = value
        .split('\n', ',', '،', '|')
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
}
