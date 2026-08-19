package com.personal.financemanager.parser

data class ParsedBankSms(
    val type: String,
    val amount: Long,
    val amountUnit: String,
    val balanceAfter: Long?,
    val balanceUnit: String?,
    val bankName: String?,
    val accountHint: String?,
    val confidence: Double
)
