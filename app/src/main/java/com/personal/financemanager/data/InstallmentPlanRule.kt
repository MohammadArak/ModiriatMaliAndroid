package com.personal.financemanager.data

/**
 * The user-entered length of an instalment plan, stored as a learning-rule row so it
 * syncs to other devices with the profile (the server accepts any match type).
 * [LearningRuleEntity.matchValue] is the plan id, [LearningRuleEntity.confirmations] the total.
 */
object InstallmentPlanRule {
    const val MATCH_TYPE = "INSTALLMENT_PLAN"

    fun isPlan(rule: LearningRuleEntity): Boolean = rule.matchType == MATCH_TYPE

    fun totals(rules: List<LearningRuleEntity>): Map<String, Int> =
        rules.filter { isPlan(it) && it.deletedAt == null && it.confirmations > 0 }
            .associate { it.matchValue to it.confirmations }
}
