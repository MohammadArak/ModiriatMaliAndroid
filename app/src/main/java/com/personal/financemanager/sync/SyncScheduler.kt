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

    private val immediateMonitor = SyncOperationMonitor()
    internal val schedulingState = immediateMonitor.state

    fun enqueueNow(context: Context) {
        immediateMonitor.enqueue {
            val request = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(networkConstraint).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("finance-sync-now", ExistingWorkPolicy.APPEND_OR_REPLACE, request).result
        }
    }

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(networkConstraint).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork("finance-sync-periodic", ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
