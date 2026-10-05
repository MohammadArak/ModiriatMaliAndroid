package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

internal data class SyncSchedulingState(val retryNeeded: Boolean = false, val requesting: Boolean = false)

/** Observes enqueue persistence, never execution/delivery. External effects run off the caller. */
internal class SyncOperationMonitor(
    private val deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    private val onCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
    private val submissionExecutor: Executor = SyncSchedulingExecutors.submissions,
    private val checkpointExecutor: Executor = SyncSchedulingExecutors.callbacks,
) {
    private val lock = Any()
    private var latest: Any? = null
    private var checkpointVersion = 0L
    private var acknowledgedCheckpointVersion = 0L
    private var operationRetryNeeded = false
    private var checkpointFailed = false
    private val active = mutableSetOf<Any>()
    private val settlements = mutableMapOf<Any, () -> Unit>()
    private val timeoutCancellations = mutableMapOf<Any, () -> Unit>()
    private val mutableState = MutableStateFlow(SyncSchedulingState())
    val state = mutableState.asStateFlow()

    fun enqueue(submit: () -> ListenableFuture<*>) = enqueueWithSettlement({}, submit)

    /** Settlement releases only the coordinator's RAM admission; no disk/network callback here. */
    fun enqueueWithSettlement(onSettled: () -> Unit, submit: () -> ListenableFuture<*>) {
        enqueueGuarded(onSettled) { submit() }
    }

    fun enqueueGuarded(onSettled: () -> Unit, submit: (() -> Boolean) -> ListenableFuture<*>) {
        val admission = requireNotNull(admit(false, onSettled))
        start(admission) { submit { isActive(admission.first) } }
    }

    fun retryIfNeeded(submit: () -> ListenableFuture<*>): Boolean {
        val admission = admit(true) ?: return false
        start(admission, submit)
        return true
    }

    private fun admit(retryOnly: Boolean, onSettled: () -> Unit = {}): Pair<Any, SyncSchedulingCheckpoint>? = synchronized(lock) {
        val current = mutableState.value
        if (retryOnly && (!current.retryNeeded || current.requesting)) return@synchronized null
        val ticket = Any()
        latest = ticket; active.add(ticket); settlements[ticket] = onSettled
        publish()
        ticket to SyncSchedulingCheckpoint(++checkpointVersion, true)
    }

    fun restoreRetryNeeded(uncertain: Boolean) = synchronized(lock) {
        if (uncertain && (latest == null || mutableState.value.requesting)) {
            operationRetryNeeded = true; publish()
        }
    }

    private fun publish() {
        mutableState.value = SyncSchedulingState(operationRetryNeeded || checkpointFailed, latest in active)
    }
    private fun isActive(ticket: Any) = synchronized(lock) { ticket in active }

    private fun start(admission: Pair<Any, SyncSchedulingCheckpoint>, submit: () -> ListenableFuture<*>) {
        val (ticket, checkpoint) = admission
        try {
            // The budget starts before checkpoint dispatch, queue wait, submit and addListener.
            armDeadline(ticket)
            if (!isActive(ticket)) return
            dispatchCheckpoint(checkpoint)
            submissionExecutor.execute { submitOperation(ticket, submit) }
        } catch (error: CancellationException) {
            finish(ticket, false); throw error
        } catch (_: Exception) {
            finish(ticket, false)
        } catch (error: Error) {
            finish(ticket, false); throw error
        }
    }

    private fun submitOperation(ticket: Any, submit: () -> ListenableFuture<*>) {
        if (!isActive(ticket)) return // Expired queued requests never start new work.
        try {
            val future = submit()
            if (!isActive(ticket)) return // A late return must not revive an expired observation.
            future.addListener(Runnable {
                if (!isActive(ticket)) return@Runnable
                var succeeded = false
                try {
                    // A misfired listener is rejected without an unbounded get().
                    future.get(0, TimeUnit.MILLISECONDS)
                    succeeded = true
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (_: Exception) {
                    // No exception text, settings, keys or financial snapshots are retained.
                } finally { finish(ticket, succeeded) }
            }, submissionExecutor)
        } catch (error: CancellationException) {
            finish(ticket, false); throw error
        } catch (_: Exception) {
            finish(ticket, false)
        } catch (error: Error) {
            finish(ticket, false); throw error
        }
    }

    private fun armDeadline(ticket: Any) {
        if (!isActive(ticket)) return
        // Observation only: never cancel the WorkManager operation or persisted work.
        val cancel = deadline.schedule { finish(ticket, false) }
        val alreadyFinished = synchronized(lock) {
            if (ticket !in active) true else { timeoutCancellations[ticket] = cancel; false }
        }
        if (alreadyFinished) cancel()
    }

    private fun finish(ticket: Any, succeeded: Boolean) {
        val result = synchronized(lock) {
            if (!active.remove(ticket)) return
            if (latest === ticket) operationRetryNeeded = !succeeded
            publish()
            Triple(timeoutCancellations.remove(ticket), settlements.remove(ticket),
                SyncSchedulingCheckpoint(++checkpointVersion, mutableState.value.retryNeeded || mutableState.value.requesting))
        }
        // All external effects are outside the state lock; timer threads never run disk callbacks.
        try { result.second?.invoke() }
        finally {
            try { result.first?.invoke() }
            finally { dispatchCheckpoint(result.third) }
        }
    }

    private fun dispatchCheckpoint(checkpoint: SyncSchedulingCheckpoint) {
        try {
            checkpointExecutor.execute {
                try { onCheckpoint(checkpoint); checkpointResult(checkpoint.version, false) }
                catch (error: CancellationException) { checkpointResult(checkpoint.version, true); throw error }
                catch (_: Exception) { checkpointResult(checkpoint.version, true) }
                catch (error: Error) { checkpointResult(checkpoint.version, true); throw error }
            }
        } catch (error: CancellationException) { checkpointResult(checkpoint.version, true); throw error }
        catch (_: Exception) { checkpointResult(checkpoint.version, true) }
        catch (error: Error) { checkpointResult(checkpoint.version, true); throw error }
    }

    private fun checkpointResult(version: Long, failed: Boolean) {
        val repair = synchronized(lock) {
            if (version <= acknowledgedCheckpointVersion) return
            val wasFailed = checkpointFailed
            acknowledgedCheckpointVersion = version; checkpointFailed = failed; publish()
            // A checkpoint computed while storage was uncertain must be followed by the repaired state.
            if (wasFailed && !failed) SyncSchedulingCheckpoint(++checkpointVersion,
                mutableState.value.retryNeeded || mutableState.value.requesting) else null
        }
        repair?.let(::dispatchCheckpoint)
    }
}

