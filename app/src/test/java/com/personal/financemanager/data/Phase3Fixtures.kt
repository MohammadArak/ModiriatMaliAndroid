package com.personal.financemanager.data

internal fun financialRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = TransactionEntity(
    id, "key-$id", "EXPENSE", amount, "TOMAN", 5_000_000L, "TOMAN", "ملت", "1234", "BANK", "",
    at, at, "اقساط و بدهی", null, null, "CONFIRMED", "SMS", 1.0, "PENDING",
    null, null, null, null, null, null, null, null, null, at, at, null
)

internal fun contextRow(id: String, amount: Long = 500_000L, at: Long = 1_790_000_000_000L) = SmsContextEntity(
    id, "context-$id", "ملت", "PURCHASE", amount, "TOMAN", "فروشگاه", null, "BANK", "", at, null, at
)
