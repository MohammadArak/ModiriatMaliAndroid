package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.parser.GenericBankSmsParser
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** Frozen Phase8 reference algorithms for differential regression checks. */
internal object Phase8AnomalyReference {
    private const val DAY_MILLIS = 86_400_000L
    private fun amountToman(tx: TransactionEntity) = MoneyFormatter.toToman(tx.amount, tx.amountUnit)
    fun detectAnomalies(
        transactions: List<TransactionEntity>,
        monthStart: Long,
        nowMillis: Long
    ): List<AnomalyExpense> {
        val expenses = transactions
            .filter {
                it.type == "EXPENSE" &&
                    amountToman(it) > 0L &&
                    it.transactionAt >= nowMillis - 240L * DAY_MILLIS &&
                    it.transactionAt <= nowMillis
            }
            .sortedBy { it.transactionAt }
        val result = mutableListOf<AnomalyExpense>()
        for (tx in expenses.filter { it.transactionAt >= monthStart }) {
            val amount = amountToman(tx)
            if (amount < 250_000L) continue
            val key = identityKey(tx)
            var baseline: Long? = null
            var threshold = 2.2
            var baselineKind = "سابقه همین پذیرنده"
            if (key != null) {
                val peers = expenses
                    .filter { it.transactionAt < tx.transactionAt && identityKey(it) == key }
                    .takeLast(12)
                    .map(::amountToman)
                    .filter { it > 0L }
                if (peers.size >= 2) baseline = peers.medianLong()
            }
            if (baseline == null) {
                val category = effectiveCategory(tx)
                val peers = expenses
                    .filter { it.transactionAt < tx.transactionAt && effectiveCategory(it) == category }
                    .takeLast(24)
                    .map(::amountToman)
                    .filter { it > 0L }
                if (peers.size >= 6) {
                    baseline = peers.medianLong()
                    threshold = 3.0
                    baselineKind = "میانه دسته $category"
                }
            }
            val base = baseline?.coerceAtLeast(1L) ?: continue
            val multiplier = amount.toDouble() / base
            val difference = amount - base
            if (multiplier >= threshold && difference >= 400_000L) {
                val severity = if (multiplier >= 4.0 || difference >= 2_000_000L) {
                    AnomalySeverity.HIGH
                } else {
                    AnomalySeverity.MEDIUM
                }
                result += AnomalyExpense(
                    transactionId = tx.id,
                    identity = identityLabel(tx),
                    category = effectiveCategory(tx),
                    amountToman = amount,
                    baselineToman = base,
                    multiplier = multiplier,
                    transactionAt = tx.transactionAt,
                    severity = severity,
                    reason = "$baselineKind حدود ${MoneyFormatter.fullToman(base)} بوده است"
                )
            }
        }
        return result.sortedWith(
            compareByDescending<AnomalyExpense> { it.severity.ordinal }
                .thenByDescending { it.transactionAt }
                .thenByDescending { it.multiplier }
        )
    }

    private fun effectiveCategory(tx: TransactionEntity): String =
        tx.category?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.suggestedCategory?.trim()?.takeIf { it.isNotEmpty() }
            ?: "بدون دسته"

    private fun identityKey(tx: TransactionEntity): String? = when {
        !tx.merchantName.isNullOrBlank() -> "M:${normalize(tx.merchantName)}"
        !tx.counterpartyHint.isNullOrBlank() -> "C:${normalize(tx.counterpartyHint)}"
        !tx.note.isNullOrBlank() -> "N:${normalize(tx.note)}"
        else -> null
    }

    private fun identityLabel(tx: TransactionEntity): String =
        tx.merchantName?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.counterpartyHint?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.note?.trim()?.takeIf { it.isNotEmpty() }
            ?: tx.category
            ?: tx.suggestedCategory
            ?: "تراکنش"

    private fun normalize(value: String?): String = GenericBankSmsParser
        .normalizeText(value.orEmpty())
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun List<Long>.medianLong(): Long {
        if (isEmpty()) return 0L
        val sorted = sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2L
    }

}

internal object Phase8AccountReference {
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

        val usedIncoming = mutableSetOf<String>()
        val matches = mutableListOf<InternalTransferMatch>()

        for (out in outgoing) {
            val outKey = accountKey(out) ?: continue
            val expectedAmount = expectedTransferAmountToman(out)
            if (expectedAmount <= 0L) continue
            // A false positive would hide a real expense, so automatic matching is intentionally strict.
            val candidates = incoming
                .asSequence()
                .filter { it.id !in usedIncoming }
                .filter { accountKey(it) != outKey }
                .map { candidate ->
                    val candidateAmount = MoneyFormatter.toToman(candidate.amount, candidate.amountUnit)
                    val amountDiff = abs(candidateAmount - expectedAmount)
                    val timeDiff = abs(candidate.transactionAt - out.transactionAt)
                    Triple(candidate, amountDiff, timeDiff)
                }
                .filter { (_, amountDiff, timeDiff) ->
                    amountDiff <= INTERNAL_TRANSFER_AMOUNT_TOLERANCE_TOMAN &&
                        timeDiff <= INTERNAL_TRANSFER_WINDOW_MS
                }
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
