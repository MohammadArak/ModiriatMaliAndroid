package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

internal data class SyncSchedulingState(val retryNeeded: Boolean = false, val requesting: Boolean = false)

/** Observes enqueue persistence, not execution of the sync worker or network delivery. */
internal class SyncOperationMonitor(
    private val deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
    private val onCheckpoint: (SyncSchedulingCheckpoint) -> Unit = {},
) {
    private val lock = Any()
    private var latest: Any? = null
    private var checkpointVersion = 0L
    private val active = mutableSetOf<Any>()
    private val timeoutCancellations = mutableMapOf<Any, () -> Unit>()
    private val mutableState = MutableStateFlow(SyncSchedulingState())
    val state = mutableState.asStateFlow()

    fun enqueue(submit: () -> ListenableFuture<*>) {
        submitOperation(requireNotNull(admit(retryOnly = false)), submit)
    }

    /** Check failure/idle and reserve the request in one critical section. */
    fun retryIfNeeded(submit: () -> ListenableFuture<*>): Boolean {
        val ticket = admit(retryOnly = true) ?: return false
        submitOperation(ticket, submit)
        return true
    }

    private fun admit(retryOnly: Boolean): Pair<Any, SyncSchedulingCheckpoint>? = synchronized(lock) {
        val current = mutableState.value
        if (retryOnly && (!current.retryNeeded || current.requesting)) return@synchronized null
        val ticket = Any()
        latest = ticket; active.add(ticket)
        mutableState.value = current.copy(requesting = true)
        ticket to SyncSchedulingCheckpoint(++checkpointVersion, true)
    }

    /** Carry old uncertainty while a fresh request is pending, but never resurrect settled success. */
    fun restoreRetryNeeded(uncertain: Boolean) = synchronized(lock) {
        val current = mutableState.value
        if (uncertain && (latest == null || current.requesting)) mutableState.value = current.copy(retryNeeded = true)
    }

    private fun submitOperation(admission: Pair<Any, SyncSchedulingCheckpoint>, submit: () -> ListenableFuture<*>) {
        val (ticket, checkpoint) = admission
        // External submission and listeners never run inside the admission lock.
        try {
            onCheckpoint(checkpoint)
            val future = submit()
            future.addListener(Runnable {
                var succeeded = false
                try {
                    // The listener runs only when done; get() never waits for scheduling.
                    future.get()
                    succeeded = true
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (error: Exception) {
                    // Failure/cancellation of the Operation is a retryable scheduling outcome.
                    // Do not retain exception text, account data, keys, or financial snapshots.
                } finally {
                    finish(ticket, succeeded)
                }
            }, directExecutor)
            armDeadline(ticket)
        } catch (error: CancellationException) {
            finish(ticket, false)
            throw error
        } catch (error: Exception) {
            finish(ticket, false)
        } catch (error: Error) {
            finish(ticket, false)
            throw error
        }
    }

    private fun armDeadline(ticket: Any) {
        if (!synchronized(lock) { ticket in active }) return
        // Only the observation expires. Never cancel the Operation or its persisted work.
        val cancel = deadline.schedule { finish(ticket, false) }
        val alreadyFinished = synchronized(lock) {
            if (ticket !in active) true
            else { timeoutCancellations[ticket] = cancel; false }
        }
        // Completion may race timer registration, including an immediately firing timer.
        if (alreadyFinished) cancel()
    }

    private fun finish(ticket: Any, succeeded: Boolean) {
        val (cancel, checkpoint) = synchronized(lock) {
            if (!active.remove(ticket)) return
            val current = mutableState.value
            mutableState.value = current.copy(
                retryNeeded = if (latest === ticket) !succeeded else current.retryNeeded,
                requesting = latest in active)
            timeoutCancellations.remove(ticket) to SyncSchedulingCheckpoint(
                ++checkpointVersion, mutableState.value.retryNeeded || mutableState.value.requesting)
        }
        // Timer cleanup cannot run an external callback under the admission lock.
        try { onCheckpoint(checkpoint) } finally { cancel?.invoke() }
    }

    private companion object {
        // Listener reads a completed future, updates RAM and queues a small checkpoint; it never writes disk.
        val directExecutor = Executor { it.run() }
    }
}
