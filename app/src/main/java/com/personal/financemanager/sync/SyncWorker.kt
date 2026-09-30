package com.personal.financemanager.sync

import android.content.Context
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
            SyncV2Coordinator.sync(applicationContext)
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
