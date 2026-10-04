package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.combine

/** Independent enqueue outcomes: success in one channel cannot hide failure in the other. */
internal class SyncSchedulingCoordinator {
    private val immediate = SyncOperationMonitor()
    private val periodic = SyncOperationMonitor()
    val state = combine(immediate.state, periodic.state) { now, later ->
        SyncSchedulingState(now.retryNeeded || later.retryNeeded, now.requesting || later.requesting)
    }
    val requesting get() = immediate.state.value.requesting || periodic.state.value.requesting
    fun enqueueImmediate(submit: () -> ListenableFuture<*>) = immediate.enqueue(submit)
    fun enqueuePeriodic(submit: () -> ListenableFuture<*>) = periodic.enqueue(submit)
    fun retryPeriodicIfNeeded(submit: () -> ListenableFuture<*>): Boolean {
        val current = periodic.state.value
        if (!current.retryNeeded || current.requesting) return false
        periodic.enqueue(submit)
        return true
    }
}
