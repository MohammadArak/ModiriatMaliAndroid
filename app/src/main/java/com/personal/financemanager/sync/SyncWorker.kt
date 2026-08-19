package com.personal.financemanager.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.personal.financemanager.data.FinanceDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = ServerPreferences(applicationContext)
        val state = prefs.snapshot()
        if (!state.configured) return@withContext Result.success()
        if (!state.baseUrl.startsWith("https://")) {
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

            val pending = transactionDao.getPendingSync(250)
            if (pending.isNotEmpty()) {
                client.push(pending)
                transactionDao.markSynced(pending.map { it.id })
            }

            var cursor = prefs.snapshot().lastCursor
            for (page in 0 until 5) {
                val pulled = client.pull(cursor, 500)
                pulled.transactions.forEach { remote ->
                    val local = transactionDao.findById(remote.id)
                    val sameSms = transactionDao.findByDedupeKey(remote.dedupeKey)
                    val conflictsWithAnotherLocalId = sameSms != null && sameSms.id != remote.id
                    if (!conflictsWithAnotherLocalId &&
                        (local == null || (local.syncStatus == "SYNCED" && remote.updatedAt >= local.updatedAt))
                    ) {
                        transactionDao.upsertFromServer(remote)
                    }
                }
                cursor = pulled.nextCursor
                if (pulled.transactions.size < 500) break
            }
            prefs.setCursor(cursor)

            val remoteProfile = client.pullProfile()
            remoteProfile.learningRules.forEach { remote ->
                val local = learningDao.findById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    learningDao.upsert(remote)
                }
            }
            remoteProfile.budgets.forEach { remote ->
                val local = budgetDao.find(remote.category)
                if (local == null || remote.updatedAt > local.updatedAt) {
                    budgetDao.upsert(remote)
                }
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
                val local = goalMovementDao.findById(remote.id)
                if (local == null || remote.updatedAt > local.updatedAt) goalMovementDao.upsert(remote)
            }

            client.pushProfile(
                learningRules = learningDao.getAll(),
                budgets = budgetDao.getAll(),
                wealthItems = wealthDao.getAll(),
                financialGoals = goalDao.getAll(),
                goalMovements = goalMovementDao.getAll()
            )

            prefs.markSuccess()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { error ->
                prefs.markError(error.message ?: error.javaClass.simpleName)
                if (runAttemptCount < 5) Result.retry() else Result.failure()
            }
        )
    }
}
