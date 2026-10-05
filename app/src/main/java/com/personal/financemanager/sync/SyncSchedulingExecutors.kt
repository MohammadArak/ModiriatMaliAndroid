package com.personal.financemanager.sync

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Bounded pools use AbortPolicy, never CallerRunsPolicy: a saturated queue cannot block UI. */
internal object SyncSchedulingExecutors {
    val submissions by lazy { bounded("finance-enqueue-submit", 4) }
    val callbacks by lazy { bounded("finance-enqueue-callback", 2) }
    val checkpointIo by lazy { bounded("finance-enqueue-checkpoint", 1) }

    internal fun bounded(name: String, threads: Int): ExecutorService = ThreadPoolExecutor(
        threads, threads, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue<Runnable>(32),
        { task -> Thread(task, name).apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy()
    )
}

