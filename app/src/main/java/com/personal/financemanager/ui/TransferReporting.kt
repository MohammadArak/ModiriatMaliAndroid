package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransferCategories

/** In-memory reporting rows: own-account principal is excluded, its debit fee remains. */
internal object TransferReporting {
    const val FEE_CATEGORY = "کارمزد بانکی"

    fun rows(transactions: List<TransactionEntity>, matches: List<InternalTransferMatch>): List<TransactionEntity> {
        val outgoingFees = matches.associate { it.outgoingTransactionId to it.feeToman }
        val incomingIds = matches.map { it.incomingTransactionId }.toSet()
        return transactions.filter { it.deletedAt == null }.mapNotNull { tx ->
            val internal = tx.id in outgoingFees || tx.id in incomingIds ||
                TransferCategories.isOwnAccount(tx.category) || tx.type == "TRANSFER"
            if (!internal) return@mapNotNull tx
            if (tx.id in incomingIds || tx.type == "INCOME" || tx.category == TransferCategories.OWN_IN) return@mapNotNull null
            val fee = outgoingFees[tx.id] ?: manualFee(tx)
            if (fee <= 0L) return@mapNotNull null
            // Keep the debit ID and date. Never persist this projection or reuse principal splits.
            tx.copy(type = "EXPENSE", amount = fee, amountUnit = "TOMAN", category = FEE_CATEGORY,
                splits = null, merchantName = tx.bankName, counterpartyHint = null,
                contextKind = null, contextAmount = null, contextAmountUnit = null, feeAmount = null,
                suggestedCategory = null, suggestedReason = null, suggestionConfidence = null)
        }
    }

    private fun manualFee(tx: TransactionEntity): Long {
        val debit = MoneyFormatter.toToman(tx.amount, tx.amountUnit).coerceAtLeast(0L)
        tx.feeAmount?.let { return MoneyFormatter.toToman(it, tx.amountUnit).coerceIn(0L, debit) }
        val principal = tx.contextAmount ?: return 0L
        val unit = tx.contextAmountUnit ?: tx.amountUnit
        if (principal <= 0L || unit !in setOf("RIAL", "TOMAN") || tx.amountUnit !in setOf("RIAL", "TOMAN")) return 0L
        return (debit - MoneyFormatter.toToman(principal, unit)).coerceIn(0L, debit)
    }
}
