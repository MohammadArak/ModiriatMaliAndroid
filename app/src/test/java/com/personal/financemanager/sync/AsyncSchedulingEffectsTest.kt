package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicInteger

/** Real bounded pools and latch-controlled stalls; synthetic futures, no sleeps or Android IO. */
class AsyncSchedulingEffectsTest {
    private val pools = mutableListOf<ExecutorService>()
    private fun pool(name: String, threads: Int = 2) = SyncSchedulingExecutors.bounded("synthetic-" + name, threads).also { pools.add(it) }
    private val direct = Executor { it.run() }
    private fun done() = ManualSchedulingFuture().also { it.succeed() }
    private fun wait(latch: CountDownLatch) { assertTrue("Controlled task did not reach its checkpoint", latch.await(2, TimeUnit.SECONDS)) }
    private fun idle(monitor: SyncOperationMonitor) = runBlocking { withTimeout(2000) { monitor.state.first { !it.requesting } } }
    private fun idle(coordinator: SyncSchedulingCoordinator) = runBlocking { withTimeout(2000) { coordinator.state.first { !it.requesting } } }
    @After fun cleanup() { pools.forEach { it.shutdownNow() }; pools.forEach { assertTrue(it.awaitTermination(2, TimeUnit.SECONDS)) } }

    @Test(timeout = 8000) fun productionDefaultsDispatchSubmissionOffTheCallingThread() {
        val caller = Thread.currentThread(); val ran = CountDownLatch(1); var actual: Thread? = null
        val monitor = SyncOperationMonitor(Timer())
        monitor.enqueue { actual = Thread.currentThread(); ran.countDown(); done() }
        wait(ran); idle(monitor); assertNotSame(caller, actual)
    }
    @Test fun queuedAdmissionReturnsBeforeSubmissionAndCheckpointCallbacks() {
        val queue = Queue(); val checkpoints = Queue(); val timer = Timer(); var calls = 0
        val points = mutableListOf<SyncSchedulingCheckpoint>()
        val monitor = SyncOperationMonitor(timer, { points.add(it) }, queue, checkpoints)
        monitor.enqueue { calls++; done() }
        assertEquals(0, calls); assertTrue(points.isEmpty()); assertEquals(1, timer.callbacks.size)
        assertEquals(SyncSchedulingState(false, true), monitor.state.value)
        checkpoints.drain(); assertTrue(points.single().uncertain); queue.drain(); checkpoints.drain()
        assertEquals(1, calls); assertFalse(points.last().uncertain); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun expiredQueuedSubmissionNeverStartsFinancialScheduling() {
        val queue = Queue(); val timer = Timer(); var calls = 0
        val monitor = SyncOperationMonitor(timer, {}, queue, direct)
        monitor.enqueue { calls++; done() }; timer.fire(0); queue.drain()
        assertEquals(0, calls); assertEquals(SyncSchedulingState(true), monitor.state.value); assertEquals(1, timer.cancelled[0].get())
    }
    @Test(timeout = 8000) fun blockingSubmitDoesNotBlockAdmissionOrDeadline() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val monitor = SyncOperationMonitor(timer, {}, pool("submit"), direct)
        try {
            monitor.enqueue { entered.countDown(); release.await(); done() }; wait(entered)
            timer.fire(0); assertEquals(SyncSchedulingState(true), monitor.state.value)
            assertTrue(monitor.retryIfNeeded { done() }); idle(monitor)
            assertEquals(SyncSchedulingState(), monitor.state.value)
        } finally { release.countDown() }
    }
    @Test(timeout = 8000) fun lateSubmitReturnDoesNotAttachListenerOrClearTimeout() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1); val returned = CountDownLatch(1)
        val future = TrackingFuture(done()); val monitor = SyncOperationMonitor(timer, {}, pool("late-submit", 1), direct)
        try {
            monitor.enqueue { entered.countDown(); release.await(); future.also { returned.countDown() } }; wait(entered)
            timer.fire(0); release.countDown(); wait(returned)
            assertEquals(SyncSchedulingState(true), monitor.state.value); assertFalse(future.isCancelled)
            // Synchronize behind the worker, rather than racing the return-to-listener boundary.
            val executor = pools.last(); executor.submit {}.get(2, TimeUnit.SECONDS)
            assertEquals(0, future.listeners.get())
        } finally { release.countDown() }
    }
    @Test(timeout = 8000) fun blockingListenerRegistrationIsCoveredByTheDeadline() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val future = TrackingFuture(ManualSchedulingFuture(), { entered.countDown(); release.await() })
        val monitor = SyncOperationMonitor(timer, {}, pool("listener"), direct)
        try {
            monitor.enqueue { future }; wait(entered); timer.fire(0)
            assertEquals(SyncSchedulingState(true), monitor.state.value); assertFalse(future.isCancelled)
        } finally { release.countDown() }
    }
    @Test(timeout = 8000) fun lateListenerAfterSuccessfulRetryCannotRestoreAnOldWarning() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1); val original = ManualSchedulingFuture()
        val future = TrackingFuture(original, { entered.countDown(); release.await() })
        val monitor = SyncOperationMonitor(timer, {}, pool("late-listener"), direct)
        try {
            monitor.enqueue { future }; wait(entered); timer.fire(0)
            assertTrue(monitor.retryIfNeeded { done() }); idle(monitor)
            release.countDown(); original.fail(); timer.fire(0)
            assertEquals(SyncSchedulingState(), monitor.state.value); assertFalse(future.isCancelled)
        } finally { release.countDown() }
    }
    @Test fun prematureListenerUsesTimedGetAndDoesNotWaitForAnUnfinishedFuture() {
        var timedReads = 0
        val future = object : ListenableFuture<Unit> {
            override fun addListener(listener: Runnable, executor: Executor) = executor.execute(listener)
            override fun cancel(mayInterruptIfRunning: Boolean) = false
            override fun isCancelled() = false
            override fun isDone() = false
            override fun get(): Unit = throw AssertionError("Untimed get must never be called")
            override fun get(timeout: Long, unit: TimeUnit): Unit {
                assertEquals(0L, timeout); assertEquals(TimeUnit.MILLISECONDS, unit); timedReads++; throw TimeoutException()
            }
        }
        val monitor = SyncOperationMonitor(Timer(), {}, direct, direct)
        monitor.enqueue { future }; assertEquals(1, timedReads); assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test(timeout = 8000) fun blockedCheckpointDoesNotBlockCallerOrNewerSuccessfulOutcome() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val oldAcknowledged = CountDownLatch(1); val newAcknowledged = CountDownLatch(1)
        val owner = pool("checkpoint-callback"); val dispatched = AtomicInteger()
        val callbacks = Executor { task ->
            val index = dispatched.incrementAndGet()
            owner.execute {
                try { task.run() } finally {
                    if (index == 1) oldAcknowledged.countDown() else newAcknowledged.countDown()
                }
            }
        }
        val monitor = SyncOperationMonitor(timer, { point ->
            if (point.version == 1L) {
                entered.countDown(); release.await(); throw IllegalStateException("synthetic old callback")
            }
        }, pool("checkpoint-submit"), callbacks)
        try {
            monitor.enqueue { done() }; wait(entered); idle(monitor); wait(newAcknowledged)
            release.countDown(); wait(oldAcknowledged)
            assertEquals(SyncSchedulingState(), monitor.state.value)
        } finally { release.countDown() }
    }
    @Test(timeout = 8000) fun timeoutStateSettlesWhileCheckpointCallbackIsStillBlocked() {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val monitor = SyncOperationMonitor(timer, { entered.countDown(); release.await() }, pool("timeout-submit"), pool("timeout-checkpoint", 1))
        try {
            monitor.enqueue { ManualSchedulingFuture() }; wait(entered); timer.fire(0)
            assertEquals(SyncSchedulingState(true), monitor.state.value)
        } finally { release.countDown() }
    }
    @Test fun rejectedCheckpointDispatchRetainsWarningAfterSuccessfulOperation() {
        val monitor = SyncOperationMonitor(Timer(), {}, direct, Executor { throw RejectedExecutionException("synthetic checkpoint saturation") })
        monitor.enqueue { done() }; assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun repairedCheckpointWritesTheHealthyOutcomeAfterClearingStorageWarning() {
        val points = mutableListOf<SyncSchedulingCheckpoint>(); var reject = true
        val monitor = SyncOperationMonitor(Timer(), {
            if (reject) { reject = false; throw IllegalStateException("synthetic first checkpoint") }
            points.add(it)
        }, direct, direct)
        monitor.enqueue { done() }
        assertEquals(SyncSchedulingState(), monitor.state.value)
        assertFalse(points.last().uncertain); assertTrue(points.last().version > points.first().version)
    }
    @Test fun checkpointRepairCannotHideARealOperationFailure() {
        var reject = true
        val monitor = SyncOperationMonitor(Timer(), { if (reject) { reject = false; throw IllegalStateException("synthetic") } }, direct, direct)
        monitor.enqueue { throw IllegalStateException("synthetic submit") }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun rejectedSubmissionReleasesBusyAndNeverInvokesTheFinancialCallback() {
        val timer = Timer(); var calls = 0
        val monitor = SyncOperationMonitor(timer, {}, Executor { throw RejectedExecutionException("synthetic submit saturation") }, direct)
        monitor.enqueue { calls++; done() }
        assertEquals(0, calls); assertEquals(SyncSchedulingState(true), monitor.state.value); assertEquals(1, timer.cancelled[0].get())
    }
    @Test(timeout = 8000) fun saturatedProductionPoolNeverRunsTheSubmissionOnTheCaller() {
        val executor = pool("bounded", 1) as ThreadPoolExecutor
        val entered = CountDownLatch(1); val release = CountDownLatch(1); var calls = 0
        try {
            executor.execute { entered.countDown(); release.await() }; wait(entered)
            repeat(32) { executor.execute {} }
            val monitor = SyncOperationMonitor(Timer(), {}, executor, direct)
            monitor.enqueue { calls++; done() }
            assertEquals(0, calls); assertEquals(1, executor.maximumPoolSize); assertEquals(32, executor.queue.size)
            assertEquals(SyncSchedulingState(true), monitor.state.value)
        } finally { release.countDown() }
    }
    @Test(timeout = 8000) fun saturatedCheckpointPoolCannotBlockAHealthyWorkManagerSubmission() {
        val callbacks = pool("bounded-checkpoint", 1) as ThreadPoolExecutor
        val entered = CountDownLatch(1); val release = CountDownLatch(1); var calls = 0
        try {
            callbacks.execute { entered.countDown(); release.await() }; wait(entered)
            repeat(32) { callbacks.execute {} }
            val monitor = SyncOperationMonitor(Timer(), {}, direct, callbacks)
            monitor.enqueue { calls++; done() }
            assertEquals(1, calls); assertEquals(SyncSchedulingState(true), monitor.state.value)
        } finally { release.countDown() }
    }
    @Test fun deadlineFailurePreventsSubmissionRatherThanStartingUnobservedWork() {
        val queue = Queue(); var calls = 0
        val monitor = SyncOperationMonitor(SyncSchedulingDeadline { throw IllegalStateException("synthetic timer") }, {}, queue, direct)
        monitor.enqueue { calls++; done() }; queue.drain()
        assertEquals(0, calls); assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun queueWaitCountsTowardTheDeadlineBeforeAnyEffectRuns() {
        var scheduled = false; val queue = Queue()
        val timer = SyncSchedulingDeadline { scheduled = true; { Unit } }
        val monitor = SyncOperationMonitor(timer, { assertTrue(scheduled) }, queue, direct)
        monitor.enqueue { assertTrue(scheduled); done() }
        assertTrue(scheduled); assertEquals(SyncSchedulingState(false, true), monitor.state.value)
    }
    @Test fun cancellationOnTheSubmissionExecutorSettlesStateBeforePropagation() {
        val queue = Queue(); val monitor = SyncOperationMonitor(Timer(), {}, queue, direct)
        monitor.enqueue { throw CancellationException("synthetic cancellation") }
        try { queue.drain(); fail("Expected cancellation on task owner") } catch (_: CancellationException) { }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test fun fatalErrorOnTheSubmissionExecutorSettlesStateBeforePropagation() {
        val queue = Queue(); val monitor = SyncOperationMonitor(Timer(), {}, queue, direct)
        monitor.enqueue { throw AssertionError("synthetic fatal") }
        try { queue.drain(); fail("Expected fatal on task owner") } catch (error: AssertionError) { assertEquals("synthetic fatal", error.message) }
        assertEquals(SyncSchedulingState(true), monitor.state.value)
    }
    @Test(timeout = 8000) fun manualRetryDeadlineCoversBlockingOwnerAndOldReturnCannotReleaseNewAdmission() {
        val timer = Timer(); val firstEntered = CountDownLatch(1); val firstRelease = CountDownLatch(1)
        val firstReturned = CountDownLatch(1); val secondEntered = CountDownLatch(1); val secondRelease = CountDownLatch(1)
        val c = SyncSchedulingCoordinator(timer, {}, {}, pool("retry-owner"), direct)
        try {
            assertTrue(c.requestRetry({ done() }) { firstEntered.countDown(); firstRelease.await(); firstReturned.countDown() })
            wait(firstEntered); timer.fire(0); assertFalse(c.requesting)
            assertTrue(c.requestRetry({ done() }) { secondEntered.countDown(); secondRelease.await() }); wait(secondEntered)
            firstRelease.countDown(); wait(firstReturned); assertTrue(c.requesting)
            secondRelease.countDown(); idle(c); assertFalse(c.requesting)
        } finally { firstRelease.countDown(); secondRelease.countDown() }
    }
    @Test fun expiredManualRetryQueueNeverCallsItsOwnerOrAHealthyPeriodicChannel() {
        val timer = Timer(); val queue = Queue(); var calls = 0
        val c = SyncSchedulingCoordinator(timer, {}, {}, queue, direct)
        assertTrue(c.requestRetry({ fail("Healthy periodic must not be submitted"); done() }) { calls++ })
        assertTrue(c.requesting); timer.fire(0); queue.drain()
        assertEquals(0, calls); assertFalse(c.requesting)
        assertTrue(c.requestRetry({ done() }) { calls++ }); queue.drain(); assertEquals(1, calls)
    }
    @Test(timeout = 8000) fun periodicStallDoesNotHideOrBlockAHealthyImmediateChannel() = runBlocking {
        val timer = Timer(); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val c = SyncSchedulingCoordinator(timer, {}, {}, pool("channels"), direct)
        try {
            c.enqueuePeriodic { entered.countDown(); release.await(); done() }; wait(entered)
            val immediateFinished = CountDownLatch(1)
            c.enqueueImmediate { immediateFinished.countDown(); done() }; wait(immediateFinished)
            timer.fire(0)
            withTimeout(2000) { c.state.first { !it.requesting } }
            assertEquals(SyncSchedulingState(true), c.state.first())
        } finally { release.countDown() }
    }
    @Test fun duplicateExpiredTimersSettleAdmissionAndCancelHandleExactlyOnce() {
        val timer = Timer(); var settled = 0; val queue = Queue()
        val monitor = SyncOperationMonitor(timer, {}, queue, direct)
        monitor.enqueueWithSettlement({ settled++ }) { done() }; timer.fire(0); timer.fire(0); queue.drain()
        assertEquals(1, settled); assertEquals(1, timer.cancelled[0].get()); assertEquals(SyncSchedulingState(true), monitor.state.value)
    }

    @Test fun manualOwnerIsSkippedWhenItsBudgetExpiresDuringPeriodicAdmission() {
        var expireRetry: (() -> Unit)? = null; var calls = 0; var deadlines = 0
        val timer = SyncSchedulingDeadline { callback ->
            if (++deadlines == 1) expireRetry = callback else requireNotNull(expireRetry)()
            return@SyncSchedulingDeadline { Unit }
        }
        val c = SyncSchedulingCoordinator(timer, {}, {}, direct, direct)
        c.restoreWarnings(SyncSchedulingFlags(periodic = true))
        assertTrue(c.requestRetry({ done() }) { calls++ })
        assertEquals(0, calls); assertFalse(c.requesting)
        runBlocking { assertEquals(SyncSchedulingState(true), c.state.first()) }
    }

    private class Timer : SyncSchedulingDeadline {
        val callbacks = CopyOnWriteArrayList<() -> Unit>()
        val cancelled = CopyOnWriteArrayList<AtomicInteger>()
        @Synchronized override fun schedule(onTimeout: () -> Unit): () -> Unit {
            val count = AtomicInteger(); callbacks.add(onTimeout); cancelled.add(count)
            return { count.incrementAndGet(); Unit }
        }
        fun fire(index: Int) = callbacks[index]()
    }
    private class Queue : Executor {
        private val tasks = ArrayDeque<Runnable>()
        override fun execute(task: Runnable) { tasks.addLast(task) }
        fun drain() { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }
    private class TrackingFuture(private val delegate: ListenableFuture<Unit>, private val beforeListener: () -> Unit = {}) : ListenableFuture<Unit> {
        val listeners = AtomicInteger()
        override fun addListener(listener: Runnable, executor: Executor) { listeners.incrementAndGet(); beforeListener(); delegate.addListener(listener, executor) }
        override fun cancel(mayInterruptIfRunning: Boolean) = delegate.cancel(mayInterruptIfRunning)
        override fun isCancelled() = delegate.isCancelled
        override fun isDone() = delegate.isDone
        override fun get(): Unit = delegate.get()
        override fun get(timeout: Long, unit: TimeUnit): Unit = delegate.get(timeout, unit)
    }
}

