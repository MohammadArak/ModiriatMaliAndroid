package com.personal.financemanager.data

import com.personal.financemanager.parser.BankSmsContextParser
import kotlin.math.abs

/** A close timestamp cannot disambiguate two purchases or two source accounts. */
internal object SmsContextMatching {
    const val MAX_WINDOW_MS = 36L * 60L * 60L * 1000L
    fun windowMs(kind: String): Long =
        if (kind == BankSmsContextParser.KIND_LOAN_DISBURSEMENT) MAX_WINDOW_MS else 10 * 60 * 1000L

    fun expectedType(kind: String): String =
        if (kind == BankSmsContextParser.KIND_LOAN_DISBURSEMENT) "INCOME" else "EXPENSE"

    fun isFree(tx: TransactionEntity): Boolean = tx.deletedAt == null && tx.contextKind == null &&
        tx.contextAmount == null && tx.contextAmountUnit == null && tx.feeAmount == null &&
        tx.merchantName == null && tx.counterpartyHint == null

    fun toRial(amount: Long, unit: String): Long? {
        if (amount <= 0L) return null
        return when (unit) {
            "RIAL" -> amount
            "TOMAN" -> try { Math.multiplyExact(amount, 10L) } catch (_: ArithmeticException) { null }
            else -> null
        }
    }

    fun compatible(tx: TransactionEntity, context: SmsContextEntity): Boolean {
        if (!isFree(tx) || context.matchedTransactionId != null || tx.bankName != context.bankName ||
            tx.type != expectedType(context.kind)) return false
        val delta = try { Math.subtractExact(tx.transactionAt, context.smsTimestamp) } catch (_: ArithmeticException) { return false }
        if (delta == Long.MIN_VALUE || abs(delta) > windowMs(context.kind)) return false
        val txRial = toRial(tx.amount, tx.amountUnit) ?: return false
        val contextRial = toRial(context.amount, context.amountUnit) ?: return false
        val diff = txRial - contextRial
        return when (context.kind) {
            "PURCHASE", BankSmsContextParser.KIND_LOAN_REPAYMENT, BankSmsContextParser.KIND_LOAN_DISBURSEMENT -> abs(diff) <= 1_000L
            "TRANSFER" -> diff in 0L..250_000L
            else -> false
        }
    }

    fun uniqueTransaction(rows: List<TransactionEntity>, context: SmsContextEntity): TransactionEntity? =
        rows.filter { compatible(it, context) }.singleOrNull()

    fun uniqueContext(tx: TransactionEntity, rows: List<SmsContextEntity>): SmsContextEntity? =
        rows.filter { compatible(tx, it) }.singleOrNull()
}
