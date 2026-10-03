package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/**
 * Account and internal-transfer analytics are derived from bank transactions.
 * No extra account database is required: if a bank SMS contains account + balance,
 * the latest balance becomes the current account snapshot.
 */
data class AccountSummary(
    val key: String,
    val bankName: String,
    val maskedAccount: String,
    val balanceToman: Long,
    val balanceUpdatedAt: Long,
    val monthIncomeToman: Long,
    val monthExpenseToman: Long,
    val transactionCount: Int
)

data class InternalTransferMatch(
    val id: String,
    val outgoingTransactionId: String,
    val incomingTransactionId: String,
    val fromAccountKey: String,
    val toAccountKey: String,
    val fromBank: String,
    val toBank: String,
    val amountToman: Long,
    val feeToman: Long,
    val transactionAt: Long,
    val confidence: Double
)

data class AccountAnalysis(
    val accounts: List<AccountSummary>,
    val totalLiquidityToman: Long,
    val internalTransfers: List<InternalTransferMatch>,
    val internalTransferTransactionIds: Set<String>
)

object AccountAnalytics {
    fun build(
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): AccountAnalysis {
        val real = transactions.filter { !it.source.startsWith("DEMO") && it.deletedAt == null }
        val internalTransfers = detectInternalTransfers(real)
        val internalIds = internalTransfers
            .flatMap { listOf(it.outgoingTransactionId, it.incomingTransactionId) }
            .toSet()
        val reportingById = TransferReporting.rows(real, internalTransfers).associateBy { it.id }

        val now = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault())
        val monthRange = PersianDateFormatter.monthRange(now.toLocalDate())
        val monthStart = monthRange.startInclusive
            .atStartOfDay(now.zone)
            .toInstant()
            .toEpochMilli()
        val monthEnd = monthRange.endExclusive
            .atStartOfDay(now.zone)
            .toInstant()
            .toEpochMilli()

        val grouped = real.mapNotNull { tx -> accountKey(tx)?.let { it to tx } }
            .groupBy({ it.first }, { it.second })

        val accounts = grouped.mapNotNull { (key, rows) ->
            val latestBalanceTx = rows
                .filter { it.balanceAfter != null }
                .maxWithOrNull(compareBy<TransactionEntity> { it.transactionAt }.thenBy { it.receivedAt })
                ?: return@mapNotNull null
            val bankName = latestBalanceTx.bankName?.trim().takeUnless { it.isNullOrBlank() } ?: "بانک"
            val monthRows = rows.mapNotNull { reportingById[it.id] }.filter {
                it.transactionAt in monthStart until monthEnd
            }
            val monthIncome = monthRows
                .filter(::countsAsIncome)
                .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }
            val monthExpense = monthRows
                .filter { it.type == "EXPENSE" }
                .sumOf { MoneyFormatter.toToman(it.amount, it.amountUnit) }

            AccountSummary(
                key = key,
                bankName = bankName,
                maskedAccount = maskAccount(latestBalanceTx.accountHint),
                balanceToman = MoneyFormatter.toToman(
                    latestBalanceTx.balanceAfter ?: 0L,
                    latestBalanceTx.balanceUnit ?: latestBalanceTx.amountUnit
                ),
                balanceUpdatedAt = latestBalanceTx.transactionAt,
                monthIncomeToman = monthIncome,
                monthExpenseToman = monthExpense,
                transactionCount = rows.size
            )
        }.sortedByDescending { it.balanceToman }

        return AccountAnalysis(
            accounts = accounts,
            totalLiquidityToman = accounts.sumOf { it.balanceToman },
            internalTransfers = internalTransfers.sortedByDescending { it.transactionAt },
            internalTransferTransactionIds = internalIds
        )
    }

    private fun detectInternalTransfers(transactions: List<TransactionEntity>): List<InternalTransferMatch> {
        val outgoing = transactions
            .filter { it.type == "EXPENSE" && it.contextKind == "TRANSFER" && isTransferTransaction(it) && accountKey(it) != null }
            .sortedBy { it.transactionAt }
        val incoming = transactions
            .filter { it.type == "INCOME" && accountKey(it) != null }
            .sortedBy { it.transactionAt }

        val incomingAccounts = incoming.map { accountKey(it) }
        val incomingAmounts = incoming.map { MoneyFormatter.toToman(it.amount, it.amountUnit) }
        var windowStart = 0
        var windowEnd = 0

        val usedIncoming = mutableSetOf<String>()
        val matches = mutableListOf<InternalTransferMatch>()

        for (out in outgoing) {
            val outKey = accountKey(out) ?: continue
            val expectedAmount = expectedTransferAmountToman(out)
            if (expectedAmount <= 0L) continue
            // A false positive would hide a real expense, so automatic matching is intentionally strict.
            val earliest = if (out.transactionAt < Long.MIN_VALUE + INTERNAL_TRANSFER_WINDOW_MS)
                Long.MIN_VALUE else out.transactionAt - INTERNAL_TRANSFER_WINDOW_MS
            val latest = if (out.transactionAt > Long.MAX_VALUE - INTERNAL_TRANSFER_WINDOW_MS)
                Long.MAX_VALUE else out.transactionAt + INTERNAL_TRANSFER_WINDOW_MS
            while (windowStart < incoming.size && incoming[windowStart].transactionAt < earliest) windowStart++
            if (windowEnd < windowStart) windowEnd = windowStart
            while (windowEnd < incoming.size && incoming[windowEnd].transactionAt <= latest) windowEnd++
            // Both lists are ordered by time. Account/amount evidence and ambiguity
            // rules remain unchanged; unrelated years are never revisited per debit.
            val candidates = (windowStart until windowEnd).asSequence()
                .filter { incoming[it].id !in usedIncoming && incomingAccounts[it] != outKey }
                .map { position ->
                    Triple(incoming[position], abs(incomingAmounts[position] - expectedAmount),
                        abs(incoming[position].transactionAt - out.transactionAt))
                }
                .filter { (_, amountDiff, _) -> amountDiff <= INTERNAL_TRANSFER_AMOUNT_TOLERANCE_TOMAN }
                .sortedWith(compareBy<Triple<TransactionEntity, Long, Long>> { it.second }.thenBy { it.third })
                .toList()
            if (candidates.isEmpty()) continue
            // If two own accounts received the same amount almost simultaneously, do not guess.
            if (candidates.size > 1 &&
                candidates[0].second == candidates[1].second &&
                abs(candidates[0].third - candidates[1].third) < 2 * 60_000L
            ) continue
            val best = candidates.first()

            val incomingTx = best.first
            usedIncoming += incomingTx.id
            val inKey = accountKey(incomingTx) ?: continue
            val actualOut = MoneyFormatter.toToman(out.amount, out.amountUnit)
            val fee = (actualOut - expectedAmount).coerceAtLeast(0L)
            val confidence = when {
                best.second <= 10L && best.third <= 5 * 60_000L -> 0.99
                best.second <= INTERNAL_TRANSFER_AMOUNT_TOLERANCE_TOMAN && best.third <= 8 * 60_000L -> 0.96
                else -> 0.91
            }

            matches += InternalTransferMatch(
                id = "${out.id}:${incomingTx.id}",
                outgoingTransactionId = out.id,
                incomingTransactionId = incomingTx.id,
                fromAccountKey = outKey,
                toAccountKey = inKey,
                fromBank = out.bankName ?: "حساب مبدا",
                toBank = incomingTx.bankName ?: "حساب مقصد",
                amountToman = expectedAmount,
                feeToman = fee,
                transactionAt = maxOf(out.transactionAt, incomingTx.transactionAt),
                confidence = confidence
            )
        }
        return matches
    }

    private fun expectedTransferAmountToman(tx: TransactionEntity): Long {
        val contextAmount = tx.contextAmount ?: return 0L
        if (contextAmount <= 0L) return 0L
        return MoneyFormatter.toToman(contextAmount, tx.contextAmountUnit ?: tx.amountUnit)
    }

    private fun accountKey(tx: TransactionEntity): String? {
        val bank = tx.bankName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val hint = tx.accountHint?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return "$bank|$hint"
    }

    private fun maskAccount(value: String?): String {
        val clean = value.orEmpty().replace(Regex("\\s+"), "").trim()
        if (clean.isBlank()) return "حساب"
        val digits = clean.filter { it.isDigit() }
        val suffix = if (digits.length >= 4) digits.takeLast(4) else digits.ifBlank { clean.takeLast(4) }
        return "•••• ${MoneyFormatter.toPersianDigits(suffix)}"
    }

    private const val INTERNAL_TRANSFER_WINDOW_MS = 10L * 60L * 1000L
    private const val INTERNAL_TRANSFER_AMOUNT_TOLERANCE_TOMAN = 10L
}
