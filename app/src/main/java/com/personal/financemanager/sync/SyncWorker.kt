package com.personal.financemanager.sync

import android.content.Context
import androidx.room.withTransaction
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.SyncDispatchJournal
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = ServerPreferences(applicationContext)
        if (!prefs.snapshot().configured) return@withContext Result.success()
        val session = prefs.syncSession()
        try {
            val database = FinanceDatabase.get(applicationContext)
            val journal = SyncDispatchJournal(database.openHelper.writableDatabase)
            val generation = database.withTransaction {
                check(prefs.syncSession() == session) { "Sync session changed" }
                journal.pendingGeneration()
            }
            SyncV2Coordinator.sync(applicationContext)
            database.withTransaction {
                // This acknowledges scheduling intent, not every financial row or conflict.
                // A new producer or changed profile must retain its own request.
                if (prefs.syncSession() == session) journal.complete(generation)
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (prefs.syncSession() == session) prefs.markError(SyncV2Coordinator.errorMessage(error))
            if (error is SyncHttpException && error.status in listOf(401, 403, 404, 422)) Result.failure()
            else if (runAttemptCount < 5) Result.retry() else Result.failure()
        } catch (_: LinkageError) {
            prefs.markError("باز کردن پایگاه دادهٔ رمزگذاری‌شده ممکن نشد.")
            Result.failure()
        }
    }
}
