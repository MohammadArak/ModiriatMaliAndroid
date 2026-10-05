package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

class SyncSchedulingCheckpointJournalTest {
    @Test fun initializationAndWritesAreDeferredToTheIoOwner() {
        val queue = QueueExecutor(); val store = MemoryStore(); var restored: SyncSchedulingFlags? = null
        val journal = journal(store, queue, { restored = it })
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        assertEquals(0, store.reads); assertEquals(0, store.writes); assertNull(restored)
        queue.drain(); assertEquals(SyncSchedulingFlags(), restored); assertEquals(SyncSchedulingFlags(true), store.flags)
    }
    @Test fun restoredFlagsAreIndependentWarningsWithNoBusyState() = runBlocking {
        val queue = QueueExecutor(); val store = MemoryStore(SyncSchedulingFlags(true, true)); val coordinator = directCoordinator()
        journal(store, queue, coordinator::restoreWarnings); queue.drain()
        assertEquals(SyncSchedulingState(true), coordinator.state.first()); assertFalse(coordinator.requesting)
    }
    @Test fun periodicSuccessCannotClearRestoredImmediateWarningOnDiskOrInMemory() = runBlocking {
        val queue = QueueExecutor(); val store = MemoryStore(SyncSchedulingFlags(true, true)); lateinit var journal: SyncSchedulingCheckpointJournal
        val coordinator = directCoordinator(onImmediateCheckpoint = { journal.record(SyncSchedulingChannel.IMMEDIATE, it) },
            onPeriodicCheckpoint = { journal.record(SyncSchedulingChannel.PERIODIC, it) })
        journal = journal(store, queue, coordinator::restoreWarnings); queue.drain()
        val later = ManualSchedulingFuture(); coordinator.enqueuePeriodic { later }; later.succeed(); queue.drain()
        assertEquals(SyncSchedulingFlags(true, false), store.flags); assertEquals(SyncSchedulingState(true), coordinator.state.first())
    }
    @Test fun delayedRestorationCannotOverwriteFreshSuccessfulRequest() = runBlocking {
        val queue = QueueExecutor(); val store = MemoryStore(SyncSchedulingFlags(true)); lateinit var journal: SyncSchedulingCheckpointJournal
        val coordinator = directCoordinator(onImmediateCheckpoint = { journal.record(SyncSchedulingChannel.IMMEDIATE, it) })
        journal = journal(store, queue, coordinator::restoreWarnings)
        val now = ManualSchedulingFuture(); coordinator.enqueueImmediate { now }; now.succeed(); queue.drain()
        assertEquals(SyncSchedulingState(), coordinator.state.first()); assertEquals(SyncSchedulingFlags(), store.flags)
    }
    @Test fun delayedRestorationCarriesOldWarningUntilFreshPendingRequestSettles() = runBlocking {
        val queue = QueueExecutor(); val store = MemoryStore(SyncSchedulingFlags(true)); lateinit var journal: SyncSchedulingCheckpointJournal
        val coordinator = directCoordinator(onImmediateCheckpoint = { journal.record(SyncSchedulingChannel.IMMEDIATE, it) })
        journal = journal(store, queue, coordinator::restoreWarnings)
        val now = ManualSchedulingFuture(); coordinator.enqueueImmediate { now }; queue.drain()
        assertEquals(SyncSchedulingState(true, true), coordinator.state.first())
        now.succeed(); queue.drain(); assertEquals(SyncSchedulingState(), coordinator.state.first())
        assertEquals(SyncSchedulingFlags(), store.flags)
    }
    @Test fun persistedPendingObservationRestoresAsUncertainAndIdle() {
        val queue = QueueExecutor(); val store = MemoryStore(); val journal = journal(store, queue)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true)); queue.drain()
        val restored = directMonitor(); journal(store, queue, { restored.restoreRetryNeeded(it.immediate) }); queue.drain()
        assertEquals(SyncSchedulingState(true), restored.state.value)
        val retry = ManualSchedulingFuture(); assertTrue(restored.retryIfNeeded { retry }); retry.succeed()
        assertEquals(SyncSchedulingState(), restored.state.value)
    }
    @Test fun outOfOrderCheckpointCannotReplaceNewerOutcome() {
        val queue = QueueExecutor(); val store = MemoryStore(); val journal = journal(store, queue)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, false))
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true)); queue.drain()
        assertEquals(SyncSchedulingFlags(), store.flags); assertEquals(0, store.writes)
    }
    @Test fun channelVersionsDoNotSuppressEachOther() {
        val queue = QueueExecutor(); val store = MemoryStore(); val journal = journal(store, queue)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(12, true))
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(13, false)); queue.drain()
        assertEquals(SyncSchedulingFlags(false, true), store.flags)
    }
    @Test fun failedWriteSurfacesWarningAndSameValueNewVersionCanRepairStorage() {
        val queue = QueueExecutor(); val store = MemoryStore(); var failed = false
        val journal = journal(store, queue, failure = { failed = it }); queue.drain(); store.writeFailure = IOException("synthetic write")
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true)); queue.drain()
        assertTrue(failed); assertEquals(SyncSchedulingFlags(), store.flags)
        store.writeFailure = null; journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failed); assertEquals(SyncSchedulingFlags(true), store.flags)
    }
    @Test fun corruptReadRestoresBothWarningsWithoutClaimingHealthyStorage() {
        val queue = QueueExecutor(); val store = MemoryStore(); store.readFailure = IOException("synthetic corruption")
        var restored: SyncSchedulingFlags? = null; var failed = false
        journal(store, queue, { restored = it }, { failed = it }); queue.drain()
        assertEquals(SyncSchedulingFlags(true, true), restored); assertTrue(failed); assertEquals(0, store.writes)
    }
    @Test fun storageFactoryFailureCanRecoverWithoutRepeatingFinancialCallbacks() {
        val queue = QueueExecutor(); val store = MemoryStore(); var attempts = 0; var failed = false
        val journal = SyncSchedulingCheckpointJournal({ if (++attempts == 1) throw IOException("synthetic open"); store }, queue, {}, { failed = it })
        queue.drain(); assertTrue(failed)
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, false)); queue.drain()
        assertFalse(failed); assertEquals(2, attempts); assertEquals(SyncSchedulingFlags(true, false), store.flags)
    }
    @Test fun unchangedCheckpointsAvoidUnnecessaryFileReplacements() {
        val queue = QueueExecutor(); val store = MemoryStore(); val journal = journal(store, queue)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true))
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(3, true)); queue.drain()
        assertEquals(1, store.writes)
    }
    @Test fun expiryCheckpointSurvivesRecreationAndLateSuccessCannotClearIt() {
        val queue = QueueExecutor(); val store = MemoryStore(); val journal = journal(store, queue); var expire: (() -> Unit)? = null
        val monitor = directMonitor(SyncSchedulingDeadline { expire = it; { Unit } },
            { journal.record(SyncSchedulingChannel.IMMEDIATE, it) })
        val old = ManualSchedulingFuture(); monitor.enqueue { old }; requireNotNull(expire)(); queue.drain(); old.succeed(); queue.drain()
        val next = directMonitor(); journal(store, queue, { next.restoreRetryNeeded(it.immediate) }); queue.drain()
        assertEquals(SyncSchedulingState(true), next.state.value); assertFalse(old.isCancelled)
    }
    @Test(timeout = 5000) fun checkpointCallbacksRunOutsideMonitorAdmissionAndCompletionLocks() {
        val pool = Executors.newSingleThreadExecutor(); lateinit var monitor: SyncOperationMonitor; var callbacks = 0
        try {
            monitor = directMonitor(onCheckpoint = {
                pool.submit { monitor.restoreRetryNeeded(false) }.get(1, TimeUnit.SECONDS); callbacks++
            })
            val future = ManualSchedulingFuture(); monitor.enqueue { future }; future.succeed()
            assertEquals(2, callbacks); assertEquals(SyncSchedulingState(), monitor.state.value)
        } finally { pool.shutdownNow() }
    }
    @Test fun rejectedIoTasksSurfaceStorageWarningWithoutBlockingEnqueue() {
        var failed = false
        val journal = SyncSchedulingCheckpointJournal({ MemoryStore() }, Executor { throw RejectedExecutionException("synthetic") }, {}, { failed = it })
        val monitor = directMonitor(onCheckpoint = { journal.record(SyncSchedulingChannel.IMMEDIATE, it) })
        val future = ManualSchedulingFuture(); monitor.enqueue { future }; future.succeed()
        assertTrue(failed); assertEquals(SyncSchedulingState(), monitor.state.value)
    }
    @Test fun journalCancellationIsNotSwallowedAsAnOrdinaryIoFailure() {
        val queue = QueueExecutor(); val store = MemoryStore(); var failed = false
        val journal = journal(store, queue, failure = { failed = it }); queue.drain()
        store.writeFailure = CancellationException("synthetic cancellation"); journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        try { queue.drain(); fail("Expected cancellation") } catch (_: CancellationException) { }
        assertTrue(failed)
    }
    @Test fun journalFatalErrorIsNotSwallowedAsAnOrdinaryIoFailure() {
        val queue = QueueExecutor(); val store = MemoryStore(); var failed = false
        val journal = journal(store, queue, failure = { failed = it }); queue.drain()
        store.writeFailure = AssertionError("synthetic fatal"); journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        try { queue.drain(); fail("Expected fatal error") } catch (error: AssertionError) { assertEquals("synthetic fatal", error.message) }
        assertTrue(failed)
    }


    @Test fun rejectedOtherChannelCannotBeHiddenByEarlierQueuedSuccessfulWrites() {
        val queue = RejectableQueue(); val store = MemoryStore(); val failure = kotlinx.coroutines.flow.MutableStateFlow(false)
        val journal = SyncSchedulingCheckpointJournal({ store }, queue, {}, {}, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        queue.reject = true; journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, false))
        assertTrue(failure.value); queue.reject = false; queue.drain()
        assertTrue(failure.value); assertEquals(SyncSchedulingFlags(true), store.flags)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(3, false)); queue.drain()
        assertFalse(failure.value); assertEquals(SyncSchedulingFlags(), store.flags)
    }
    @Test fun queuedInitializationCannotClearAWriteRejectedAfterItsAdmission() {
        val queue = RejectableQueue(); val store = MemoryStore(); val failure = kotlinx.coroutines.flow.MutableStateFlow(false)
        val journal = SyncSchedulingCheckpointJournal({ store }, queue, {}, {}, failure)
        queue.reject = true; journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
        assertTrue(failure.value); queue.reject = false; queue.drain(); assertTrue(failure.value)
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failure.value); assertEquals(SyncSchedulingFlags(false, true), store.flags)
    }
    @Test fun anActualFailedWriteRequiresANewAdmissionToRepairTheFailureFlow() {
        val queue = RejectableQueue(); val store = MemoryStore(); val failure = kotlinx.coroutines.flow.MutableStateFlow(false)
        val journal = SyncSchedulingCheckpointJournal({ store }, queue, {}, {}, failure); queue.drain()
        store.writeFailure = IOException("synthetic")
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
        queue.runNext(); assertTrue(failure.value); store.writeFailure = null; queue.drain()
        assertTrue(failure.value)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failure.value); assertEquals(SyncSchedulingFlags(true, true), store.flags)
    }
    @Test fun staleCheckpointCannotClearANewerQueueFailureWithoutRepairingStorage() {
        val queue = RejectableQueue(); val store = MemoryStore(); val failure = kotlinx.coroutines.flow.MutableStateFlow(false)
        val journal = SyncSchedulingCheckpointJournal({ store }, queue, {}, {}, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        queue.reject = true; journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(3, false))
        queue.reject = false; journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, false)); queue.drain()
        assertTrue(failure.value); assertEquals(SyncSchedulingFlags(true), store.flags)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(4, false)); queue.drain()
        assertFalse(failure.value); assertEquals(SyncSchedulingFlags(), store.flags)
    }
    @Test(timeout = 5000) fun productionFailureFlowStaysCurrentEvenWhenLegacyObserverArrivesLate() {
        val queue = RejectableQueue(); val store = MemoryStore(); val failure = kotlinx.coroutines.flow.MutableStateFlow(false)
        val healthyEntered = java.util.concurrent.CountDownLatch(1); val releaseHealthy = java.util.concurrent.CountDownLatch(1)
        val owner = Executors.newSingleThreadExecutor(); var initialization = true
        try {
            val journal = SyncSchedulingCheckpointJournal({ store }, queue, {}, { failed ->
                if (!failed && !initialization) { healthyEntered.countDown(); releaseHealthy.await() }
            }, failure)
            queue.drain(); initialization = false
            journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
            val old = owner.submit { queue.runNext() }
            assertTrue(healthyEntered.await(1, TimeUnit.SECONDS))
            queue.reject = true; journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
            assertTrue(failure.value); releaseHealthy.countDown(); old.get(1, TimeUnit.SECONDS)
            assertTrue(failure.value)
        } finally { releaseHealthy.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    private class RejectableQueue : Executor {
        private val tasks = ArrayDeque<Runnable>()
        var reject = false
        override fun execute(task: Runnable) {
            if (reject) throw RejectedExecutionException("synthetic queue")
            tasks.addLast(task)
        }
        fun runNext() { tasks.removeFirst().run() }
        fun drain() { while (tasks.isNotEmpty()) runNext() }
    }


    private fun journal(store: MemoryStore, queue: QueueExecutor, restore: (SyncSchedulingFlags) -> Unit = {}, failure: (Boolean) -> Unit = {}) =
        SyncSchedulingCheckpointJournal({ store }, queue, restore, failure)
    private class QueueExecutor : Executor {
        private val tasks = ArrayDeque<Runnable>()
        override fun execute(task: Runnable) { tasks.addLast(task) }
        fun drain() { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }
    private class MemoryStore(var flags: SyncSchedulingFlags = SyncSchedulingFlags()) : SyncSchedulingCheckpointStore {
        var reads = 0; var writes = 0; var readFailure: Throwable? = null; var writeFailure: Throwable? = null
        override fun read(): SyncSchedulingFlags { reads++; readFailure?.let { throw it }; return flags }
        override fun write(flags: SyncSchedulingFlags) { writes++; writeFailure?.let { throw it }; this.flags = flags }
    }
}
