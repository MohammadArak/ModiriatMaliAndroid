package com.personal.financemanager.data

import com.personal.financemanager.parser.SmartTransactionClassifier
import com.personal.financemanager.parser.SmartTransactionSuggestion

/**
 * A rule the user wrote, e.g. "Snapp and more than 400k toman → instalments".
 * Stored as a [LearningRuleEntity] with [MATCH_TYPE] so it syncs like learned rules;
 * [LearningRuleEntity.matchValue] holds the normalized condition.
 */
data class UserCategoryRule(
    val id: String,
    val merchantContains: String,
    val minToman: Long?,
    val maxToman: Long?,
    val category: String,
    val label: String
) {
    fun matches(tx: TransactionEntity): Boolean {
        if (tx.type == "TRANSFER" || tx.contextKind == "TRANSFER") return false
        val payee = SmartTransactionClassifier.normalizeMerchant(
            listOfNotNull(tx.merchantName, tx.counterpartyHint).joinToString(" ")
        )
        if (merchantContains.isEmpty() || !payee.contains(merchantContains)) return false
        val amount = when (tx.amountUnit) {
            "RIAL" -> tx.amount / 10L
            "TOMAN" -> tx.amount
            else -> return false
        }
        return (minToman == null || amount >= minToman) && (maxToman == null || amount <= maxToman)
    }

    fun suggestion() = SmartTransactionSuggestion(category, "قانون شما: $label", 0.99)

    companion object {
        const val MATCH_TYPE = "USER_RULE"

        fun encode(merchantContains: String, minToman: Long?, maxToman: Long?): String =
            "contains=${SmartTransactionClassifier.normalizeMerchant(merchantContains)};min=${minToman ?: ""};max=${maxToman ?: ""}"

        fun describe(merchant: String, minToman: Long?, maxToman: Long?, format: (Long) -> String): String = buildString {
            append("«${merchant.trim()}»")
            when {
                minToman != null && maxToman != null -> append(" بین ${format(minToman)} و ${format(maxToman)}")
                minToman != null -> append(" از ${format(minToman)} به بالا")
                maxToman != null -> append(" تا ${format(maxToman)}")
            }
        }

        fun from(entity: LearningRuleEntity): UserCategoryRule? {
            if (entity.matchType != MATCH_TYPE || entity.deletedAt != null) return null
            val fields = entity.matchValue.split(";").associate { part ->
                part.substringBefore("=") to part.substringAfter("=", "")
            }
            val contains = fields["contains"].orEmpty()
            if (contains.isEmpty()) return null
            return UserCategoryRule(
                id = entity.id,
                merchantContains = contains,
                minToman = fields["min"]?.toLongOrNull(),
                maxToman = fields["max"]?.toLongOrNull(),
                category = entity.category,
                label = entity.displayValue
            )
        }

        /** The most specific matching rule: an amount range beats a bare merchant rule. */
        fun firstMatch(rules: List<UserCategoryRule>, tx: TransactionEntity): UserCategoryRule? =
            rules.filter { it.matches(tx) }
                .sortedWith(
                    compareByDescending<UserCategoryRule> { (if (it.minToman != null) 1 else 0) + (if (it.maxToman != null) 1 else 0) }
                        .thenByDescending { it.merchantContains.length }
                )
                .firstOrNull()
    }
}
