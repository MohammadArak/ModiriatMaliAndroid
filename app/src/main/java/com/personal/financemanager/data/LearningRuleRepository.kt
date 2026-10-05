package com.personal.financemanager.data

import android.content.Context
import androidx.room.withTransaction
import com.personal.financemanager.ui.InstallmentTracker
import com.personal.financemanager.ui.InstallmentSeries
import com.personal.financemanager.sync.SyncScheduler
import com.personal.financemanager.sync.SyncV2Coordinator
import com.personal.financemanager.sync.SyncStateStore
import com.personal.financemanager.parser.GenericBankSmsParser
import com.personal.financemanager.parser.SmartTransactionSuggestion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlin.math.min

class LearningRuleRepository internal constructor(
    private val database: FinanceDatabase,
    private val requestSync: () -> Unit
) {
    constructor(context: Context) : this(FinanceDatabase.get(context), { SyncScheduler.enqueueNow(context.applicationContext) })
    private val dao = database.learningRuleDao()
    private val syncDispatch = TransactionSyncDispatch(requestSync)
    val syncSchedulingRetryNeeded = syncDispatch.retryNeeded
    /** Request scheduling only; never repeat installment reconciliation or financial writes. */
    fun retrySyncScheduling(): Boolean {
        check(!database.inTransaction()) { "Retry scheduling outside the caller transaction" }
        return syncDispatch.request()
    }

    fun observeAll(): Flow<List<LearningRuleEntity>> = dao.observeAll()
    suspend fun getAll(): List<LearningRuleEntity> = dao.getAll()

    suspend fun delete(id: String) = database.withTransaction {
        retireRule(id)
    }

    /** Local rule writes and their scheduling intent share the caller's Room transaction. */
    private suspend fun persistRule(rule: LearningRuleEntity) {
        dao.upsert(rule)
        database.recordSyncDispatchIntent()
    }

    private suspend fun retireRule(id: String) {
        val current = dao.findById(id) ?: return
        if (current.deletedAt != null) return
        val now = nextRevision(current.updatedAt)
        dao.markDeleted(id, now, now)
        database.recordSyncDispatchIntent()
    }

    private fun nextRevision(previous: Long? = null): Long {
        check(previous != Long.MAX_VALUE) { "Rule revision is exhausted" }
        return maxOf(System.currentTimeMillis(), (previous ?: 0L) + 1L)
    }

    suspend fun userRules(): List<UserCategoryRule> = dao.getAll().mapNotNull(UserCategoryRule::from)

    suspend fun installmentTotals(): Map<String, Int> = InstallmentPlanRule.totals(dao.getAll())

    /** Persist inferred membership before later amounts, edits, sync merges or history imports arrive. */
    internal suspend fun reconcileInstallments(): List<InstallmentSeries> {
        database.requireStandaloneFinancialAction()
        val (series, changed) = SyncV2Coordinator.withStableProfile {
            database.withTransaction {
                reconcileInstallmentsLocked()
            }
        }
        if (changed) syncDispatch.request()
        return series
    }

    private suspend fun reconcileInstallmentsLocked(): Pair<List<InstallmentSeries>, Boolean> {
        var changed = false
        val rows = database.transactionDao().getAllForSync()
        val rules = dao.getAll()
        val totals = InstallmentPlanRule.totals(rules)
        val bindings = InstallmentPlanRule.bindings(rules)
        val series = InstallmentTracker.build(rows, totals, bindings)
        if (!SyncStateStore.profilePullComplete(database.openHelper.writableDatabase)) return series to false
        val byId = rows.associateBy { it.id }
        series.forEach { plan ->
            plan.transactionIds.mapNotNull(byId::get).filter { it.dedupeKey !in bindings }.forEach {
                bindPayment(it, plan.id, planLabel(plan))
                changed = true
            }
        }
        val migrated = InstallmentTracker.legacyAssignments(rows, series, totals)
        migrated.forEach { (id, legacy) ->
            val old = rules.single { it.matchType == InstallmentPlanRule.MATCH_TYPE && it.matchValue == legacy.first }
            setInstallmentTotal(id, legacy.second, series.first { it.id == id }.title)
            retireRule(old.id)
            changed = true
        }
        // An ambiguous old setting is never assigned later merely because another loan disappears.
        rules.filter { it.matchType == InstallmentPlanRule.MATCH_TYPE && it.deletedAt == null &&
            !it.matchValue.startsWith("PLAN:") && it.reason != InstallmentPlanRule.REVIEW_REASON &&
            migrated.values.none { old -> old.first == it.matchValue } }.forEach { old ->
            persistRule(old.copy(reason = InstallmentPlanRule.REVIEW_REASON, updatedAt = nextRevision(old.updatedAt)))
            changed = true
        }
        return series to changed
    }

    internal suspend fun assignLegacyInstallmentTotal(planId: String, legacyId: String, total: Int?, title: String): Boolean = database.withTransaction {
        if (!SyncStateStore.profilePullComplete(database.openHelper.writableDatabase)) return@withTransaction false
        if (!planId.startsWith("PLAN:") || legacyId.startsWith("PLAN:") || (total != null && total !in 1..360)) return@withTransaction false
        val old = dao.find(InstallmentPlanRule.MATCH_TYPE, legacyId) ?: return@withTransaction false
        val plans = reconcileInstallmentsLocked().first
        val plan = plans.firstOrNull { it.id == planId } ?: return@withTransaction false
        if (total != null && total < plan.paidCount) return@withTransaction false
        setInstallmentTotal(planId, total, title)
        retireRule(old.id)
        true
    }

    internal suspend fun saveInstallmentTotal(planId: String, total: Int?, title: String): Boolean = database.withTransaction {
        if (!SyncStateStore.profilePullComplete(database.openHelper.writableDatabase)) return@withTransaction false
        if (total != null && total !in 1..360) return@withTransaction false
        val plan = reconcileInstallmentsLocked().first.firstOrNull { it.id == planId } ?: return@withTransaction false
        if (total != null && total < plan.paidCount) return@withTransaction false
        setInstallmentTotal(planId, total, title)
        true
    }

    private suspend fun bindPayment(tx: TransactionEntity, planId: String, title: String) {
        val old = dao.findAny(InstallmentPlanRule.PAYMENT_MATCH_TYPE, tx.dedupeKey)
        if (old?.deletedAt == null && old?.reason == planId) return
        val now = nextRevision(old?.updatedAt)
        persistRule(LearningRuleEntity(
            id = old?.id ?: UUID.nameUUIDFromBytes((InstallmentPlanRule.PAYMENT_MATCH_TYPE + "|" + tx.dedupeKey).toByteArray(Charsets.UTF_8)).toString(),
            matchType = InstallmentPlanRule.PAYMENT_MATCH_TYPE, matchValue = tx.dedupeKey,
            displayValue = title, category = com.personal.financemanager.parser.SmartTransactionClassifier.CATEGORY_INSTALLMENTS,
            reason = planId, confirmations = 0, corrections = 0, confidence = 1.0,
            createdAt = old?.createdAt ?: now, updatedAt = now, deletedAt = null))
    }

    private fun planLabel(plan: InstallmentSeries): String = plan.title + " · شروع " +
        com.personal.financemanager.ui.PersianDateFormatter.format(java.time.Instant.ofEpochMilli(plan.firstPaidAt)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate())

    /** Move selected payments into a new loan, or into another existing loan. */
    internal suspend fun moveInstallmentPayments(sourceId: String, paymentIds: Set<String>, destinationId: String?, total: Int?): Boolean = database.withTransaction {
        if (!SyncStateStore.profilePullComplete(database.openHelper.writableDatabase)) return@withTransaction false
        val plans = reconcileInstallmentsLocked().first
        val source = plans.firstOrNull { it.id == sourceId } ?: return@withTransaction false
        if (paymentIds.isEmpty() || !source.transactionIds.containsAll(paymentIds) ||
            (destinationId == null && paymentIds.size == source.transactionIds.size)) return@withTransaction false
        val destination = destinationId?.let { id -> plans.firstOrNull { it.id == id && id != sourceId } }
        if (destinationId != null && destination == null) return@withTransaction false
        val id = destination?.id ?: "PLAN:${UUID.randomUUID()}"
        val rows = database.transactionDao().getAllForSync().filter { it.id in paymentIds }
        if (rows.size != paymentIds.size || rows.any { !InstallmentTracker.isInstallment(it) }) return@withTransaction false
        if (destination == null && total != null && (total < rows.size || total > 360)) return@withTransaction false
        val label = destination?.let(::planLabel) ?: (source.title + " · شروع " +
            com.personal.financemanager.ui.PersianDateFormatter.format(java.time.Instant.ofEpochMilli(rows.minOf { it.transactionAt })
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()))
        rows.forEach { bindPayment(it, id, label) }
        if (destination == null) setInstallmentTotal(id, total, source.title)
        true
    }

    /** Saves (or with a null/zero total, retires) the length of one instalment plan. */
    suspend fun setInstallmentTotal(seriesId: String, total: Int?, title: String) = database.withTransaction {
        val existing = dao.findAny(InstallmentPlanRule.MATCH_TYPE, seriesId)
        if (total == null || total <= 0) {
            existing?.takeIf { it.deletedAt == null }?.let { retireRule(it.id) }
            return@withTransaction
        }
        val now = nextRevision(existing?.updatedAt)
        persistRule(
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
        label: String,
        replacingRuleId: String? = null
    ): LearningRuleEntity? = database.withTransaction {
        val value = UserCategoryRule.encode(merchantContains, minToman, maxToman)
        if (value.startsWith("contains=;")) return@withTransaction null
        val replacing = replacingRuleId?.let { dao.findById(it) }
        if (replacingRuleId != null && (replacing == null || replacing.deletedAt != null ||
                replacing.matchType != UserCategoryRule.MATCH_TYPE)) return@withTransaction null
        val existing = dao.findAny(UserCategoryRule.MATCH_TYPE, value)
        val now = nextRevision(existing?.updatedAt)
        // Preflight the old rule before inserting a replacement; an exhausted revision rejects all writes.
        if (replacing != null && replacing.id != existing?.id) nextRevision(replacing.updatedAt)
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
        persistRule(rule)
        if (replacing != null && replacing.id != rule.id) retireRule(replacing.id)
        rule
    }

    /** UI operations issue a receipt only after their standalone Room transaction commits. */
    suspend fun saveUserRuleWithUndo(
        expected: LearningRuleEntity?,
        merchantContains: String,
        minToman: Long?,
        maxToman: Long?,
        category: String,
        label: String
    ): LearningRuleUndoReceipt? {
        database.requireStandaloneFinancialAction()
        if (merchantContains.isBlank() || category.isBlank() || (minToman != null && minToman < 0) ||
            (maxToman != null && maxToman < 0) || (minToman != null && maxToman != null && minToman > maxToman)) return null
        return database.withTransaction {
            if (expected != null && (expected.deletedAt != null || expected.matchType != UserCategoryRule.MATCH_TYPE ||
                    dao.findById(expected.id) != expected)) return@withTransaction null
            val value = UserCategoryRule.encode(merchantContains, minToman, maxToman)
            if (value.startsWith("contains=;")) return@withTransaction null
            val target = dao.findAny(UserCategoryRule.MATCH_TYPE, value)
            val before = listOfNotNull(expected, target).distinctBy { it.id }.sortedBy { it.id }
            if (before.any { it.updatedAt == Long.MAX_VALUE }) return@withTransaction null
            val saved = saveUserRule(merchantContains, minToman, maxToman, category, label, expected?.id)
                ?: return@withTransaction null
            val ids = (before.map { it.id } + saved.id).distinct().sorted()
            val after = ids.map { requireNotNull(dao.findById(it)) }
            LearningRuleUndoReceipt(database, before, after)
        }
    }

    suspend fun deleteWithUndo(expected: LearningRuleEntity): LearningRuleUndoReceipt? {
        database.requireStandaloneFinancialAction()
        return database.withTransaction {
            if (expected.deletedAt != null || InstallmentPlanRule.isPlan(expected) ||
                    expected.updatedAt == Long.MAX_VALUE || dao.findById(expected.id) != expected) return@withTransaction null
            delete(expected.id)
            LearningRuleUndoReceipt(database, listOf(expected), listOf(requireNotNull(dao.findById(expected.id))))
        }
    }

    suspend fun undo(receipt: LearningRuleUndoReceipt): Boolean {
        database.requireStandaloneFinancialAction()
        if (receipt.database !== database) return false
        return receipt.mutex.withLock {
            if (receipt.consumed) return@withLock false
            val restored = database.withTransaction {
                val before = receipt.before.associateBy { it.id }
                if (receipt.after.isEmpty() || receipt.after.size > 2 || before.size != receipt.before.size ||
                    receipt.after.map { it.id }.toSet().size != receipt.after.size ||
                    !receipt.after.map { it.id }.containsAll(before.keys)) return@withTransaction false
                val changes = receipt.after.map { after ->
                    if (dao.findById(after.id) != after || dao.findAny(after.matchType, after.matchValue) != after ||
                            after.updatedAt == Long.MAX_VALUE || InstallmentPlanRule.isPlan(after)) return@withTransaction false
                    val previous = before[after.id]
                    if (previous != null && (previous.matchType != after.matchType || previous.matchValue != after.matchValue ||
                            previous.createdAt != after.createdAt)) return@withTransaction false
                    val now = nextRevision(after.updatedAt)
                    if (previous == null) after.copy(updatedAt = now, deletedAt = now)
                    else after.copy(displayValue = previous.displayValue, category = previous.category, reason = previous.reason,
                        confirmations = previous.confirmations, corrections = previous.corrections, confidence = previous.confidence,
                        updatedAt = now, deletedAt = previous.deletedAt)
                }
                changes.forEach { persistRule(it) }
                true
            }
            if (restored) receipt.consumed = true
            restored
        }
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
    ): LearningRuleEntity? = database.withTransaction {
        val key = keyFor(transaction) ?: return@withTransaction null
        val existing = dao.findAny(key.first, key.second)
        val now = nextRevision(existing?.updatedAt)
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
        persistRule(next)
        next
    }

    suspend fun upsertFromServer(rule: LearningRuleEntity) = database.withTransaction {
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
