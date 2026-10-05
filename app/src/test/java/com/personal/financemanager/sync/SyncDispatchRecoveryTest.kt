package com.personal.financemanager.sync

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class SyncDispatchRecoveryTest {
    @Test fun healthyOrUnconfiguredReadDoesNotSchedule() = runBlocking {
        var reads = 0
        val recovery = SyncDispatchRecovery({ reads++; false }, { fail("Unexpected scheduling") }, { fail("Unexpected warning") })
        assertEquals(SyncDispatchRecovery.Result.NOT_PENDING, recovery.recover())
        assertEquals(SyncDispatchRecovery.Result.ALREADY_CHECKED, recovery.recover()); assertEquals(1, reads)
    }
    @Test fun pendingIntentSchedulesOnceAndNeverClearsIntent() = runBlocking {
        var requests = 0; val pending = true
        val recovery = SyncDispatchRecovery({ pending }, { requests++ }, { fail("Unexpected warning") })
        assertEquals(SyncDispatchRecovery.Result.REQUESTED, recovery.recover()); recovery.recover()
        assertEquals(1, requests); assertTrue(pending)
    }
    @Test fun newProcessOwnerCanRetryTheStillPendingIntent() = runBlocking {
        var requests = 0
        fun owner() = SyncDispatchRecovery({ true }, { requests++ }, { fail("Unexpected warning") })
        owner().recover(); owner().recover(); assertEquals(2, requests)
    }
    @Test fun readFailureWarnsWithoutSubmittingOrAutomaticLoop() = runBlocking {
        var warnings = 0
        val recovery = SyncDispatchRecovery({ throw IOException("synthetic read") }, { fail("Unexpected scheduling") }, { warnings++ })
        assertEquals(SyncDispatchRecovery.Result.FAILED, recovery.recover()); recovery.recover(); assertEquals(1, warnings)
    }
    @Test fun submissionFailureWarnsAndLeavesManualRetryAvailable() = runBlocking {
        var warnings = 0; var requests = 0
        val recovery = SyncDispatchRecovery({ true }, { requests++; throw IllegalStateException("synthetic enqueue") }, { warnings++ })
        assertEquals(SyncDispatchRecovery.Result.FAILED, recovery.recover()); recovery.recover()
        assertEquals(1, warnings); assertEquals(1, requests)
    }
    @Test fun cancellationPropagatesWithoutBecomingAnOrdinaryWarning() = runBlocking {
        val recovery = SyncDispatchRecovery({ throw CancellationException("synthetic cancel") }, { fail("Unexpected scheduling") }, { fail("Unexpected warning") })
        try { recovery.recover(); fail("Expected cancellation") } catch (_: CancellationException) { }
    }
    @Test fun fatalSubmissionErrorPropagatesWithoutFinancialReplay() = runBlocking {
        val error = object : Error("synthetic fatal") { val marker = Any() }
        val recovery = SyncDispatchRecovery({ true }, { throw error }, { fail("Unexpected warning") })
        try { recovery.recover(); fail("Expected fatal error") } catch (actual: Error) { assertSame(error, actual) }
    }
    @Test(timeout = 10000) fun concurrentStartupCallsAdmitExactlyOneCheck() = runBlocking {
        val reads = AtomicInteger(); val requests = AtomicInteger(); val entered = CompletableDeferred<Unit>(); val finish = CompletableDeferred<Unit>()
        val recovery = SyncDispatchRecovery({ reads.incrementAndGet(); entered.complete(Unit); finish.await(); true }, { requests.incrementAndGet() }, { fail("Unexpected warning") })
        val first = async(Dispatchers.Default) { recovery.recover() }; entered.await()
        val others = List(16) { async(Dispatchers.Default) { recovery.recover() } }.awaitAll()
        assertTrue(others.all { it == SyncDispatchRecovery.Result.ALREADY_CHECKED }); finish.complete(Unit)
        assertEquals(SyncDispatchRecovery.Result.REQUESTED, first.await()); assertEquals(1, reads.get()); assertEquals(1, requests.get())
    }
    @Test fun normalProducersRemainIndependentOfTheStartupAdmission() = runBlocking {
        var requests = 0; val request = { requests++; Unit }
        val recovery = SyncDispatchRecovery({ true }, request, { fail("Unexpected warning") })
        recovery.recover(); request(); request(); recovery.recover(); assertEquals(3, requests)
    }
}
