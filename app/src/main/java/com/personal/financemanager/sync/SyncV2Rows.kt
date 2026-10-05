package com.personal.financemanager.sync

import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.security.PrivacyRuntime

internal class SyncV2Rows(private val db: FinanceDatabase) {
    // Parents precede children on a fresh dataset. All lists include tombstones.
    suspend fun all(): List<SyncV2Row> = buildList {
        db.financialGoalDao().getAll().forEach { add(SyncV2Row("financial_goals", it.toServerJson())) }
        db.goalMovementDao().getAll().forEach { add(SyncV2Row("goal_movements", it.toServerJson())) }
        db.learningRuleDao().getAll().forEach { add(SyncV2Row("learning_rules", it.toServerJson())) }
        db.budgetDao().getAll().forEach { add(SyncV2Row("budgets", it.toServerJson())) }
        db.wealthItemDao().getAll().forEach { add(SyncV2Row("wealth_items", it.toServerJson())) }
        db.transactionDao().getAllForSync().forEach { add(SyncV2Row("transactions", it.toServerJson())) }
    }

    suspend fun find(remote: SyncV2Row): SyncV2Row? = when (remote.kind) {
        "transactions" -> {
            val byId = db.transactionDao().findById(remote.id)
            val dedupe = remote.payload.optString("dedupe_key").takeUnless { it.isBlank() || it == "null" }
            val byKey = dedupe?.let { db.transactionDao().findByDedupeKey(it) }
            check(byId == null || byKey == null || byId.id == byKey.id) { "دو شناسه برای یک تراکنش وجود دارد؛ بررسی دستی لازم است." }
            (byKey ?: byId)?.toServerJson()
        }
        "learning_rules" -> {
            val byId = db.learningRuleDao().findById(remote.id)
            val byKey = db.learningRuleDao().findAny(remote.payload.getString("match_type"), remote.payload.getString("match_value"))
            check(byId == null || byKey == null || byId.id == byKey.id) { "دو شناسه برای یک قانون وجود دارد؛ بررسی دستی لازم است." }
            (byKey ?: byId)?.toServerJson()
        }
        "budgets" -> db.budgetDao().find(remote.id)?.toServerJson()
        "wealth_items" -> db.wealthItemDao().findById(remote.id)?.toServerJson()
        "financial_goals" -> db.financialGoalDao().findById(remote.id)?.toServerJson()
        "goal_movements" -> db.goalMovementDao().findById(remote.id)?.toServerJson()
        else -> error("نوع رکورد پشتیبانی نمی‌شود")
    }?.let { SyncV2Row(remote.kind, it) }

    suspend fun apply(remote: SyncV2Row) {
        when (remote.kind) {
            "transactions" -> {
                val oldRow = find(remote)
                val old = oldRow?.let { db.transactionDao().findById(it.id) }
                val incoming = remote.payload.toEntity()
                val merged = incoming.copy(
                    sender = old?.sender?.takeIf { it.isNotBlank() } ?: incoming.sender,
                    rawSms = PrivacyRuntime.rawSmsForLocalStorage(old?.rawSms?.takeIf { it.isNotBlank() } ?: incoming.rawSms)
                )
                if (old != null && old.id != incoming.id) db.transactionDao().deleteForSyncMerge(old.id)
                db.transactionDao().upsertFromServer(merged)
            }
            "learning_rules" -> {
                val old = find(remote)
                if (old != null && old.id != remote.id) db.learningRuleDao().deleteForSyncMerge(old.id)
                db.learningRuleDao().upsert(remote.payload.toLearningRule())
            }
            "budgets" -> db.budgetDao().upsert(remote.payload.toBudget())
            "wealth_items" -> db.wealthItemDao().upsert(remote.payload.toWealthItem())
            "financial_goals" -> db.financialGoalDao().upsert(remote.payload.toFinancialGoal())
            "goal_movements" -> db.goalMovementDao().upsert(remote.payload.toGoalMovement())
            else -> error("نوع رکورد پشتیبانی نمی‌شود")
        }
    }

    suspend fun markAcknowledged(row: SyncV2Row) {
        if (row.kind == "transactions") {
            // Caller has compared the WHOLE payload inside the same Room transaction.
            val entity = db.transactionDao().findById(row.id) ?: return
            db.transactionDao().upsertFromServer(entity.copy(syncStatus = "SYNCED"))
        }
    }
}
