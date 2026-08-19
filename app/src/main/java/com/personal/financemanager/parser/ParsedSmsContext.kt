package com.personal.financemanager.parser

data class ParsedSmsContext(
    val bankName: String,
    val kind: String,
    val amount: Long,
    val amountUnit: String,
    val merchantName: String? = null,
    val counterpartyHint: String? = null,
    val confidence: Double = 0.99
)
