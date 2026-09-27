package com.personal.financemanager.data

/** Tags are stored as one comma-separated column; order is kept, duplicates dropped. */
object TransactionTags {
    private const val MAX_TAGS = 8
    private const val MAX_LENGTH = 24

    fun parse(value: String?): List<String> =
        value.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun encode(tags: List<String>): String? =
        tags.asSequence()
            .map { clean(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_TAGS)
            .toList()
            .takeIf { it.isNotEmpty() }
            ?.joinToString(",")

    /** Commas would break the storage format; long tags are trimmed. */
    fun clean(tag: String): String =
        tag.replace(',', ' ').replace('،', ' ').replace(Regex("\\s+"), " ").trim().removePrefix("#").take(MAX_LENGTH).trim()
}

/** Part of a transaction assigned to another category, in toman. */
data class TransactionSplit(val category: String, val amountToman: Long)

/**
 * Splits are stored as "category|amount;category|amount". The transaction's own category
 * keeps whatever the splits do not cover.
 */
object TransactionSplits {
    /** Keeps the stored text well under the server's field limit. */
    private const val MAX_SPLITS = 8

    fun parse(value: String?): List<TransactionSplit> =
        value.orEmpty().split(';').mapNotNull { part ->
            val category = part.substringBefore('|').trim()
            val amount = part.substringAfter('|', "").trim().toLongOrNull()
            if (category.isEmpty() || amount == null || amount <= 0L) null else TransactionSplit(category, amount)
        }

    fun encode(splits: List<TransactionSplit>): String? =
        splits.filter { it.category.isNotBlank() && it.amountToman > 0L }
            .groupBy { it.category.replace('|', ' ').replace(';', ' ').trim() }
            .map { (category, rows) -> TransactionSplit(category, rows.sumOf { it.amountToman }) }
            .take(MAX_SPLITS)
            .takeIf { it.isNotEmpty() }
            ?.joinToString(";") { "${it.category}|${it.amountToman}" }

    /**
     * How [totalToman] is divided: each split, then the remainder under [mainCategory].
     * Splits that exceed the total are scaled down so the parts always add up.
     */
    fun allocate(totalToman: Long, mainCategory: String, splits: List<TransactionSplit>): List<Pair<String, Long>> {
        if (splits.isEmpty() || totalToman <= 0L) return listOf(mainCategory to totalToman)
        val requested = splits.sumOf { it.amountToman }
        val parts = if (requested <= totalToman) {
            splits.map { it.category to it.amountToman }
        } else {
            var left = totalToman
            splits.mapIndexed { index, split ->
                val share = if (index == splits.lastIndex) left else split.amountToman * totalToman / requested
                left -= share
                split.category to share
            }
        }
        val remainder = totalToman - parts.sumOf { it.second }
        return (parts + (mainCategory to remainder))
            .filter { it.second > 0L }
            .groupBy({ it.first }, { it.second })
            .map { (category, amounts) -> category to amounts.sum() }
    }
}
