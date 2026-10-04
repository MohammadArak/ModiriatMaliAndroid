package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SyncSchedulingDeadlineTest {
    @Test fun timeoutReleasesBusyAndPreservesOperationForExplicitRetry() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val original = ManualSchedulingFuture()
        monitor.enqueue { original }; assertEquals(SyncSchedulingState(false, true), monitor.state.value)
        timer.fire(0); assertEquals(SyncSchedulingState(true), monitor.state.value)
        assertFalse(original.isCancelled); assertFalse(original.isDone)
        val retry = ManualSchedulingFuture(); assertTrue(monitor.retryIfNeeded { retry })
        assertEquals(SyncSchedulingState(true, true), monitor.state.value)
        retry.succeed(); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun lateSuccessAfterExpiryCannotHideUncertainOutcome() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val original = ManualSchedulingFuture()
        monitor.enqueue { original }; timer.fire(0); original.succeed()
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun lateFailureAfterSuccessfulRetryCannotRestoreWarning() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val original = ManualSchedulingFuture()
        monitor.enqueue { original }; timer.fire(0)
        val retry = ManualSchedulingFuture(); assertTrue(monitor.retryIfNeeded { retry }); retry.succeed(); original.fail()
        assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun expiredOldCallbackCannotReleaseNewerPendingRequest() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val old = ManualSchedulingFuture(); val newer = ManualSchedulingFuture()
        monitor.enqueue { old }; timer.fire(0); monitor.enqueue { newer }
        old.succeed(); timer.fire(0)
        assertEquals(SyncSchedulingState(true, true), monitor.state.value); assertFalse(newer.isCancelled)
        newer.succeed(); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun olderTimeoutCannotOverrideNewerSuccessfulProducer() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val old = ManualSchedulingFuture(); val newer = ManualSchedulingFuture()
        monitor.enqueue { old }; monitor.enqueue { newer }; newer.succeed(); timer.fire(0)
        assertEquals(SyncSchedulingState(), monitor.state.value); assertFalse(old.isCancelled)
    }
    @Test fun successCancelsDeadlineAndStaleTimerCallbackIsHarmless() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val future = ManualSchedulingFuture()
        monitor.enqueue { future }; future.succeed(); assertEquals(1, timer.cancelled[0])
        timer.fire(0); timer.fire(0); assertEquals(SyncSchedulingState(), monitor.state.value)
        assertEquals(1, timer.cancelled[0])
    }
    @Test fun failedOperationCancelsDeadlineWithoutClearingWarning() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val future = ManualSchedulingFuture()
        monitor.enqueue { future }; future.fail(); assertEquals(1, timer.cancelled[0]); timer.fire(0)
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun alreadyCompletedOperationDoesNotAllocateDeadline() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val future = ManualSchedulingFuture()
        future.succeed(); monitor.enqueue { future }
        assertEquals(0, timer.callbacks.size); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun synchronousSubmissionFailureDoesNotAllocateDeadline() {
        val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer)
        monitor.enqueue { throw IllegalStateException("synthetic submit") }
        assertEquals(0, timer.callbacks.size); assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun deadlineRegistrationFailureIsVisibleWithoutCancellingOperation() {
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { throw IllegalStateException("synthetic timer") })
        val future = ManualSchedulingFuture(); monitor.enqueue { future }
        assertEquals(SyncSchedulingState(true), monitor.state.value); assertFalse(future.isCancelled)
        future.succeed(); assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun immediatelyFiredDeadlineCancelsItsHandleExactlyOnce() {
        var cancelled = 0
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { expire -> expire(); { cancelled++; Unit } })
        val future = ManualSchedulingFuture(); monitor.enqueue { future }
        assertEquals(1, cancelled); assertEquals(SyncSchedulingState(true), monitor.state.value)
        assertFalse(future.isCancelled); future.succeed(); assertEquals(1, cancelled)
    }
    @Test fun completionDuringDeadlineRegistrationCancelsReturnedHandle() {
        val future = ManualSchedulingFuture(); var cancelled = 0
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { future.succeed(); { cancelled++; Unit } })
        monitor.enqueue { future }
        assertEquals(1, cancelled); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test(timeout = 5000) fun concurrentCompletionAndTimeoutAlwaysSettleWithoutCancellingFinancialWork() {
        val pool = Executors.newFixedThreadPool(2)
        try {
            repeat(16) {
                val timer = ManualDeadline(); val monitor = SyncOperationMonitor(timer); val future = ManualSchedulingFuture()
                monitor.enqueue { future }
                pool.invokeAll(listOf(Callable { timer.fire(0) }, Callable { future.succeed() })).forEach { it.get(2, TimeUnit.SECONDS) }
                assertFalse(monitor.state.value.requesting); assertFalse(future.isCancelled)
                val settled = monitor.state.value; timer.fire(0); assertEquals(settled, monitor.state.value)
                assertEquals(1, timer.cancelled[0])
            }
        } finally { pool.shutdownNow() }
    }
    @Test fun immediateExpiryAllowsOneSharedRetryAndLeavesHealthyPeriodicAlone() = runBlocking {
        val timer = ManualDeadline(); val coordinator = SyncSchedulingCoordinator(timer); val original = ManualSchedulingFuture()
        coordinator.enqueueImmediate { original }; timer.fire(0)
        var immediateCalls = 0; val retry = ManualSchedulingFuture()
        assertTrue(coordinator.requestRetry({ fail("Healthy periodic must not submit"); ManualSchedulingFuture() }) {
            immediateCalls++; coordinator.enqueueImmediate { retry }
        })
        assertFalse(coordinator.requestRetry({ ManualSchedulingFuture() }) { immediateCalls++ })
        assertEquals(1, immediateCalls); assertEquals(SyncSchedulingState(true, true), coordinator.state.first())
        original.succeed(); assertTrue(coordinator.requesting); retry.succeed()
        assertEquals(SyncSchedulingState(), coordinator.state.first())
    }
    @Test fun periodicExpiryIsNotHiddenByImmediateSuccessAndIsRepairedExplicitly() = runBlocking {
        val timer = ManualDeadline(); val coordinator = SyncSchedulingCoordinator(timer)
        val original = ManualSchedulingFuture(); coordinator.enqueuePeriodic { original }; timer.fire(0)
        val now = ManualSchedulingFuture(); coordinator.enqueueImmediate { now }; now.succeed()
        assertEquals(SyncSchedulingState(true), coordinator.state.first())
        val repaired = ManualSchedulingFuture(); val retriedNow = ManualSchedulingFuture()
        assertTrue(coordinator.requestRetry({ repaired }) { coordinator.enqueueImmediate { retriedNow } })
        retriedNow.succeed(); original.succeed(); assertEquals(SyncSchedulingState(true, true), coordinator.state.first())
        repaired.succeed(); assertEquals(SyncSchedulingState(), coordinator.state.first())
    }
    @Test fun bothChannelTimeoutsKeepOtherBusyUntilItsOwnExpiryThenPermitRepair() = runBlocking {
        val timer = ManualDeadline(); val coordinator = SyncSchedulingCoordinator(timer)
        val now = ManualSchedulingFuture(); val later = ManualSchedulingFuture()
        coordinator.enqueueImmediate { now }; coordinator.enqueuePeriodic { later }; timer.fire(0)
        assertEquals(SyncSchedulingState(true, true), coordinator.state.first())
        assertFalse(coordinator.requestRetry({ ManualSchedulingFuture() }) { fail("Still busy") })
        timer.fire(1); assertEquals(SyncSchedulingState(true), coordinator.state.first())
        val newNow = ManualSchedulingFuture(); val newLater = ManualSchedulingFuture()
        assertTrue(coordinator.requestRetry({ newLater }) { coordinator.enqueueImmediate { newNow } })
        now.succeed(); later.succeed(); assertEquals(SyncSchedulingState(true, true), coordinator.state.first())
        newLater.succeed(); newNow.succeed(); assertEquals(SyncSchedulingState(), coordinator.state.first())
    }
    @Test fun cancellationDuringDeadlineRegistrationPropagatesWithBusyReleased() {
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { throw CancellationException("synthetic timer cancellation") })
        val future = ManualSchedulingFuture()
        try { monitor.enqueue { future }; fail("Expected cancellation") } catch (_: CancellationException) { }
        assertEquals(SyncSchedulingState(true), monitor.state.value); assertFalse(future.isCancelled)
    }
    @Test fun fatalDeadlineRegistrationErrorPropagatesWithBusyReleased() {
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { throw AssertionError("synthetic fatal timer") })
        val future = ManualSchedulingFuture()
        try { monitor.enqueue { future }; fail("Expected fatal error") }
        catch (error: AssertionError) { assertEquals("synthetic fatal timer", error.message) }
        assertEquals(SyncSchedulingState(true), monitor.state.value); assertFalse(future.isCancelled)
    }

    private class ManualDeadline : SyncSchedulingDeadline {
        val callbacks = mutableListOf<() -> Unit>()
        val cancelled = mutableListOf<Int>()
        override fun schedule(onTimeout: () -> Unit): () -> Unit {
            val index = callbacks.size; callbacks.add(onTimeout); cancelled.add(0)
            return { cancelled[index]++; Unit }
        }
        // Deliberately permits a stale cancelled callback to simulate a timer already dispatched.
        fun fire(index: Int) = callbacks[index]()
    }
}
