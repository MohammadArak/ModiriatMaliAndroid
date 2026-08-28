package com.personal.financemanager.data

data class SmsPatternDraft(
    val id: String? = null,
    val name: String = "",
    val bankName: String = "",
    val enabled: Boolean = true,
    val priority: Int = 100,
    val action: String = "EXPENSE",
    val senderContains: String? = null,
    val requiredTerms: String = "",
    val amountMarker: String? = "مبلغ",
    val balanceMarker: String? = "مانده",
    val accountMarker: String? = "حساب",
    val amountUnit: String = "RIAL",
    val createdAt: Long? = null
)

fun SmsPatternEntity.toDraft(): SmsPatternDraft = SmsPatternDraft(
    id = id,
    name = name,
    bankName = bankName,
    enabled = enabled,
    priority = priority,
    action = action,
    senderContains = senderContains,
    requiredTerms = requiredTerms,
    amountMarker = amountMarker,
    balanceMarker = balanceMarker,
    accountMarker = accountMarker,
    amountUnit = amountUnit,
    createdAt = createdAt
)
