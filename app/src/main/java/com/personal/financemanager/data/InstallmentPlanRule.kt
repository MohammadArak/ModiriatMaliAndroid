package com.personal.financemanager.data

/**
 * The user-entered length of an instalment plan, stored as a learning-rule row so it
 * syncs to other devices with the profile (the server accepts any match type).
 * [LearningRuleEntity.matchValue] is the plan id, [LearningRuleEntity.confirmations] the total.
 */
object InstallmentPlanRule {
    const val MATCH_TYPE = "INSTALLMENT_PLAN"
    const val PAYMENT_MATCH_TYPE = "INSTALLMENT_PAYMENT"
    const val REVIEW_REASON = "INSTALLMENT_MIGRATION_REVIEW"

    fun isPlan(rule: LearningRuleEntity): Boolean = rule.matchType == MATCH_TYPE || rule.matchType == PAYMENT_MATCH_TYPE

    fun totals(rules: List<LearningRuleEntity>): Map<String, Int> =
        rules.filter { it.matchType == MATCH_TYPE && it.deletedAt == null && it.confirmations > 0 && it.reason != REVIEW_REASON }
            .associate { it.matchValue to it.confirmations }

    fun legacyTotals(rules: List<LearningRuleEntity>): Map<String, Int> = rules
        .filter { it.matchType == MATCH_TYPE && it.deletedAt == null && it.confirmations > 0 && !it.matchValue.startsWith("PLAN:") }
        .associate { it.matchValue to it.confirmations }

    /** Bind by SMS natural identity, which survives server ID merges and backup restore. */
    fun bindings(rules: List<LearningRuleEntity>): Map<String, String> = rules
        .filter { it.matchType == PAYMENT_MATCH_TYPE && it.deletedAt == null && it.reason?.startsWith("PLAN:") == true }
        .associate { it.matchValue to requireNotNull(it.reason) }
}
