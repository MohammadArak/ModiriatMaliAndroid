package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

internal enum class SyncSchedulingChannel { IMMEDIATE, PERIODIC }
internal data class SyncSchedulingCheckpoint(val version: Long, val uncertain: Boolean)
internal data class SyncSchedulingFlags(val immediate: Boolean = false, val periodic: Boolean = false)
internal interface SyncSchedulingCheckpointStore {
    fun read(): SyncSchedulingFlags
    fun write(flags: SyncSchedulingFlags)
}

/** One serial IO owner; rejected or expired observations cannot be healed by older IO. */
internal class SyncSchedulingCheckpointJournal(
    private val storeFactory: () -> SyncSchedulingCheckpointStore,
    private val executor: Executor,
    private val onRestore: (SyncSchedulingFlags) -> Unit,
    private val onStorageFailure: (Boolean) -> Unit,
    private val failureState: MutableStateFlow<Boolean> = MutableStateFlow(false),
    private val deadline: SyncSchedulingDeadline = SyncSchedulingDeadlines,
) {
    private var store: SyncSchedulingCheckpointStore? = null
    private var flags = SyncSchedulingFlags()
    private var persisted: SyncSchedulingFlags? = null
    private val versions = mutableMapOf<SyncSchedulingChannel, Long>()
    private val healthLock = Any()
    private var failureEpoch = 0L

    init { queue { observation ->
        flags = try {
            storage().read().also { persisted = it; healthy(observation) }
        } catch (error: CancellationException) { failed(); throw error }
        catch (_: Exception) { failed(); SyncSchedulingFlags(true, true) }
        catch (error: Error) { failed(); throw error }
        onRestore(flags)
    } }

    fun record(channel: SyncSchedulingChannel, checkpoint: SyncSchedulingCheckpoint) = queue { observation ->
        if (checkpoint.version <= (versions[channel] ?: 0L)) return@queue
        versions[channel] = checkpoint.version
        flags = when (channel) {
            SyncSchedulingChannel.IMMEDIATE -> flags.copy(immediate = checkpoint.uncertain)
            SyncSchedulingChannel.PERIODIC -> flags.copy(periodic = checkpoint.uncertain)
        }
        try {
            if (flags != persisted) { storage().write(flags); persisted = flags }
            healthy(observation)
        } catch (error: CancellationException) { persisted = null; failed(); throw error }
        catch (_: Exception) { persisted = null; failed() }
        catch (error: Error) { persisted = null; failed(); throw error }
    }

    private fun healthy(observation: Observation) {
        val notify = synchronized(healthLock) {
            if (observation.expired || observation.finished || failureEpoch != observation.admittedEpoch) false
            else { failureState.value = false; true }
        }
        if (notify) onStorageFailure(false)
    }
    private fun failed() {
        synchronized(healthLock) { ++failureEpoch; failureState.value = true }
        onStorageFailure(true)
    }
    private fun storage(): SyncSchedulingCheckpointStore = store ?: storeFactory().also { store = it }
    private class Observation(val admittedEpoch: Long) {
        var expired = false
        var finished = false
        var cancelDeadline: (() -> Unit)? = null
    }

    private fun expire(observation: Observation) {
        synchronized(healthLock) {
            if (observation.finished || observation.expired) return
            observation.expired = true
            ++failureEpoch
            failureState.value = true
        }
        // The canonical flow is authoritative. Do not call legacy/user observers on the
        // shared deadline thread: a stalled observer must not stall other timeouts.
        // IO retains its sole owner and is never interrupted, cancelled or replayed.
    }

    private fun finish(observation: Observation) {
        val cancel = synchronized(healthLock) {
            observation.finished = true
            observation.cancelDeadline.also { observation.cancelDeadline = null }
        }
        // ScheduledFuture.cancel(false) only releases the timer, never the IO task.
        try { cancel?.invoke() }
        catch (error: CancellationException) { failed(); throw error }
        catch (_: Exception) { failed() }
        catch (error: Error) { failed(); throw error }
    }

    private fun queue(task: (Observation) -> Unit) {
        val observation = synchronized(healthLock) { Observation(failureEpoch) }
        val cancel = try { deadline.schedule { expire(observation) } }
        catch (error: CancellationException) { finish(observation); failed(); throw error }
        catch (_: Exception) { failed(); null }
        catch (error: Error) { finish(observation); failed(); throw error }
        synchronized(healthLock) { observation.cancelDeadline = cancel }
        try { executor.execute { try { task(observation) } finally { finish(observation) } } }
        catch (_: RejectedExecutionException) { finish(observation); failed() }
    }
}

