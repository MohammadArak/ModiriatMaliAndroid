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

object SyncScheduler {
    private val networkConstraint = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private val operations = SyncSchedulingCoordinator()
    internal val schedulingState = operations.state
    internal val schedulingRequesting get() = operations.requesting

    fun enqueueNow(context: Context) {
        operations.enqueueImmediate {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(networkConstraint).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("finance-sync-now", ExistingWorkPolicy.APPEND_OR_REPLACE, request).result
        }
    }

    fun schedulePeriodic(context: Context) {
        operations.enqueuePeriodic { submitPeriodic(context) }
    }

    internal fun retryScheduling(context: Context, requestImmediate: () -> Unit): Boolean =
        operations.requestRetry({ submitPeriodic(context) }, requestImmediate)

    private fun submitPeriodic(context: Context) =
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "finance-sync-periodic", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(networkConstraint).build()
        ).result
}
