package com.personal.financemanager.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.security.PrivacyRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = ServerPreferences(applicationContext)
        val state = prefs.snapshot()
        if (!state.configured) return@withContext Result.success()
        if (!isValidSyncEndpoint(state.baseUrl)) {
            prefs.markError("برای امنیت اطلاعات بانکی، آدرس سرور باید HTTPS باشد.")
            return@withContext Result.failure()
        }

        runCatching {
            val database = FinanceDatabase.get(applicationContext)
            val transactionDao = database.transactionDao()
            val learningDao = database.learningRuleDao()
            val budgetDao = database.budgetDao()
            val wealthDao = database.wealthItemDao()
            val goalDao = database.financialGoalDao()
            val goalMovementDao = database.goalMovementDao()
            val client = SyncApiClient(state.baseUrl, state.apiKey)

            // Drain the whole local queue in bounded batches instead of syncing only
            // the first 250 rows and waiting for a future scheduler trigger.
            var pushBatches = 0
            while (pushBatches < MAX_PUSH_BATCHES) {
                val pending = transactionDao.getPendingSync(PUSH_BATCH_SIZE)
                if (pending.isEmpty()) break
                val pushed = client.push(pending)
                if (pushed.accepted != pending.size) {
                    error("سرور فقط ${pushed.accepted} از ${pending.size} تراکنش را پذیرفت")
                }
                pending.forEach { pushedSnapshot ->
                    transactionDao.markSyncedIfUnchanged(
                        id = pushedSnapshot.id,
                        expectedUpdatedAt = pushedSnapshot.updatedAt
                    )
                }

                // If both canonical and legacy random IDs already exist locally, the
                // legacy row can be removed immediately. Otherwise pull below will
                // fetch the canonical server row and reconcile it by dedupeKey.
                for ((legacyId, canonicalId) in pushed.idAliases) {
                    if (transactionDao.findById(canonicalId) != null) {
                        transactionDao.deleteForSyncMerge(legacyId)
                    }
                }
                pushBatches++
                if (pending.size < PUSH_BATCH_SIZE) break
            }

            var cursor = prefs.snapshot().lastCursor
            var cursorId = prefs.snapshot().lastCursorId
            var pullPages = 0
            while (pullPages < MAX_PULL_PAGES) {
                val pulled = client.pull(cursor, cursorId, PULL_PAGE_SIZE)
                pulled.transactions.forEach { remote ->
                    val local = transactionDao.findById(remote.id)
                    val sameSms = transactionDao.findByDedupeKey(remote.dedupeKey)

                    if (sameSms != null && sameSms.id != remote.id) {
                        if (sameSms.syncStatus == "SYNCED" && remote.updatedAt >= sameSms.updatedAt) {
                            transactionDao.deleteForSyncMerge(sameSms.id)
                            transactionDao.upsertFromServer(mergeRemoteTransaction(remote, sameSms, PrivacyRuntime::rawSmsForLocalStorage))
                        }
                    } else if (local == null || (local.syncStatus == "SYNCED" && remote.updatedAt >= local.updatedAt)) {
                        transactionDao.upsertFromServer(mergeRemoteTransaction(remote, local, PrivacyRuntime::rawSmsForLocalStorage))
                    }
                }

                cursor = pulled.nextCursor
                cursorId = pulled.nextCursorId
                pullPages++
                if (pulled.transactions.size < PULL_PAGE_SIZE) break
            }
            prefs.setCursor(cursor, cursorId)

            val remoteProfile = client.pullProfile()
            remoteProfile.learningRules.forEach { remote ->
                val localById = learningDao.findById(remote.id)
                val localByMatch = learningDao.findAny(remote.matchType, remote.matchValue)
                val newestLocal = listOfNotNull(localById, localByMatch).maxByOrNull { it.updatedAt }
                if (newestLocal == null || remote.updatedAt >= newestLocal.updatedAt) {
                    // REPLACE also collapses a legacy random UUID that has the same natural rule key.
                    learningDao.upsert(remote)
                }
            }
            remoteProfile.budgets.forEach { remote ->
                val local = budgetDao.find(remote.category)
                if (local == null || remote.updatedAt > local.updatedAt) budgetDao.upsert(remote)
            }
            remoteProfile.wealthItems.forEach { remote ->
                val local = wealthDao.findById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) wealthDao.upsert(remote)
            }
            remoteProfile.financialGoals.forEach { remote ->
                val local = goalDao.findById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) goalDao.upsert(remote)
            }
            remoteProfile.goalMovements.forEach { remote ->
                // FK-backed local integrity: ignore corrupt historical server rows
                // that refer to a goal which no longer exists at all.
                if (goalDao.findById(remote.goalId) != null) {
                    val local = goalMovementDao.findById(remote.id)
                    if (local == null || remote.updatedAt > local.updatedAt) goalMovementDao.upsert(remote)
                }
            }

            // Incremental, batched profile push: only rows changed since the last successful
            // push, one kind per request, in dependency order (goals before their movements).
            val pushedThrough = prefs.profilePushedThrough()
            val rules = learningDao.getAll()
            val budgets = budgetDao.getAll()
            val wealth = wealthDao.getAll()
            val goals = goalDao.getAll()
            val movements = goalMovementDao.getAll()
            val watermark = listOf(
                rules.maxOfOrNull { it.updatedAt }, budgets.maxOfOrNull { it.updatedAt },
                wealth.maxOfOrNull { it.updatedAt }, goals.maxOfOrNull { it.updatedAt },
                movements.maxOfOrNull { it.updatedAt }
            ).maxOf { it ?: 0L }
            planProfileBatches(ProfileKind.LEARNING_RULES, rules, { it.updatedAt }, pushedThrough).forEach {
                client.pushProfile(it.rows, emptyList(), emptyList(), emptyList(), emptyList())
            }
            planProfileBatches(ProfileKind.BUDGETS, budgets, { it.updatedAt }, pushedThrough).forEach {
                client.pushProfile(emptyList(), it.rows, emptyList(), emptyList(), emptyList())
            }
            planProfileBatches(ProfileKind.WEALTH_ITEMS, wealth, { it.updatedAt }, pushedThrough).forEach {
                client.pushProfile(emptyList(), emptyList(), it.rows, emptyList(), emptyList())
            }
            planProfileBatches(ProfileKind.FINANCIAL_GOALS, goals, { it.updatedAt }, pushedThrough).forEach {
                client.pushProfile(emptyList(), emptyList(), emptyList(), it.rows, emptyList())
            }
            planProfileBatches(ProfileKind.GOAL_MOVEMENTS, movements, { it.updatedAt }, pushedThrough).forEach {
                client.pushProfile(emptyList(), emptyList(), emptyList(), emptyList(), it.rows)
            }
            if (watermark > pushedThrough) prefs.setProfilePushedThrough(watermark)

            prefs.markSuccess()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { error ->
                if (error is CancellationException) throw error
                prefs.markError(error.message ?: error.javaClass.simpleName)
                if (runAttemptCount < 5) Result.retry() else Result.failure()
            }
        )
    }

    companion object {
        private const val PUSH_BATCH_SIZE = 250
        private const val PULL_PAGE_SIZE = 500
        private const val MAX_PUSH_BATCHES = 100
        private const val MAX_PULL_PAGES = 100
    }
}
