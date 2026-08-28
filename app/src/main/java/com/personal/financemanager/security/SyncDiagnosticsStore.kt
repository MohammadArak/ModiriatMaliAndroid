
package com.personal.financemanager.security

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.Executors

class SyncDiagnosticsStore private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    data class Snapshot(
        val state: String,
        val startedAt: Long,
        val finishedAt: Long,
        val retryCount: Int,
        val conflictCount: Int,
        val queuedCount: Int,
        val runningCount: Int,
        val failedCount: Int,
        val lastDetail: String,
    ) {
        val durationMillis: Long get() = if (startedAt > 0 && finishedAt >= startedAt) finishedAt - startedAt else 0L
    }

    fun markStarted(): String {
        val runId = UUID.randomUUID().toString()
        prefs.edit()
            .putString(KEY_RUN_ID, runId)
            .putString(KEY_STATE, "RUNNING")
            .putLong(KEY_STARTED_AT, System.currentTimeMillis())
            .putLong(KEY_FINISHED_AT, 0L)
            .putString(KEY_DETAIL, "")
            .apply()
        return runId
    }

    fun markSucceeded(runId: String) = finish(runId, "SUCCEEDED", "")
    fun markRetry(runId: String, detail: String = "retry requested") {
        prefs.edit().putInt(KEY_RETRY_COUNT, prefs.getInt(KEY_RETRY_COUNT, 0) + 1).apply()
        finish(runId, "RETRY", detail)
    }
    fun markFailed(runId: String, detail: String = "worker failed") = finish(runId, "FAILED", detail)

    fun recordConflict(detail: String) {
        prefs.edit()
            .putInt(KEY_CONFLICT_COUNT, prefs.getInt(KEY_CONFLICT_COUNT, 0) + 1)
            .putString(KEY_DETAIL, detail.take(240))
            .apply()
    }

    private fun finish(runId: String, state: String, detail: String) {
        if (prefs.getString(KEY_RUN_ID, "") != runId) return
        prefs.edit()
            .putString(KEY_STATE, state)
            .putLong(KEY_FINISHED_AT, System.currentTimeMillis())
            .putString(KEY_DETAIL, detail.take(240))
            .apply()
    }

    fun snapshot(): Snapshot = Snapshot(
        state = prefs.getString(KEY_STATE, "NEVER") ?: "NEVER",
        startedAt = prefs.getLong(KEY_STARTED_AT, 0L),
        finishedAt = prefs.getLong(KEY_FINISHED_AT, 0L),
        retryCount = prefs.getInt(KEY_RETRY_COUNT, 0),
        conflictCount = prefs.getInt(KEY_CONFLICT_COUNT, 0),
        queuedCount = prefs.getInt(KEY_QUEUED, 0),
        runningCount = prefs.getInt(KEY_RUNNING, 0),
        failedCount = prefs.getInt(KEY_FAILED, 0),
        lastDetail = prefs.getString(KEY_DETAIL, "") ?: "",
    )

    fun refreshWorkManagerState() {
        EXECUTOR.execute {
            val infos = linkedMapOf<String, WorkInfo>()
            try {
                val manager = WorkManager.getInstance(appContext)
                val uniqueName = UNIQUE_WORK_NAME
                if (uniqueName.isNotBlank()) {
                    manager.getWorkInfosForUniqueWork(uniqueName).get().forEach { infos[it.id.toString()] = it }
                }
                val tags = listOf(SYNC_TAG, "sync", "finance-sync", "finance_sync").filter(String::isNotBlank).distinct()
                tags.forEach { candidate ->
                    runCatching { manager.getWorkInfosByTag(candidate).get() }.getOrDefault(emptyList())
                        .forEach { infos[it.id.toString()] = it }
                }
                val values = infos.values
                prefs.edit()
                    .putInt(KEY_QUEUED, values.count { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED })
                    .putInt(KEY_RUNNING, values.count { it.state == WorkInfo.State.RUNNING })
                    .putInt(KEY_FAILED, values.count { it.state == WorkInfo.State.FAILED })
                    .apply()
            } catch (error: Throwable) {
                prefs.edit().putString(KEY_DETAIL, "WorkManager: ${error.javaClass.simpleName}").apply()
            }
        }
    }

    companion object {
        private const val FILE_NAME = "sync_diagnostics"
        private const val UNIQUE_WORK_NAME = "finance-sync-now"
        private const val SYNC_TAG = ""
        private const val KEY_RUN_ID = "run_id"
        private const val KEY_STATE = "state"
        private const val KEY_STARTED_AT = "started_at"
        private const val KEY_FINISHED_AT = "finished_at"
        private const val KEY_RETRY_COUNT = "retry_count"
        private const val KEY_CONFLICT_COUNT = "conflict_count"
        private const val KEY_QUEUED = "queued_count"
        private const val KEY_RUNNING = "running_count"
        private const val KEY_FAILED = "failed_count"
        private const val KEY_DETAIL = "last_detail"
        private val EXECUTOR = Executors.newSingleThreadExecutor()
        @Volatile private var instance: SyncDiagnosticsStore? = null
        fun get(context: Context): SyncDiagnosticsStore = instance ?: synchronized(this) {
            instance ?: SyncDiagnosticsStore(context).also { instance = it }
        }
    }
}
