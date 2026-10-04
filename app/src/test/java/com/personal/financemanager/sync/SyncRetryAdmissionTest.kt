package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicInteger

class SyncRetryAdmissionTest {
    private fun parallel16(action: () -> Boolean): List<Boolean> {
        val pool = Executors.newFixedThreadPool(16)
        val ready = CountDownLatch(16); val start = CountDownLatch(1)
        try {
            val results = (1..16).map { pool.submit(Callable {
                ready.countDown(); check(start.await(2, TimeUnit.SECONDS)); action()
            }) }
            assertTrue(ready.await(2, TimeUnit.SECONDS)); start.countDown()
            return results.map { it.get(2, TimeUnit.SECONDS) }
        } finally { start.countDown(); pool.shutdownNow() }
    }
    @Test(timeout = 5000) fun concurrentPeriodicRetriesSubmitExactlyOneOperation() {
        val monitor = SyncOperationMonitor(); monitor.enqueue { throw IllegalStateException("synthetic") }
        val calls = AtomicInteger(); val pending = ManualSchedulingFuture()
        val results = parallel16 { monitor.retryIfNeeded { calls.incrementAndGet(); pending } }
        assertEquals(1, results.count { it }); assertEquals(1, calls.get())
        assertEquals(SyncSchedulingState(true, true), monitor.state.value)
        pending.succeed(); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun healthyMonitorRejectsRetryWithoutSubmitting() {
        val monitor = SyncOperationMonitor()
        assertFalse(monitor.retryIfNeeded { fail("Unexpected submit"); ManualSchedulingFuture() })
        assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun cancellationDuringPeriodicRetrySettlesReservationAndCanRetryAgain() {
        val monitor = SyncOperationMonitor(); monitor.enqueue { throw IllegalStateException("synthetic") }
        try { monitor.retryIfNeeded { throw CancellationException("synthetic") }; fail("Expected cancellation") }
        catch (_: CancellationException) { }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
        val next = ManualSchedulingFuture(); assertTrue(monitor.retryIfNeeded { next }); next.succeed()
        assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test(timeout = 5000) fun concurrentManualCallersSubmitOneImmediateAndOneFailedPeriodicRetry() = runBlocking {
        val c = SyncSchedulingCoordinator(); c.enqueuePeriodic { throw IllegalStateException("synthetic") }
        val now = ManualSchedulingFuture(); val later = ManualSchedulingFuture()
        val immediateCalls = AtomicInteger(); val periodicCalls = AtomicInteger()
        val results = parallel16 { c.requestRetry({ periodicCalls.incrementAndGet(); later }) {
            immediateCalls.incrementAndGet(); c.enqueueImmediate { now }
        } }
        assertEquals(1, results.count { it }); assertEquals(1, immediateCalls.get()); assertEquals(1, periodicCalls.get())
        assertEquals(SyncSchedulingState(true, true), c.state.first())
        now.succeed(); assertTrue(c.requesting); later.succeed(); assertFalse(c.requesting)
    }
    @Test fun reservedGapIsBusyAndRejectsReentrantRetryBeforeEnqueue() = runBlocking {
        val c = SyncSchedulingCoordinator(); val now = ManualSchedulingFuture()
        assertTrue(c.requestRetry({ fail("Healthy periodic submit"); ManualSchedulingFuture() }) {
            assertTrue(c.requesting); assertEquals(SyncSchedulingState(false, true), runBlocking { c.state.first() })
            assertFalse(c.requestRetry({ fail("Reentrant periodic"); ManualSchedulingFuture() }) { fail("Reentrant immediate") })
            c.enqueueImmediate { now }
        })
        assertTrue(c.requesting); now.succeed(); assertFalse(c.requesting)
    }
    @Test fun pendingImmediateProducerBlocksManualRetry() {
        val c = SyncSchedulingCoordinator(); val now = ManualSchedulingFuture(); c.enqueueImmediate { now }
        assertFalse(c.requestRetry({ fail("Unexpected periodic"); ManualSchedulingFuture() }) { fail("Unexpected immediate") })
        now.succeed(); assertTrue(c.requestRetry({ fail("Healthy periodic"); ManualSchedulingFuture() }) { })
        assertFalse(c.requesting)
    }
    @Test fun pendingPeriodicProducerBlocksManualRetry() {
        val c = SyncSchedulingCoordinator(); val later = ManualSchedulingFuture(); c.enqueuePeriodic { later }
        assertFalse(c.requestRetry({ fail("Unexpected periodic"); ManualSchedulingFuture() }) { fail("Unexpected immediate") })
        later.succeed(); assertFalse(c.requesting)
    }
    @Test fun cancellationInImmediateCallbackPropagatesAndReleasesManualAdmission() {
        val c = SyncSchedulingCoordinator()
        try { c.requestRetry({ ManualSchedulingFuture() }) { throw CancellationException("synthetic") }; fail("Expected cancellation") }
        catch (_: CancellationException) { }
        assertFalse(c.requesting); assertTrue(c.requestRetry({ ManualSchedulingFuture() }) { })
    }
    @Test fun fatalImmediateCallbackIsNotMaskedAndReleasesManualAdmission() {
        val c = SyncSchedulingCoordinator()
        try { c.requestRetry({ ManualSchedulingFuture() }) { throw AssertionError("synthetic") }; fail("Expected fatal error") }
        catch (error: AssertionError) { assertEquals("synthetic", error.message) }
        assertFalse(c.requesting); assertTrue(c.requestRetry({ ManualSchedulingFuture() }) { })
    }
    @Test fun financialProducerEnqueuesRemainIndependentDuringManualRetry() = runBlocking {
        val c = SyncSchedulingCoordinator(); val first = ManualSchedulingFuture(); val second = ManualSchedulingFuture(); val latest = ManualSchedulingFuture()
        assertTrue(c.requestRetry({ ManualSchedulingFuture() }) {
            c.enqueueImmediate { first }; c.enqueueImmediate { second }; c.enqueueImmediate { latest }
        })
        latest.fail(); first.succeed(); second.succeed()
        assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
    }
    @Test fun completingImmediateRetryCannotClearPendingPeriodicFailure() = runBlocking {
        val c = SyncSchedulingCoordinator(); c.enqueuePeriodic { throw IllegalStateException("synthetic") }
        val later = ManualSchedulingFuture(); val now = ManualSchedulingFuture()
        assertTrue(c.requestRetry({ later }) { c.enqueueImmediate { now } }); now.succeed()
        assertEquals(SyncSchedulingState(true, true), c.state.first())
        assertFalse(c.requestRetry({ ManualSchedulingFuture() }) { fail("Periodic still pending") })
        later.fail(); assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
    }
    @Test fun fatalPeriodicRetryIsPropagatedBeforeImmediateAndAdmissionIsReleased() = runBlocking {
        val c = SyncSchedulingCoordinator(); c.enqueuePeriodic { throw IllegalStateException("synthetic") }
        try { c.requestRetry({ throw AssertionError("synthetic") }) { fail("Unexpected immediate") }; fail("Expected fatal error") }
        catch (error: AssertionError) { assertEquals("synthetic", error.message) }
        assertEquals(SyncSchedulingState(true), c.state.first()); assertFalse(c.requesting)
    }
}
