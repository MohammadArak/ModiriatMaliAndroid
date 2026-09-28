package com.personal.financemanager.data

/**
 * A bank transfer is either money moved between the user's own accounts (left out of
 * income and expense) or a payment to someone else, which takes an ordinary category
 * such as shopping or instalments. Rows confirmed before 2.6.0 carry [LEGACY] and keep
 * their old meaning: listed as transfers, counted as expense unless auto-matched.
 */
object TransferCategories {
    const val LEGACY = "انتقال"
    const val OWN_OUT = "انتقال به حساب خودم"
    const val OWN_IN = "انتقال از حساب خودم"

    fun isOwnAccount(category: String?): Boolean = category == OWN_OUT || category == OWN_IN

    /** The SMS itself described a transfer (card-to-card, Paya, Satna). */
    fun isTransferSource(tx: TransactionEntity): Boolean = tx.type == "TRANSFER" || tx.contextKind == "TRANSFER"

    /**
     * Shown in the transfer bucket: own-account moves, and transfers not yet given a real
     * category. A transfer the user filed as, say, shopping counts as that expense.
     */
    fun isTransfer(tx: TransactionEntity): Boolean {
        val category = tx.category?.takeIf { it.isNotBlank() } ?: tx.suggestedCategory?.takeIf { it.isNotBlank() }
        if (isOwnAccount(category)) return true
        return isTransferSource(tx) && (category == null || category == LEGACY)
    }
}
