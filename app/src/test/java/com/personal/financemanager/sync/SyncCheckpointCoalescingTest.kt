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
import java.util.concurrent.atomic.AtomicLong

class SyncCheckpointCoalescingTest {
    @Test fun tenThousandPendingVersionsUseOneSlotAndOneFixedDeadline() {
        val f = Fixture()
        repeat(10_000) { f.record(now, it + 1L, it % 2 == 0) }
        assertEquals(2, f.queue.size); assertEquals(2, f.timer.size)
        assertEquals(0, f.store.reads); assertEquals(0, f.store.attempts)
        f.queue.drain()
        assertEquals(SyncSchedulingFlags(), f.store.flags); assertEquals(0, f.store.attempts)
        assertFalse(f.failure.value); assertTrue(f.timer.cancelled(1))
    }

    @Test fun twoChannelsKeepTheirOwnLatestValueAndOnlyThreeInitialQueueEntries() {
        val f = Fixture(SyncSchedulingFlags(true, true))
        repeat(2_000) {
            f.record(now, it + 1L, true)
            f.record(later, it + 1L, it % 2 == 0)
        }
        assertEquals(3, f.queue.size); assertEquals(3, f.timer.size)
        f.queue.drain(); assertEquals(SyncSchedulingFlags(true, false), f.store.flags)
        assertEquals(1, f.store.attempts); assertFalse(f.failure.value)
    }

    @Test fun olderOrEqualVersionsCannotReplacePendingOrPersistedOutcome() {
        val f = Fixture(); f.record(now, 500, true)
        f.record(now, 499, false); f.record(now, 500, false)
        assertEquals(2, f.timer.size); f.queue.drain()
        f.record(now, 1, false); f.record(now, 500, false)
        assertEquals(0, f.queue.size); assertEquals(SyncSchedulingFlags(true), f.store.flags)
        assertEquals(1, f.store.attempts)
    }

    @Test fun maximumImmediateVersionDoesNotSuppressFirstPeriodicVersion() {
        val f = Fixture(); f.record(now, Long.MAX_VALUE, false); f.record(later, 1, true)
        f.record(now, Long.MAX_VALUE, true); f.record(later, 0, false); f.queue.drain()
        assertEquals(SyncSchedulingFlags(false, true), f.store.flags); assertEquals(3, f.timer.size)
    }

    @Test fun mergingCannotPostponeTheFirstPendingDeadline() {
        val f = Fixture(); f.queue.drain()
        repeat(1_000) { f.record(now, it + 1L, true) }
        assertEquals(2, f.timer.size); f.timer.fire(1); assertTrue(f.failure.value)
        f.queue.drain(); assertTrue(f.failure.value); assertEquals(SyncSchedulingFlags(true), f.store.flags)
    }

    @Test fun freshVersionReplacesExpiredWindowWithoutAddingAnotherQueuedOwner() {
        val f = Fixture(); f.queue.drain(); f.record(now, 1, true); f.timer.fire(1)
        f.record(now, 2, false)
        assertEquals(1, f.queue.size); assertEquals(3, f.timer.size); assertTrue(f.timer.cancelled(1))
        repeat(500) { f.record(now, it + 3L, false) }
        assertEquals(3, f.timer.size); f.timer.fire(1); f.queue.drain()
        assertFalse(f.failure.value); assertEquals(SyncSchedulingFlags(), f.store.flags)
        f.timer.fire(1); f.timer.fire(2); assertFalse(f.failure.value)
    }

    @Test fun aFreshEarlierQueuedChannelCannotClearFailureWhileAnotherExpiredChannelIsPending() {
        val f = Fixture(); f.queue.drain()
        f.record(now, 1, true); f.record(later, 1, true); f.timer.fire(2)
        f.record(now, 2, false); f.queue.runNext()
        assertTrue(f.failure.value); assertEquals(SyncSchedulingFlags(), f.store.flags)
        f.queue.runNext(); assertTrue(f.failure.value); assertEquals(SyncSchedulingFlags(false, true), f.store.flags)
        f.record(later, 2, true); f.queue.drain(); assertFalse(f.failure.value)
        assertEquals(1, f.store.attempts)
    }

    @Test fun onlyANewerVersionCanAdoptAnEpochAfterAnotherChannelFailsAdmission() {
        val f = Fixture(); f.queue.drain(); f.record(now, 10, true)
        f.queue.reject = true; f.record(later, 1, true); assertTrue(f.failure.value)
        f.queue.reject = false; f.record(now, 10, true); f.queue.drain()
        assertTrue(f.failure.value)
        f.record(now, 11, true); f.queue.drain(); assertFalse(f.failure.value)
        assertEquals(SyncSchedulingFlags(true), f.store.flags)
    }

    @Test fun newerPendingValueCanRepairAnEpochWithoutLosingTheFirstWindow() {
        val f = Fixture(); f.queue.drain(); f.record(now, 1, true)
        f.queue.reject = true; f.record(later, 1, true)
        f.queue.reject = false; f.record(now, 2, false)
        assertEquals(3, f.timer.size); f.queue.drain(); assertFalse(f.failure.value)
        assertEquals(SyncSchedulingFlags(), f.store.flags); assertEquals(0, f.store.attempts)
    }

    @Test fun rejectionReleasesTheChannelAndItsTimerButRequiresAFreshVersion() {
        val f = Fixture(); f.queue.drain(); f.queue.reject = true; f.record(now, 1, true)
        assertTrue(f.failure.value); assertTrue(f.timer.cancelled(1)); assertEquals(0, f.queue.size)
        f.queue.reject = false; f.record(now, 1, true); assertEquals(0, f.queue.size)
        f.record(now, 2, true); f.queue.drain(); assertFalse(f.failure.value)
        assertEquals(SyncSchedulingFlags(true), f.store.flags)
    }

    @Test fun firstAcceptedWriteAfterRejectedStartupReadsAndPreservesTheOtherChannel() {
        val queue = Queue(); queue.reject = true
        val store = Store(SyncSchedulingFlags(false, true)); val timer = Timer()
        val failure = MutableStateFlow(false); val restored = mutableListOf<SyncSchedulingFlags>()
        val journal = SyncSchedulingCheckpointJournal({ store }, queue, { restored.add(it) }, {}, failure, timer)
        assertTrue(failure.value); assertEquals(0, store.reads)
        queue.reject = false; journal.record(now, SyncSchedulingCheckpoint(1, true)); queue.drain()
        assertEquals(listOf(SyncSchedulingFlags(false, true)), restored); assertEquals(1, store.reads)
        assertEquals(SyncSchedulingFlags(true, true), store.flags); assertFalse(failure.value)
    }

    @Test fun unavailableStartupTimerStillReadsOnceAndFreshValuesPreserveRestoredFlags() {
        val queue = Queue(); val store = Store(SyncSchedulingFlags(true, true)); val timer = Timer()
        val failure = MutableStateFlow(false); timer.armFailure = RejectedExecutionException("synthetic timer")
        val journal = create(store, queue, timer, failure); queue.drain()
        assertTrue(failure.value); assertEquals(1, store.reads)
        timer.armFailure = null
        journal.record(now, SyncSchedulingCheckpoint(1, false))
        journal.record(now, SyncSchedulingCheckpoint(2, false)); queue.drain()
        assertEquals(SyncSchedulingFlags(false, true), store.flags); assertEquals(1, store.reads)
        assertFalse(failure.value)
    }

    @Test fun failedWriteReleasesItsOwnerAndFreshVersionRechecksStorage() {
        val f = Fixture(); f.queue.drain(); f.store.writeFailure = IOException("synthetic write")
        f.record(now, 1, true); f.queue.drain(); assertTrue(f.failure.value)
        f.store.writeFailure = null; f.record(now, 2, false); f.queue.drain()
        assertFalse(f.failure.value); assertEquals(SyncSchedulingFlags(), f.store.flags)
        assertEquals(2, f.store.attempts)
    }

    @Test fun cancellationDuringWriteReleasesTheOwnerAndIsRethrown() {
        val f = Fixture(); f.queue.drain(); f.store.writeFailure = CancellationException("synthetic cancellation")
        f.record(now, 1, true)
        try { f.queue.runNext(); fail("Expected cancellation") } catch (_: CancellationException) { }
        assertTrue(f.failure.value); assertTrue(f.timer.cancelled(1))
        f.store.writeFailure = null; f.record(now, 2, true); f.queue.drain(); assertFalse(f.failure.value)
    }

    @Test fun fatalWriteReleasesTheOwnerAndIsRethrown() {
        val f = Fixture(); f.queue.drain(); f.store.writeFailure = AssertionError("synthetic fatal")
        f.record(now, 1, true)
        try { f.queue.runNext(); fail("Expected fatal") }
        catch (error: AssertionError) { assertEquals("synthetic fatal", error.message) }
        assertTrue(f.failure.value); assertTrue(f.timer.cancelled(1))
        f.store.writeFailure = null; f.record(now, 2, true); f.queue.drain(); assertFalse(f.failure.value)
    }

    @Test fun eachChannelYieldsItsOwnerBetweenSnapshotsInsteadOfDrainingInALoop() {
        val f = Fixture(); f.queue.drain(); var first = true
        f.store.beforeWrite = {
            if (first) { first = false; f.record(now, 2, false); f.record(later, 1, true) }
        }
        f.record(now, 1, true); f.queue.drain()
        assertEquals(listOf(SyncSchedulingFlags(true), SyncSchedulingFlags(true, true),
            SyncSchedulingFlags(false, true)), f.store.history)
        assertEquals(2, f.queue.maximumSize); assertFalse(f.failure.value)
    }

    @Test fun unavailableTimerCannotBecomeHealthyByMergingMoreUnobservedVersions() {
        val f = Fixture(); f.queue.drain(); f.timer.armFailure = RejectedExecutionException("synthetic timer")
        f.record(now, 1, true); f.record(now, 2, false); f.queue.drain()
        assertTrue(f.failure.value); assertEquals(SyncSchedulingFlags(), f.store.flags)
        f.timer.armFailure = null; f.record(now, 3, false); f.queue.drain(); assertFalse(f.failure.value)
    }

    @Test fun cancellationWhileArmingStillReleasesAcceptedIoAndKeepsWarningUntilFreshRepair() {
        val f = Fixture(); f.queue.drain(); f.timer.armFailure = CancellationException("synthetic timer cancellation")
        try { f.record(now, 1, true); fail("Expected cancellation") } catch (_: CancellationException) { }
        assertTrue(f.failure.value); assertEquals(1, f.queue.size)
        f.queue.drain(); assertEquals(SyncSchedulingFlags(true), f.store.flags); assertTrue(f.failure.value)
        f.timer.armFailure = null; f.record(now, 2, false); f.queue.drain(); assertFalse(f.failure.value)
    }

    @Test(timeout = 5000) fun activeWriteIsImmutableWhileThousandsOfNewerValuesCoalesce() {
        val owner = Executors.newSingleThreadExecutor(); val store = Store(); val timer = Timer()
        val failure = MutableStateFlow(false); val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val interrupted = AtomicBoolean(); var first = true
        try {
            val journal = create(store, owner, timer, failure); owner.submit {}.get(1, TimeUnit.SECONDS)
            store.beforeWrite = {
                if (first) { first = false; entered.countDown(); release.await(); interrupted.set(Thread.currentThread().isInterrupted) }
            }
            journal.record(now, SyncSchedulingCheckpoint(1, true)); assertTrue(entered.await(1, TimeUnit.SECONDS))
            repeat(10_000) { journal.record(now, SyncSchedulingCheckpoint(it + 2L, false)) }
            assertEquals(3, timer.size); release.countDown()
            awaitOwner(owner, store, 2)
            assertEquals(listOf(SyncSchedulingFlags(true), SyncSchedulingFlags()), store.history)
            assertFalse(interrupted.get()); assertFalse(failure.value)
        } finally { release.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    @Test(timeout = 5000) fun simultaneousProducersRetainMaximumVersionInBothChannels() {
        val f = Fixture(SyncSchedulingFlags(true, true)); val callers = Executors.newFixedThreadPool(4)
        val immediateVersion = AtomicLong(); val periodicVersion = AtomicLong()
        try {
            val requests = (0..3).map { index -> callers.submit {
                repeat(1_000) {
                    val counter = if (index % 2 == 0) immediateVersion else periodicVersion
                    val version = counter.incrementAndGet()
                    f.record(if (index % 2 == 0) now else later, version, version % 2 == 1L)
                }
            } }
            requests.forEach { it.get(2, TimeUnit.SECONDS) }
            assertEquals(3, f.queue.size); assertEquals(3, f.timer.size)
            f.queue.drain(); assertEquals(SyncSchedulingFlags(), f.store.flags)
            assertEquals(2_000L, immediateVersion.get()); assertEquals(2_000L, periodicVersion.get())
            assertFalse(f.failure.value)
        } finally { callers.shutdownNow(); assertTrue(callers.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    @Test(timeout = 5000) fun actualBoundedIoQueueDoesNotFillDuringABlockedInitialRead() {
        val owner = SyncSchedulingExecutors.bounded("checkpoint-coalescing-test", 1)
        val store = Store(); val timer = Timer(); val failure = MutableStateFlow(false)
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val reads = AtomicInteger()
        try {
            store.beforeRead = { reads.incrementAndGet(); entered.countDown(); release.await() }
            val journal = create(store, owner, timer, failure)
            assertTrue(entered.await(1, TimeUnit.SECONDS))
            repeat(6_000) {
                journal.record(now, SyncSchedulingCheckpoint(it + 1L, true))
                journal.record(later, SyncSchedulingCheckpoint(it + 1L, true))
            }
            assertEquals(3, timer.size); assertFalse(failure.value); assertEquals(1, reads.get())
            timer.fire(0); assertTrue(failure.value); release.countDown()
            // Both queued observations predate the timeout, so a NEW version is required.
            awaitOwner(owner, store, 2); assertTrue(failure.value)
            journal.record(now, SyncSchedulingCheckpoint(6_001, true)); owner.submit {}.get(1, TimeUnit.SECONDS)
            assertFalse(failure.value); assertEquals(SyncSchedulingFlags(true, true), store.flags)
        } finally { release.countDown(); owner.shutdownNow(); assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    @Test(timeout = 5000) fun completionBeforeTimerInstallationReleasesThatLateTimerAndCannotHealUnarmedIo() {
        val owner = Executors.newSingleThreadExecutor(); val caller = Executors.newSingleThreadExecutor()
        val store = Store(); val timer = Timer(); val failure = MutableStateFlow(false)
        val writeEntered = CountDownLatch(1); val releaseWrite = CountDownLatch(1)
        val armEntered = CountDownLatch(1); val releaseArm = CountDownLatch(1); var first = true
        try {
            val journal = create(store, owner, timer, failure); owner.submit {}.get(1, TimeUnit.SECONDS)
            store.beforeWrite = { if (first) { first = false; writeEntered.countDown(); releaseWrite.await() } }
            journal.record(now, SyncSchedulingCheckpoint(1, true)); assertTrue(writeEntered.await(1, TimeUnit.SECONDS))
            timer.fire(1); assertTrue(failure.value)
            timer.afterEntry = { index -> if (index == 2) { armEntered.countDown(); releaseArm.await() } }
            val pending = caller.submit { journal.record(now, SyncSchedulingCheckpoint(2, false)) }
            assertTrue(armEntered.await(1, TimeUnit.SECONDS)); releaseWrite.countDown()
            awaitOwner(owner, store, 2); assertTrue(failure.value)
            releaseArm.countDown(); pending.get(1, TimeUnit.SECONDS); assertTrue(timer.cancelled(2))
            timer.fire(2); assertTrue(failure.value)
            journal.record(now, SyncSchedulingCheckpoint(3, false)); owner.submit {}.get(1, TimeUnit.SECONDS)
            assertFalse(failure.value); assertEquals(SyncSchedulingFlags(), store.flags)
        } finally {
            releaseWrite.countDown(); releaseArm.countDown(); owner.shutdownNow(); caller.shutdownNow()
            assertTrue(owner.awaitTermination(1, TimeUnit.SECONDS)); assertTrue(caller.awaitTermination(1, TimeUnit.SECONDS))
        }
    }

    @Test(timeout = 5000) fun cancellingASupersededTimerRunsOutsideJournalLock() {
        val f = Fixture(); val caller = Executors.newSingleThreadExecutor(); f.queue.drain()
        try {
            f.record(now, 1, true); f.timer.fire(1)
            f.timer.afterCancel = { index ->
                if (index == 1) caller.submit { f.record(later, 1, true) }.get(1, TimeUnit.SECONDS)
            }
            f.record(now, 2, false); f.queue.drain()
            assertEquals(SyncSchedulingFlags(false, true), f.store.flags); assertFalse(f.failure.value)
        } finally { caller.shutdownNow(); assertTrue(caller.awaitTermination(1, TimeUnit.SECONDS)) }
    }

    private fun create(store: Store, executor: Executor, timer: Timer, failure: MutableStateFlow<Boolean>) =
        SyncSchedulingCheckpointJournal({ store }, executor, {}, {}, failure, timer)

    // An owner can enqueue its successor AFTER a barrier that was already queued by a caller.
    // Repeat barriers boundedly rather than pretending one barrier drains a self-resubmitting queue.
    private fun awaitOwner(owner: java.util.concurrent.ExecutorService, store: Store, writes: Int) {
        repeat(4) { owner.submit {}.get(1, TimeUnit.SECONDS) }
        assertEquals(writes, store.attempts)
    }

    private inner class Fixture(flags: SyncSchedulingFlags = SyncSchedulingFlags()) {
        val queue = Queue(); val timer = Timer(); val store = Store(flags); val failure = MutableStateFlow(false)
        val journal = create(store, queue, timer, failure)
        fun record(channel: SyncSchedulingChannel, version: Long, uncertain: Boolean) =
            journal.record(channel, SyncSchedulingCheckpoint(version, uncertain))
    }

    private class Store(var flags: SyncSchedulingFlags = SyncSchedulingFlags()) : SyncSchedulingCheckpointStore {
        var reads = 0; var attempts = 0; var writeFailure: Throwable? = null
        var beforeRead: () -> Unit = {}; var beforeWrite: () -> Unit = {}
        val history = mutableListOf<SyncSchedulingFlags>()
        override fun read(): SyncSchedulingFlags { reads++; beforeRead(); return flags }
        override fun write(flags: SyncSchedulingFlags) {
            attempts++; beforeWrite(); writeFailure?.let { throw it }; this.flags = flags; history.add(flags)
        }
    }

    private class Queue : Executor {
        private val tasks = ArrayDeque<Runnable>()
        @Volatile var reject = false
        var maximumSize = 0; private set
        val size get() = synchronized(tasks) { tasks.size }
        override fun execute(command: Runnable) {
            if (reject) throw RejectedExecutionException("synthetic queue")
            synchronized(tasks) { tasks.addLast(command); maximumSize = maxOf(maximumSize, tasks.size) }
        }
        fun runNext() = synchronized(tasks) { tasks.removeFirst() }.run()
        fun drain() { while (size > 0) runNext() }
    }

    private class Timer : SyncSchedulingDeadline {
        private class Entry(val callback: () -> Unit, var cancelled: Boolean = false)
        private val entries = mutableListOf<Entry>()
        var armFailure: Throwable? = null
        var afterEntry: (Int) -> Unit = {}
        var afterCancel: (Int) -> Unit = {}
        val size get() = synchronized(entries) { entries.size }
        override fun schedule(onTimeout: () -> Unit): () -> Unit {
            armFailure?.let { throw it }
            val entry = Entry(onTimeout)
            val index = synchronized(entries) { entries.add(entry); entries.lastIndex }
            afterEntry(index)
            return { synchronized(entries) { entry.cancelled = true }; afterCancel(index); Unit }
        }
        fun fire(index: Int) = synchronized(entries) { entries[index].callback }.invoke()
        fun cancelled(index: Int) = synchronized(entries) { entries[index].cancelled }
    }

    companion object {
        private val now = SyncSchedulingChannel.IMMEDIATE
        private val later = SyncSchedulingChannel.PERIODIC
    }
}
