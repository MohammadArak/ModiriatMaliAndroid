package com.personal.financemanager.sync

import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Observation budget for enqueue acknowledgement or checkpoint IO, not worker/network work. */
internal fun interface SyncSchedulingDeadline {
    fun schedule(onTimeout: () -> Unit): () -> Unit
}

internal object SyncSchedulingDeadlines : SyncSchedulingDeadline {
    private val executor by lazy {
        ScheduledThreadPoolExecutor(1) { task ->
            Thread(task, "finance-enqueue-deadline").apply { isDaemon = true }
        }.apply { removeOnCancelPolicy = true }
    }

    override fun schedule(onTimeout: () -> Unit): () -> Unit {
        val pending = executor.schedule({ onTimeout() }, 60, TimeUnit.SECONDS)
        return { pending.cancel(false); Unit }
    }
}
