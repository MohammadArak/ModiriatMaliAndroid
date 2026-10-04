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
        val ticket = Any()
        synchronized(lock) {
            latest = ticket; active.add(ticket)
            mutableState.value = mutableState.value.copy(requesting = true)
        }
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
