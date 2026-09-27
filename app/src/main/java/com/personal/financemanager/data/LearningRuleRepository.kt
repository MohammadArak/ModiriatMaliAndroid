package com.personal.financemanager.data

import android.content.Context
import com.personal.financemanager.parser.GenericBankSmsParser
import com.personal.financemanager.parser.SmartTransactionSuggestion
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.min

class LearningRuleRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).learningRuleDao()

    fun observeAll(): Flow<List<LearningRuleEntity>> = dao.observeAll()
    suspend fun getAll(): List<LearningRuleEntity> = dao.getAll()

    suspend fun delete(id: String) {
        val now = System.currentTimeMillis()
        dao.markDeleted(id, now, now)
    }

    suspend fun restore(rule: LearningRuleEntity) {
        dao.upsert(rule.copy(updatedAt = System.currentTimeMillis(), deletedAt = null))
    }

    suspend fun userRules(): List<UserCategoryRule> = dao.getAll().mapNotNull(UserCategoryRule::from)

    suspend fun installmentTotals(): Map<String, Int> = InstallmentPlanRule.totals(dao.getAll())

    /** Saves (or with a null/zero total, retires) the length of one instalment plan. */
    suspend fun setInstallmentTotal(seriesId: String, total: Int?, title: String) {
        val now = System.currentTimeMillis()
        val existing = dao.findAny(InstallmentPlanRule.MATCH_TYPE, seriesId)
        if (total == null || total <= 0) {
            existing?.takeIf { it.deletedAt == null }?.let { dao.markDeleted(it.id, now, now) }
            return
        }
        dao.upsert(
            LearningRuleEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                matchType = InstallmentPlanRule.MATCH_TYPE,
                matchValue = seriesId,
                displayValue = title,
                category = com.personal.financemanager.parser.SmartTransactionClassifier.CATEGORY_INSTALLMENTS,
                reason = null,
                confirmations = total,
                corrections = 0,
                confidence = 1.0,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                deletedAt = null
            )
        )
    }

    /** Creates or replaces a user rule; returns null when the merchant text is empty. */
    suspend fun saveUserRule(
        merchantContains: String,
        minToman: Long?,
        maxToman: Long?,
        category: String,
        label: String
    ): LearningRuleEntity? {
        val value = UserCategoryRule.encode(merchantContains, minToman, maxToman)
        if (value.startsWith("contains=;")) return null
        val now = System.currentTimeMillis()
        val existing = dao.findAny(UserCategoryRule.MATCH_TYPE, value)
        val rule = LearningRuleEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            matchType = UserCategoryRule.MATCH_TYPE,
            matchValue = value,
            displayValue = label,
            category = category,
            reason = null,
            confirmations = 0,
            corrections = 0,
            confidence = 0.99,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deletedAt = null
        )
        dao.upsert(rule)
        return rule
    }

    suspend fun suggestionFor(transaction: TransactionEntity): SmartTransactionSuggestion? {
        val key = keyFor(transaction) ?: return null
        val rule = dao.find(key.first, key.second) ?: return null
        return SmartTransactionSuggestion(
            category = rule.category,
            reason = rule.reason ?: defaultReason(rule),
            confidence = rule.confidence
        )
    }

    suspend fun learnFrom(
        transaction: TransactionEntity,
        category: String,
        reason: String?,
        differedFromSuggestion: Boolean
    ): LearningRuleEntity? {
        val key = keyFor(transaction) ?: return null
        val existing = dao.findAny(key.first, key.second)
        val now = System.currentTimeMillis()
        val cleanReason = reason?.trim()?.takeIf { it.isNotEmpty() }
        val display = displayValue(transaction, key.first)

        val next = when {
            existing == null -> LearningRuleEntity(
                id = UUID.randomUUID().toString(),
                matchType = key.first,
                matchValue = key.second,
                displayValue = display,
                category = category,
                reason = cleanReason,
                confirmations = 1,
                corrections = if (differedFromSuggestion) 1 else 0,
                confidence = if (differedFromSuggestion) 0.80 else 0.82,
                createdAt = now,
                updatedAt = now,
                deletedAt = null
            )

            existing.deletedAt != null -> existing.copy(
                displayValue = display,
                category = category,
                reason = cleanReason,
                confirmations = 1,
                corrections = existing.corrections + if (differedFromSuggestion) 1 else 0,
                confidence = if (differedFromSuggestion) 0.80 else 0.82,
                updatedAt = now,
                deletedAt = null
            )

            existing.category == category -> {
                val confirmations = existing.confirmations + 1
                existing.copy(
                    displayValue = display,
                    reason = cleanReason ?: existing.reason,
                    confirmations = confirmations,
                    corrections = existing.corrections + if (differedFromSuggestion) 1 else 0,
                    confidence = confidenceFor(confirmations),
                    updatedAt = now,
                    deletedAt = null
                )
            }

            else -> existing.copy(
                displayValue = display,
                category = category,
                reason = cleanReason,
                confirmations = 1,
                corrections = existing.corrections + 1,
                confidence = 0.78,
                updatedAt = now,
                deletedAt = null
            )
        }
        dao.upsert(next)
        return next
    }

    suspend fun upsertFromServer(rule: LearningRuleEntity) {
        val local = dao.findById(rule.id)
        if (local == null || rule.updatedAt >= local.updatedAt) dao.upsert(rule)
    }

    private fun keyFor(transaction: TransactionEntity): Pair<String, String>? = when {
        transaction.contextKind == "TRANSFER" && !transaction.counterpartyHint.isNullOrBlank() ->
            "COUNTERPARTY" to normalize(transaction.counterpartyHint)

        !transaction.merchantName.isNullOrBlank() ->
            "MERCHANT" to normalize(transaction.merchantName)

        !transaction.counterpartyHint.isNullOrBlank() ->
            "COUNTERPARTY" to normalize(transaction.counterpartyHint)

        else -> null
    }

    private fun normalize(value: String?): String = GenericBankSmsParser.normalizeText(value.orEmpty())
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun displayValue(transaction: TransactionEntity, matchType: String): String =
        if (matchType == "MERCHANT") transaction.merchantName.orEmpty().trim()
        else transaction.counterpartyHint.orEmpty().trim()

    private fun confidenceFor(confirmations: Int): Double =
        min(0.98, 0.78 + confirmations.coerceAtMost(5) * 0.04)

    private fun defaultReason(rule: LearningRuleEntity): String = when (rule.matchType) {
        "MERCHANT" -> "خرید یا پرداخت به ${rule.displayValue}"
        "COUNTERPARTY" -> "انتقال وجه به ${rule.displayValue}"
        else -> rule.category
    }
}
