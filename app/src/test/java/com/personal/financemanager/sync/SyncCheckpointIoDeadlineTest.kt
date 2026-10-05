package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class SyncCheckpointIoDeadlineTest {
    @Test fun initializationQueueWaitIsObservedAndLateReadCannotClearItsWarning() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        var restores = 0
        journal(store, queue, timer, failure) { restores++ }
        timer.fire(0); assertTrue(failure.value); assertEquals(0, store.reads)
        queue.drain(); assertTrue(failure.value); assertEquals(1, restores); assertEquals(1, store.reads)
        assertTrue(timer.cancelled(0))
    }

    @Test fun queuedWriteExpiryDoesNotDiscardAnAcceptedLatestCheckpoint() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        timer.fire(1); assertTrue(failure.value); assertEquals(0, store.writes)
        queue.drain(); assertEquals(SyncSchedulingFlags(true), store.flags); assertTrue(failure.value)
    }

    @Test fun requestsAdmittedBeforeExpiryCannotHealItEvenIfTheirWritesSucceed() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
        timer.fire(1); queue.drain()
        assertEquals(SyncSchedulingFlags(true, true), store.flags); assertTrue(failure.value)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failure.value); assertEquals(2, store.writes)
    }

    @Test fun freshVersionCanHealVerifiedUnchangedStorageWithoutAnotherFileReplacement() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        timer.fire(1); queue.drain(); assertTrue(failure.value)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failure.value); assertEquals(1, store.writes)
        timer.fire(1); assertFalse(failure.value)
    }

    @Test fun repeatingExpiredTimerCannotInvalidateAnAdmissionMadeAfterItsFirstExpiry() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure); queue.drain()
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true)); timer.fire(1)
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
        timer.fire(1); queue.drain(); assertFalse(failure.value)
        assertEquals(SyncSchedulingFlags(true, true), store.flags)
    }

    @Test fun completedInitializationAndWriteIgnoreEvenAnAlreadyDispatchedCancelledTimer() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure); queue.drain()
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true)); queue.drain()
        assertTrue(timer.cancelled(0)); assertTrue(timer.cancelled(1))
        timer.fire(0); timer.fire(1); assertFalse(failure.value)
    }

    @Test fun rejectedIoAdmissionReleasesItsTimerAndOlderReadCannotClearRejection() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        val journal = journal(store, queue, timer, failure)
        queue.reject = true
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
        assertTrue(failure.value); assertTrue(timer.cancelled(1))
        queue.reject = false; queue.drain(); assertTrue(failure.value)
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(2, true)); queue.drain()
        assertFalse(failure.value); timer.fire(1); assertFalse(failure.value)
    }

    @Test fun synchronousExpiryWhileArmingCannotBeHiddenByImmediateSuccessfulIo() {
        val store = Store(); val failure = MutableStateFlow(false); var cancels = 0
        val deadline = SyncSchedulingDeadline { expire -> expire(); { cancels++ } }
        SyncSchedulingCheckpointJournal({ store }, Executor { it.run() }, {}, {}, failure, deadline)
        assertTrue(failure.value); assertEquals(1, store.reads); assertEquals(1, cancels)
    }

    @Test fun unavailableTimerPreservesReadRestorationButCannotClaimHealthyObservation() {
        val queue = Queue(); val timer = Timer(); val store = Store(SyncSchedulingFlags(true, true))
        val failure = MutableStateFlow(false); var restored: SyncSchedulingFlags? = null
        timer.armFailure = RejectedExecutionException("synthetic timer")
        val journal = journal(store, queue, timer, failure) { restored = it }
        assertTrue(failure.value); queue.drain()
        assertEquals(SyncSchedulingFlags(true, true), restored); assertTrue(failure.value)
        timer.armFailure = null
        journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, false)); queue.drain()
        assertFalse(failure.value); assertEquals(SyncSchedulingFlags(false, true), store.flags)
    }

    @Test fun cancellationWhenArmingIsRethrownWithWarning() {
        val queue = Queue(); val timer = Timer(); val failure = MutableStateFlow(false)
        timer.armFailure = CancellationException("synthetic cancellation")
        try { journal(Store(), queue, timer, failure); fail("Expected cancellation") }
        catch (_: CancellationException) { }
        assertTrue(failure.value); assertEquals(0, queue.size)
    }

    @Test fun fatalErrorWhenArmingIsRethrownWithWarning() {
        val queue = Queue(); val timer = Timer(); val failure = MutableStateFlow(false)
        timer.armFailure = AssertionError("synthetic fatal")
        try { journal(Store(), queue, timer, failure); fail("Expected fatal error") }
        catch (error: AssertionError) { assertEquals("synthetic fatal", error.message) }
        assertTrue(failure.value); assertEquals(0, queue.size)
    }

    @Test fun failedTimerCleanupCannotLeaveAPublishedHealthyResult() {
        val queue = Queue(); val timer = Timer(); val store = Store(); val failure = MutableStateFlow(false)
        timer.cancelFailure = IOException("synthetic cancellation failure")
        val journal = journal(store, queue, timer, failure); queue.drain(); assertTrue(failure.value)
        timer.cancelFailure = null
        journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true)); queue.drain()
        assertFalse(failure.value); timer.fire(0); assertFalse(failure.value)
    }

    @Test(timeout = 5000) fun blockedFactoryDoesNotBlockExpiryAndIsNeverReplayed() = assertBlockedInitialization(true)

    @Test(timeout = 5000) fun blockedReadDoesNotBlockExpiryAndRestoresExactlyOnce() = assertBlockedInitialization(false)

    @Test(timeout = 5000) fun stalledWriterKeepsItsSingleOwnerAndNewerChannelRepairsAfterItReturns() {
        val owner = Executors.newSingleThreadExecutor(); val timer = Timer(); val failure = MutableStateFlow(false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val freshEntered = CountDownLatch(1); val releaseFresh = CountDownLatch(1)
        val calls = AtomicInteger(); val active = AtomicInteger(); val maximum = AtomicInteger()
        val interrupted = AtomicBoolean(); val store = Store()
        try {
            val journal = journal(store, owner, timer, failure); owner.submit {}.get(1, TimeUnit.SECONDS)
            store.beforeWrite = {
                val writers = active.incrementAndGet(); maximum.updateAndGet { maxOf(it, writers) }
                try {
                    if (calls.incrementAndGet() == 1) {
                        entered.countDown(); release.await(); interrupted.set(Thread.currentThread().isInterrupted)
                    } else { freshEntered.countDown(); releaseFresh.await() }
                } finally { active.decrementAndGet() }
            }
            journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
            assertTrue(entered.await(1, TimeUnit.SECONDS)); timer.fire(1); assertTrue(failure.value)
            journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
            assertEquals(1, calls.get()); release.countDown()
            assertTrue(freshEntered.await(1, TimeUnit.SECONDS)); assertTrue(failure.value)
            releaseFresh.countDown(); owner.submit {}.get(1, TimeUnit.SECONDS)
            assertFalse(failure.value); assertFalse(interrupted.get()); assertEquals(1, maximum.get())
            assertEquals(2, calls.get()); assertEquals(SyncSchedulingFlags(true, true), store.flags)
            timer.fire(1); assertFalse(failure.value)
        } finally {
            release.countDown(); releaseFresh.countDown(); owner.shutdownNow()
            assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS))
        }
    }

    @Test(timeout = 5000) fun blockedLegacyObserverCannotBlockWatchdogOrClearCanonicalWarningLater() {
        val owner = Executors.newSingleThreadExecutor(); val timer = Timer(); val failure = MutableStateFlow(false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val store = Store()
        try {
            SyncSchedulingCheckpointJournal({ store }, owner, {}, { failed ->
                if (!failed) { entered.countDown(); release.await() }
            }, failure, timer)
            assertTrue(entered.await(1, TimeUnit.SECONDS))
            timer.fire(0); assertTrue(failure.value)
            release.countDown(); owner.submit {}.get(1, TimeUnit.SECONDS); assertTrue(failure.value)
        } finally { release.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    @Test(timeout = 5000) fun stalledRestoreCallbackDoesNotPreventAnotherObservationFromExpiring() {
        val owner = Executors.newSingleThreadExecutor(); val timer = Timer(); val failure = MutableStateFlow(false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val store = Store()
        try {
            val journal = journal(store, owner, timer, failure) { entered.countDown(); release.await() }
            assertTrue(entered.await(1, TimeUnit.SECONDS))
            journal.record(SyncSchedulingChannel.PERIODIC, SyncSchedulingCheckpoint(1, true))
            timer.fire(0); timer.fire(1); assertTrue(failure.value); assertEquals(0, store.writes)
            release.countDown(); owner.submit {}.get(1, TimeUnit.SECONDS)
            assertTrue(failure.value); assertEquals(SyncSchedulingFlags(false, true), store.flags)
        } finally { release.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    private fun assertBlockedInitialization(blockFactory: Boolean) {
        val owner = Executors.newSingleThreadExecutor(); val timer = Timer(); val failure = MutableStateFlow(false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val factories = AtomicInteger(); val restores = AtomicInteger(); val interrupted = AtomicBoolean()
        val store = Store()
        val block = { entered.countDown(); release.await(); interrupted.set(Thread.currentThread().isInterrupted) }
        if (!blockFactory) store.beforeRead = block
        try {
            val journal = SyncSchedulingCheckpointJournal({
                factories.incrementAndGet(); if (blockFactory) block(); store
            }, owner, { restores.incrementAndGet() }, {}, failure, timer)
            assertTrue(entered.await(1, TimeUnit.SECONDS)); timer.fire(0); assertTrue(failure.value)
            assertEquals(0, restores.get()); release.countDown(); owner.submit {}.get(1, TimeUnit.SECONDS)
            assertTrue(failure.value); assertEquals(1, factories.get()); assertEquals(1, store.reads)
            assertEquals(1, restores.get()); assertFalse(interrupted.get())
            journal.record(SyncSchedulingChannel.IMMEDIATE, SyncSchedulingCheckpoint(1, true))
            owner.submit {}.get(1, TimeUnit.SECONDS); assertFalse(failure.value)
            assertEquals(1, factories.get()); assertEquals(1, restores.get())
        } finally { release.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    private fun journal(store: Store, executor: Executor, timer: Timer, failure: MutableStateFlow<Boolean>,
        restore: (SyncSchedulingFlags) -> Unit = {}) =
        SyncSchedulingCheckpointJournal({ store }, executor, restore, {}, failure, timer)

    private class Store(var flags: SyncSchedulingFlags = SyncSchedulingFlags()) : SyncSchedulingCheckpointStore {
        var reads = 0; var writes = 0
        var beforeRead: () -> Unit = {}
        var beforeWrite: () -> Unit = {}
        override fun read(): SyncSchedulingFlags { reads++; beforeRead(); return flags }
        override fun write(flags: SyncSchedulingFlags) { beforeWrite(); writes++; this.flags = flags }
    }

    private class Queue : Executor {
        private val tasks = ArrayDeque<Runnable>()
        var reject = false
        val size get() = tasks.size
        override fun execute(command: Runnable) {
            if (reject) throw RejectedExecutionException("synthetic queue")
            tasks.addLast(command)
        }
        fun drain() { while (tasks.isNotEmpty()) tasks.removeFirst().run() }
    }

    /** Deliberately delivers cancelled callbacks too, to exercise dispatch-versus-cancel races. */
    private class Timer : SyncSchedulingDeadline {
        private class Entry(val timeout: () -> Unit, var cancelled: Boolean = false)
        private val entries = mutableListOf<Entry>()
        var armFailure: Throwable? = null
        var cancelFailure: Throwable? = null
        override fun schedule(onTimeout: () -> Unit): () -> Unit {
            armFailure?.let { throw it }
            val entry = Entry(onTimeout); synchronized(entries) { entries.add(entry) }
            return { synchronized(entries) { entry.cancelled = true }; cancelFailure?.let { throw it }; Unit }
        }
        fun fire(index: Int) = synchronized(entries) { entries[index].timeout }.invoke()
        fun cancelled(index: Int): Boolean = synchronized(entries) { entries[index].cancelled }
    }
}
