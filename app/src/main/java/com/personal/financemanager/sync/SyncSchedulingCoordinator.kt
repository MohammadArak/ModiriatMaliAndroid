package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

/** Independent outcomes: a healthy channel cannot hide uncertainty in the other. */
internal class SyncSchedulingCoordinator(
    deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    onImmediateCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
    onPeriodicCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
    submissionExecutor: Executor = SyncSchedulingExecutors.submissions,
    checkpointExecutor: Executor = SyncSchedulingExecutors.callbacks,
) {
    private val immediate = SyncOperationMonitor(deadline, onImmediateCheckpoint, submissionExecutor, checkpointExecutor)
    private val periodic = SyncOperationMonitor(deadline, onPeriodicCheckpoint, submissionExecutor, checkpointExecutor)
    private val retryLock = Any()
    private var retryTicket: Any? = null
    private val retryAdmission = MutableStateFlow(false)
    val state = combine(immediate.state, periodic.state, retryAdmission) { now, later, admitted ->
        SyncSchedulingState(now.retryNeeded || later.retryNeeded, admitted || now.requesting || later.requesting)
    }
    fun restoreWarnings(flags: SyncSchedulingFlags) {
        immediate.restoreRetryNeeded(flags.immediate); periodic.restoreRetryNeeded(flags.periodic)
    }
    val requesting get() = retryAdmission.value || immediate.state.value.requesting || periodic.state.value.requesting
    fun enqueueImmediate(submit: () -> ListenableFuture<*>) = immediate.enqueue(submit)
    fun enqueuePeriodic(submit: () -> ListenableFuture<*>) = periodic.enqueue(submit)
    fun retryPeriodicIfNeeded(submit: () -> ListenableFuture<*>): Boolean = periodic.retryIfNeeded(submit)

    /** Admit one retry; the monitor budget also covers the gap/blocking owner callback. */
    fun requestRetry(submitPeriodic: () -> ListenableFuture<*>, requestImmediate: () -> Unit): Boolean {
        val ticket = synchronized(retryLock) {
            if (requesting) return false
            Any().also { retryTicket = it; retryAdmission.value = true }
        }
        try {
            immediate.enqueueGuarded({ releaseRetry(ticket) }) { isActive ->
                retryPeriodicIfNeeded(submitPeriodic)
                if (isActive()) requestImmediate()
                completed
            }
            return true
        } catch (error: Throwable) {
            releaseRetry(ticket)
            throw error
        }
    }

    private fun releaseRetry(ticket: Any) = synchronized(retryLock) {
        if (retryTicket === ticket) { retryTicket = null; retryAdmission.value = false }
    }

    private companion object {
        val completed = object : ListenableFuture<Unit> {
            override fun addListener(listener: Runnable, executor: Executor) = executor.execute(listener)
            override fun cancel(mayInterruptIfRunning: Boolean) = false
            override fun isCancelled() = false
            override fun isDone() = true
            override fun get() = Unit
            override fun get(timeout: Long, unit: TimeUnit) = Unit
        }
    }
}

