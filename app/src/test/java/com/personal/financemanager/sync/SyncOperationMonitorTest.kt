package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import androidx.concurrent.futures.CallbackToFutureAdapter
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.*

class SyncOperationMonitorTest {
    @Test(timeout = 5000) fun unresolvedOperationDoesNotBlockOrClaimSuccess() {
        val monitor = SyncOperationMonitor(); val future = ManualSchedulingFuture()
        monitor.enqueue { future }
        assertTrue(monitor.state.value.requesting); assertFalse(monitor.state.value.retryNeeded)
        future.succeed(); assertFalse(monitor.state.value.requesting); assertFalse(monitor.state.value.retryNeeded)
    }
    @Test fun deferredFailureIsObservedAfterEnqueueReturns() {
        val monitor = SyncOperationMonitor(); val future = ManualSchedulingFuture()
        monitor.enqueue { future }; future.fail()
        assertEquals(SyncSchedulingState(retryNeeded = true), monitor.state.value)
    }
    @Test fun retryDoesNotClearWarningUntilOperationActuallyCompletesSuccessfully() {
        val monitor = SyncOperationMonitor(); monitor.enqueue { throw IllegalStateException("synthetic") }
        val retry = ManualSchedulingFuture(); monitor.enqueue { retry }
        assertEquals(SyncSchedulingState(true, true), monitor.state.value)
        retry.succeed(); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun synchronousSubmissionFailureIsVisibleAndNotThrownAsFinancialFailure() {
        val monitor = SyncOperationMonitor(); monitor.enqueue { throw IllegalStateException("synthetic") }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun cancelledOperationIsRetryableAndCannotRemainBusyForever() {
        val monitor = SyncOperationMonitor(); val future = ManualSchedulingFuture()
        monitor.enqueue { future }; future.cancel(false)
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun synchronousCoroutineCancellationIsPropagatedWithRequestStateSettled() {
        val monitor = SyncOperationMonitor()
        try { monitor.enqueue { throw CancellationException("synthetic cancellation") }; fail("Expected cancellation") }
        catch (error: CancellationException) { assertEquals("synthetic cancellation", error.message) }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun oldSuccessCannotClearNewerFailure() {
        val monitor = SyncOperationMonitor(); val old = ManualSchedulingFuture(); val latest = ManualSchedulingFuture()
        monitor.enqueue { old }; monitor.enqueue { latest }; latest.fail(); old.succeed()
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun oldFailureCannotOverrideNewerSuccessfulScheduling() {
        val monitor = SyncOperationMonitor(); val old = ManualSchedulingFuture(); val latest = ManualSchedulingFuture()
        monitor.enqueue { old }; monitor.enqueue { latest }; latest.succeed(); old.fail()
        assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun fatalSubmissionErrorIsNotSwallowedAndDoesNotLeaveRequestBusy() {
        val monitor = SyncOperationMonitor()
        try { monitor.enqueue { throw AssertionError("synthetic fatal") }; fail("Expected fatal error") }
        catch (error: AssertionError) { assertEquals("synthetic fatal", error.message) }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test(timeout = 5000) fun concurrentOldCompletionsCannotAlterLatestFailedRequest() {
        val monitor = SyncOperationMonitor(); val futures = (1..16).map { ManualSchedulingFuture() }
        val pool = Executors.newFixedThreadPool(4)
        try {
            pool.invokeAll(futures.map { f -> Callable { monitor.enqueue { f } } }).forEach { it.get() }
            val latest = ManualSchedulingFuture(); monitor.enqueue { latest }; latest.fail()
            pool.invokeAll(futures.mapIndexed { i, f -> Callable { if (i % 2 == 0) f.succeed() else f.fail() } }).forEach { it.get() }
            assertEquals(SyncSchedulingState(true), monitor.state.value)
        } finally { pool.shutdownNow() }
    }
}

/** Public AndroidX adapter, completed explicitly with synthetic outcomes; no WorkManager internals. */
internal class ManualSchedulingFuture : ListenableFuture<Unit> {
    private lateinit var completer: CallbackToFutureAdapter.Completer<Unit>
    private val future = CallbackToFutureAdapter.getFuture<Unit> { completer = it; "synthetic scheduling operation" }
    fun succeed() { completer.set(Unit) }
    fun fail() { completer.setException(IllegalStateException("synthetic operation failure")) }
    override fun addListener(listener: Runnable, executor: Executor) {
        future.addListener(listener, executor)
    }
    override fun cancel(mayInterruptIfRunning: Boolean) = future.cancel(mayInterruptIfRunning)
    override fun isCancelled() = future.isCancelled
    override fun isDone() = future.isDone
    override fun get(): Unit = future.get()
    override fun get(timeout: Long, unit: TimeUnit): Unit = future.get(timeout, unit)
}
