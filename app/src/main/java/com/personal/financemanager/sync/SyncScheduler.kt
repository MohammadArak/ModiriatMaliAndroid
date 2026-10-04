package com.personal.financemanager.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

object SyncScheduler {
    private val networkConstraint = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private val checkpointFailure = MutableStateFlow(false)
    @Volatile private var checkpoint: SyncSchedulingCheckpointJournal? = null
    private val operations = SyncSchedulingCoordinator(
        onImmediateCheckpoint = { checkpoint?.record(SyncSchedulingChannel.IMMEDIATE, it) },
        onPeriodicCheckpoint = { checkpoint?.record(SyncSchedulingChannel.PERIODIC, it) },
    )
    internal val schedulingState = combine(operations.state, checkpointFailure) { observed, storageFailed ->
        observed.copy(retryNeeded = observed.retryNeeded || storageFailed)
    }
    internal val schedulingRequesting get() = operations.requesting

    fun enqueueNow(context: Context) {
        ensureCheckpoint(context)
        operations.enqueueImmediate {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(networkConstraint).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("finance-sync-now", ExistingWorkPolicy.APPEND_OR_REPLACE, request).result
        }
    }

    fun schedulePeriodic(context: Context) {
        ensureCheckpoint(context)
        operations.enqueuePeriodic { submitPeriodic(context) }
    }

    internal fun retryScheduling(context: Context, requestImmediate: () -> Unit): Boolean {
        ensureCheckpoint(context)
        return operations.requestRetry({ submitPeriodic(context) }, requestImmediate)
    }

    private fun ensureCheckpoint(context: Context) {
        if (checkpoint != null) return
        synchronized(this) {
            if (checkpoint != null) return
            val appContext = context.applicationContext
            checkpoint = SyncSchedulingCheckpointJournal(
                { SyncSchedulingCheckpointFile(appContext) },
                Executors.newSingleThreadExecutor { task ->
                    Thread(task, "finance-enqueue-checkpoint").apply { isDaemon = true }
                },
                operations::restoreWarnings,
                { checkpointFailure.value = it },
            )
        }
    }

    private fun submitPeriodic(context: Context) =
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "finance-sync-periodic", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(networkConstraint).build()
        ).result
}
