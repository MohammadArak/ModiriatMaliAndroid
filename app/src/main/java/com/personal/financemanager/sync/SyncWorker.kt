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
            val dao = FinanceDatabase.get(applicationContext).transactionDao()
            val client = SyncApiClient(state.baseUrl, state.apiKey)
            val pending = dao.getPendingSync(250)
            if (pending.isNotEmpty()) {
                client.push(pending)
                dao.markSynced(pending.map { it.id })
            }
            var cursor = prefs.snapshot().lastCursor
            for (page in 0 until 5) {
                val pulled = client.pull(cursor, 500)
                pulled.transactions.forEach { remote ->
                    val local = dao.findById(remote.id)
                    val sameSms = dao.findByDedupeKey(remote.dedupeKey)
                    val conflictsWithAnotherLocalId = sameSms != null && sameSms.id != remote.id
                    if (!conflictsWithAnotherLocalId && (local == null || (local.syncStatus == "SYNCED" && remote.updatedAt >= local.updatedAt))) {
                        dao.upsertFromServer(remote)
                    }
                }
                cursor = pulled.nextCursor
                if (pulled.transactions.size < 500) break
            }
            prefs.setCursor(cursor)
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
