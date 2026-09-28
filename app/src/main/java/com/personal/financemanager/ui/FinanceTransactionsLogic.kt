package com.personal.financemanager.ui

import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransferCategories
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class TransactionTypeFilter(val label: String) {
    ALL("همه نوع‌ها"),
    EXPENSE("هزینه"),
    INCOME("درآمد"),
    TRANSFER("انتقال")
}

internal enum class TransactionStatusFilter(val label: String) {
    ALL("همه وضعیت‌ها"),
    PENDING("نیازمند بررسی"),
    CONFIRMED("تأییدشده")
}

internal enum class TransactionDateFilter(val label: String) {
    ALL("همه تاریخ‌ها"),
    LAST_7_DAYS("۷ روز اخیر"),
    CURRENT_PERSIAN_MONTH("ماه جاری"),
    PREVIOUS_PERSIAN_MONTH("ماه قبل")
}

internal enum class TransactionSort(val label: String) {
    NEWEST("جدیدترین"),
    OLDEST("قدیمی‌ترین"),
    HIGHEST_AMOUNT("بیشترین مبلغ"),
    LOWEST_AMOUNT("کمترین مبلغ")
}

internal data class TransactionFilterState(
    val query: String = "",
    val type: TransactionTypeFilter = TransactionTypeFilter.ALL,
    val status: TransactionStatusFilter = TransactionStatusFilter.ALL,
    val date: TransactionDateFilter = TransactionDateFilter.ALL,
    val category: String? = null,
    val bank: String? = null,
    val sort: TransactionSort = TransactionSort.NEWEST
) {
    val activeFilterCount: Int
        get() = listOf(
            type != TransactionTypeFilter.ALL,
            status != TransactionStatusFilter.ALL,
            date != TransactionDateFilter.ALL,
            !category.isNullOrBlank(),
            !bank.isNullOrBlank(),
            sort != TransactionSort.NEWEST
        ).count { it }
}

internal data class TransactionFilterResult(
    val rows: List<TransactionEntity>,
    val incomeToman: Long,
    val expenseToman: Long,
    val transferToman: Long,
    val unknownUnitCount: Int
) {
    val netToman: Long get() = incomeToman - expenseToman
}

internal data class TransactionDaySummary(
    val date: LocalDate,
    val count: Int,
    val incomeToman: Long,
    val expenseToman: Long,
    val transferToman: Long
)

internal fun filterTransactions(
    rows: List<TransactionEntity>,
    state: TransactionFilterState,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): TransactionFilterResult {
    val normalizedQuery = normalizeTransactionSearch(state.query)
    val range = transactionDateRange(state.date, nowMillis, zoneId)

    val filtered = rows.asSequence()
        .filter { it.deletedAt == null }
        .filter { transaction -> transactionMatchesType(transaction, state.type) }
        .filter { transaction -> transactionMatchesStatus(transaction, state.status) }
        .filter { transaction ->
            range == null || transaction.transactionAt in range.first until range.second
        }
        .filter { transaction ->
            state.category.isNullOrBlank() || effectiveTransactionCategory(transaction) == state.category
        }
        .filter { transaction ->
            state.bank.isNullOrBlank() || transaction.bankName == state.bank
        }
        .filter { transaction ->
            normalizedQuery.isBlank() || transactionSearchText(transaction).contains(normalizedQuery)
        }
        .toList()

    val sorted = when (state.sort) {
        TransactionSort.NEWEST -> filtered.sortedWith(
            compareByDescending<TransactionEntity> { it.transactionAt }.thenByDescending { it.updatedAt }
        )

        TransactionSort.OLDEST -> filtered.sortedWith(
            compareBy<TransactionEntity> { it.transactionAt }.thenBy { it.updatedAt }
        )

        TransactionSort.HIGHEST_AMOUNT -> filtered.sortedWith(
            compareByDescending<TransactionEntity> { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                .thenByDescending { it.transactionAt }
        )

        TransactionSort.LOWEST_AMOUNT -> filtered.sortedWith(
            compareBy<TransactionEntity> { MoneyFormatter.toToman(it.amount, it.amountUnit) }
                .thenByDescending { it.transactionAt }
        )
    }

    var income = 0L
    var expense = 0L
    var transfer = 0L
    var unknownUnits = 0
    sorted.forEach { transaction ->
        if (transaction.amountUnit != "RIAL" && transaction.amountUnit != "TOMAN") {
            unknownUnits++
            return@forEach
        }
        val amountToman = MoneyFormatter.toToman(transaction.amount, transaction.amountUnit)
        when {
            isTransferTransaction(transaction) -> transfer += amountToman
            transaction.type == "INCOME" -> income += amountToman
            transaction.type == "EXPENSE" -> expense += amountToman
        }
    }

    return TransactionFilterResult(
        rows = sorted,
        incomeToman = income,
        expenseToman = expense,
        transferToman = transfer,
        unknownUnitCount = unknownUnits
    )
}

internal fun transactionDaySummary(
    date: LocalDate,
    rows: List<TransactionEntity>
): TransactionDaySummary {
    var income = 0L
    var expense = 0L
    var transfer = 0L
    rows.forEach { transaction ->
        if (transaction.amountUnit != "RIAL" && transaction.amountUnit != "TOMAN") {
            return@forEach
        }
        val amountToman = MoneyFormatter.toToman(transaction.amount, transaction.amountUnit)
        when {
            isTransferTransaction(transaction) -> transfer += amountToman
            transaction.type == "INCOME" -> income += amountToman
            transaction.type == "EXPENSE" -> expense += amountToman
        }
    }
    return TransactionDaySummary(
        date = date,
        count = rows.size,
        incomeToman = income,
        expenseToman = expense,
        transferToman = transfer
    )
}

internal fun transactionCategories(rows: List<TransactionEntity>): List<String> = rows
    .asSequence()
    .filter { it.deletedAt == null }
    .mapNotNull(::effectiveTransactionCategory)
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinct()
    .sorted()
    .toList()

internal fun transactionBanks(rows: List<TransactionEntity>): List<String> = rows
    .asSequence()
    .filter { it.deletedAt == null }
    .mapNotNull(TransactionEntity::bankName)
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinct()
    .sorted()
    .toList()

internal fun effectiveTransactionCategory(transaction: TransactionEntity): String? = when {
    TransferCategories.isOwnAccount(transaction.category) -> transaction.category
    isTransferTransaction(transaction) -> "انتقال"
    !transaction.category.isNullOrBlank() -> transaction.category
    !transaction.suggestedCategory.isNullOrBlank() -> transaction.suggestedCategory
    else -> null
}

internal fun isTransferTransaction(transaction: TransactionEntity): Boolean =
    TransferCategories.isTransfer(transaction)

/** Borrowed money arrives as a deposit but is not income; it must not inflate totals or safe-to-spend. */
internal fun isLoanDisbursement(transaction: TransactionEntity): Boolean =
    transaction.contextKind == com.personal.financemanager.parser.BankSmsContextParser.KIND_LOAN_DISBURSEMENT ||
        transaction.category == com.personal.financemanager.parser.SmartTransactionClassifier.CATEGORY_LOAN_RECEIVED

internal fun countsAsIncome(transaction: TransactionEntity): Boolean =
    transaction.type == "INCOME" && !isLoanDisbursement(transaction)

private const val QUICK_CONFIRM_MIN_CONFIDENCE = 0.80

internal fun canQuickConfirm(transaction: TransactionEntity): Boolean =
    transaction.status == "PENDING" &&
        !transaction.suggestedCategory.isNullOrBlank() &&
        (transaction.suggestionConfidence ?: 0.0) >= QUICK_CONFIRM_MIN_CONFIDENCE &&
        (transaction.amountUnit == "RIAL" || transaction.amountUnit == "TOMAN")

internal fun transactionLocalDate(
    timestamp: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): LocalDate = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()

internal fun normalizeTransactionSearch(value: String): String = MoneyFormatter.toAsciiDigits(value)
    .lowercase()
    .replace('ي', 'ی')
    .replace('ك', 'ک')
    .replace('\u200c', ' ')
    .replace(Regex("[\\s،,٬._/\\-:*•]+"), " ")
    .trim()

private fun transactionMatchesType(
    transaction: TransactionEntity,
    filter: TransactionTypeFilter
): Boolean = when (filter) {
    TransactionTypeFilter.ALL -> true
    TransactionTypeFilter.EXPENSE -> transaction.type == "EXPENSE" && !isTransferTransaction(transaction)
    TransactionTypeFilter.INCOME -> transaction.type == "INCOME" && !isTransferTransaction(transaction)
    TransactionTypeFilter.TRANSFER -> isTransferTransaction(transaction)
}

private fun transactionMatchesStatus(
    transaction: TransactionEntity,
    filter: TransactionStatusFilter
): Boolean = when (filter) {
    TransactionStatusFilter.ALL -> true
    TransactionStatusFilter.PENDING -> transaction.status == "PENDING"
    TransactionStatusFilter.CONFIRMED -> transaction.status == "CONFIRMED"
}

private fun transactionSearchText(transaction: TransactionEntity): String {
    val amountToman = MoneyFormatter.toToman(transaction.amount, transaction.amountUnit)
    return normalizeTransactionSearch(
        listOfNotNull(
            transaction.merchantName,
            transaction.counterpartyHint,
            transaction.bankName,
            transaction.accountHint,
            transaction.category,
            transaction.suggestedCategory,
            transaction.suggestedReason,
            transaction.note,
            // "#سفر" and "سفر" both find tagged transactions; split categories are searchable too.
            transaction.tags?.split(',')?.joinToString(" ") { "#${it.trim()} ${it.trim()}" },
            transaction.splits?.split(';')?.joinToString(" ") { it.substringBefore('|') },
            transaction.sender,
            transaction.rawSms,
            transaction.amount.toString(),
            amountToman.takeIf { it > 0L }?.toString()
        ).joinToString(" ")
    )
}

private fun transactionDateRange(
    filter: TransactionDateFilter,
    nowMillis: Long,
    zoneId: ZoneId
): Pair<Long, Long>? {
    if (filter == TransactionDateFilter.ALL) return null
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val dates = when (filter) {
        TransactionDateFilter.ALL -> return null
        TransactionDateFilter.LAST_7_DAYS -> today.minusDays(6) to today.plusDays(1)
        TransactionDateFilter.CURRENT_PERSIAN_MONTH -> {
            val month = PersianDateFormatter.monthRange(today)
            month.startInclusive to month.endExclusive
        }

        TransactionDateFilter.PREVIOUS_PERSIAN_MONTH -> {
            val current = PersianDateFormatter.monthRange(today)
            val previous = PersianDateFormatter.monthRange(current.startInclusive.minusDays(1))
            previous.startInclusive to previous.endExclusive
        }
    }
    return dates.first.atStartOfDay(zoneId).toInstant().toEpochMilli() to
        dates.second.atStartOfDay(zoneId).toInstant().toEpochMilli()
}
