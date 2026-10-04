package com.personal.financemanager.sync

import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

internal data class SyncSchedulingState(val retryNeeded: Boolean = false, val requesting: Boolean = false)

/** Observes enqueue persistence, not execution of the sync worker or network delivery. */
internal class SyncOperationMonitor {
    private val lock = Any()
    private var latest: Any? = null
    private val active = mutableSetOf<Any>()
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

    private fun admit(retryOnly: Boolean): Any? = synchronized(lock) {
        val current = mutableState.value
        if (retryOnly && (!current.retryNeeded || current.requesting)) return@synchronized null
        Any().also { ticket ->
            latest = ticket; active.add(ticket)
            mutableState.value = current.copy(requesting = true)
        }
    }

    private fun submitOperation(ticket: Any, submit: () -> ListenableFuture<*>) {
        // External submission and listeners never run inside the admission lock.
        try {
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

    private fun finish(ticket: Any, succeeded: Boolean) = synchronized(lock) {
        if (!active.remove(ticket)) return@synchronized
        val current = mutableState.value
        mutableState.value = current.copy(
            retryNeeded = if (latest === ticket) !succeeded else current.retryNeeded,
            requesting = latest in active)
    }

    private companion object {
        // Listener work is limited to a completed future read and an in-memory state update.
        val directExecutor = Executor { it.run() }
    }
}
