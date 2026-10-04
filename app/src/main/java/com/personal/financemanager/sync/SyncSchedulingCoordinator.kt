package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow

/** Independent enqueue outcomes: success in one channel cannot hide failure in the other. */
internal class SyncSchedulingCoordinator(
    deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    onImmediateCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
    onPeriodicCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
) {
    private val immediate = SyncOperationMonitor(deadline, onImmediateCheckpoint)
    private val periodic = SyncOperationMonitor(deadline, onPeriodicCheckpoint)
    private val retryLock = Any()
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

    /** One manual retry across all callers, including the gap before enqueue starts. */
    fun requestRetry(submitPeriodic: () -> ListenableFuture<*>, requestImmediate: () -> Unit): Boolean {
        synchronized(retryLock) {
            if (requesting) return false
            retryAdmission.value = true
        }
        try {
            retryPeriodicIfNeeded(submitPeriodic)
            requestImmediate()
            return true
        } finally {
            synchronized(retryLock) { retryAdmission.value = false }
        }
    }
}
