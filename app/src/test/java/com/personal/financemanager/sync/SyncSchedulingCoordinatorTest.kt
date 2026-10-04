package com.personal.financemanager.sync

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SyncSchedulingCoordinatorTest {
    @Test fun immediateSuccessCannotHidePeriodicStartupFailure() = runBlocking {
        val c = SyncSchedulingCoordinator(); val periodic = ManualSchedulingFuture(); val now = ManualSchedulingFuture()
        c.enqueuePeriodic { periodic }; periodic.fail(); c.enqueueImmediate { now }; now.succeed()
        assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
    }
    @Test fun periodicSuccessCannotHideImmediateFailure() = runBlocking {
        val c = SyncSchedulingCoordinator(); val now = ManualSchedulingFuture(); val periodic = ManualSchedulingFuture()
        c.enqueueImmediate { now }; now.fail(); c.enqueuePeriodic { periodic }; periodic.succeed()
        assertEquals(SyncSchedulingState(true), c.state.first())
    }
    @Test fun pendingPeriodicRetryKeepsWarningAndSkipsAnotherRetry() = runBlocking {
        val c = SyncSchedulingCoordinator(); c.enqueuePeriodic { throw IllegalStateException("synthetic") }
        var calls = 0; val retry = ManualSchedulingFuture()
        assertTrue(c.retryPeriodicIfNeeded { calls++; retry }); assertEquals(SyncSchedulingState(true, true), c.state.first())
        assertFalse(c.retryPeriodicIfNeeded { calls++; ManualSchedulingFuture() }); assertEquals(1, calls)
        retry.succeed(); assertEquals(SyncSchedulingState(), c.state.first()); assertFalse(c.requesting)
    }
    @Test fun healthyPeriodicSchedulingIsNotRepeatedByManualRetry() = runBlocking {
        val c = SyncSchedulingCoordinator(); val periodic = ManualSchedulingFuture()
        assertFalse(c.retryPeriodicIfNeeded { fail("Unexpected periodic submit"); periodic })
        c.enqueuePeriodic { periodic }; periodic.succeed()
        assertFalse(c.retryPeriodicIfNeeded { fail("Unexpected periodic submit"); periodic })
        assertEquals(SyncSchedulingState(), c.state.first())
    }
    @Test fun failedPeriodicRetryReenablesAnotherAttempt() = runBlocking {
        val c = SyncSchedulingCoordinator(); c.enqueuePeriodic { throw IllegalStateException("synthetic") }
        val retry = ManualSchedulingFuture(); assertTrue(c.retryPeriodicIfNeeded { retry }); retry.fail()
        assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
        val next = ManualSchedulingFuture(); assertTrue(c.retryPeriodicIfNeeded { next }); next.succeed()
        assertEquals(SyncSchedulingState(), c.state.first())
    }
    @Test fun cancelledPeriodicOperationIsVisibleAndRetryable() = runBlocking {
        val c = SyncSchedulingCoordinator(); val periodic = ManualSchedulingFuture()
        c.enqueuePeriodic { periodic }; periodic.cancel(false)
        assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
    }
    @Test fun oldPeriodicSuccessCannotClearNewPeriodicFailureOrImmediateBusy() = runBlocking {
        val c = SyncSchedulingCoordinator(); val old = ManualSchedulingFuture(); val latest = ManualSchedulingFuture(); val now = ManualSchedulingFuture()
        c.enqueuePeriodic { old }; c.enqueuePeriodic { latest }; c.enqueueImmediate { now }
        latest.fail(); old.succeed(); assertEquals(SyncSchedulingState(true, true), c.state.first()); assertTrue(c.requesting)
        now.succeed(); assertEquals(SyncSchedulingState(true), c.state.first())
    }
    @Test fun bothChannelsMustSucceedBeforeWarningAndBusyDisappear() = runBlocking {
        val c = SyncSchedulingCoordinator()
        c.enqueuePeriodic { throw IllegalStateException("synthetic") }; c.enqueueImmediate { throw IllegalStateException("synthetic") }
        val periodic = ManualSchedulingFuture(); val now = ManualSchedulingFuture()
        c.retryPeriodicIfNeeded { periodic }; c.enqueueImmediate { now }
        now.succeed(); assertEquals(SyncSchedulingState(true, true), c.state.first())
        periodic.succeed(); assertEquals(SyncSchedulingState(), c.state.first()); assertFalse(c.requesting)
    }
}
