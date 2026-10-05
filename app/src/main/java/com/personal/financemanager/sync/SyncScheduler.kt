package com.personal.financemanager.sync

import android.content.Context
import androidx.room.withTransaction
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.recoverPendingTransactionSyncIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
    private val recoveryScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    @Volatile private var recovery: SyncDispatchRecovery? = null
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

    /** One background recovery check per process; no financial replay or profile lock. */
    fun recoverCommittedRequests(context: Context) {
        ensureCheckpoint(context)
        val appContext = context.applicationContext
        val actor = synchronized(this) {
            recovery ?: SyncDispatchRecovery(
                readEligibleIntent = {
                    val prefs = ServerPreferences(appContext)
                    val config = prefs.snapshot()
                    // Do not open/create the encrypted DB for an unconfigured server.
                    if (!config.configured || !config.baseUrl.startsWith("https://", ignoreCase = true)) false
                    else {
                        val session = prefs.syncSession(config)
                        val database = FinanceDatabase.get(appContext)
                        database.withTransaction {
                            if (prefs.syncSession() != session) false
                            else {
                                val pending = database.recoverPendingTransactionSyncIntent()
                                prefs.syncSession() == session && pending
                            }
                        }
                    }
                },
                requestSync = { enqueueNow(appContext) },
                onFailure = { operations.restoreWarnings(SyncSchedulingFlags(immediate = true)) },
            ).also { recovery = it }
        }
        recoveryScope.launch { actor.recover() }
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
