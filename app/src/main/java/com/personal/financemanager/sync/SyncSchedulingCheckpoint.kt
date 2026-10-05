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

/** Serial IO with one latest pending checkpoint per channel and fixed observation windows. */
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
    private var initialized = false
    private val versions = mutableMapOf<SyncSchedulingChannel, Long>()
    private val healthLock = Any()
    private var failureEpoch = 0L
    // These maps belong to healthLock, unlike flags/persisted/versions owned only by IO.
    private val acceptedVersions = mutableMapOf<SyncSchedulingChannel, Long>()
    private val pendingRecords = mutableMapOf<SyncSchedulingChannel, PendingRecord>()
    private val channelOwners = mutableMapOf<SyncSchedulingChannel, Any>()
    private data class PendingRecord(val checkpoint: SyncSchedulingCheckpoint, val observation: Observation)

    init { queue(::initialize) }

    private fun initialize(observation: Observation) {
        if (initialized) return
        flags = try {
            storage().read().also { persisted = it; healthy(observation) }
        } catch (error: CancellationException) { failed(); throw error }
        catch (_: Exception) { failed(); SyncSchedulingFlags(true, true) }
        catch (error: Error) { failed(); throw error }
        initialized = true
        onRestore(flags)
    }

    fun record(channel: SyncSchedulingChannel, checkpoint: SyncSchedulingCheckpoint) {
        val admission = synchronized(healthLock) {
            if (checkpoint.version <= (acceptedVersions[channel] ?: 0L)) return
            acceptedVersions[channel] = checkpoint.version
            val previous = pendingRecords[channel]
            if (previous != null && !previous.observation.expired && !previous.observation.finished) {
                // Keep the FIRST pending deadline: a burst must not postpone observation forever.
                // Only a genuinely newer admission can adopt a post-failure repair epoch.
                previous.observation.admittedEpoch = failureEpoch
                pendingRecords[channel] = PendingRecord(checkpoint, previous.observation)
                return
            }
            val observation = Observation(failureEpoch)
            pendingRecords[channel] = PendingRecord(checkpoint, observation)
            val owner = if (channel in channelOwners) null else Any().also { channelOwners[channel] = it }
            Triple(observation, previous?.observation, owner)
        }
        // IO can claim a newly published record before its timer is installed. arm() handles
        // that completion race and releases the timer instead of leaking a late warning.
        try { admission.second?.let(::finish) }
        finally {
            try { arm(admission.first) }
            finally { admission.third?.let { submitChannel(channel, it) } }
        }
    }

    private fun applyRecord(channel: SyncSchedulingChannel, checkpoint: SyncSchedulingCheckpoint, observation: Observation) {
        // If startup admission was rejected, read the existing other-channel flag before
        // the first accepted write rather than silently replacing it with a default.
        initialize(observation)
        if (checkpoint.version <= (versions[channel] ?: 0L)) return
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

    private fun submitChannel(channel: SyncSchedulingChannel, owner: Any) {
        try { executor.execute { runChannel(channel, owner) } }
        catch (_: RejectedExecutionException) {
            val rejected = synchronized(healthLock) {
                // A direct executor can throw from a task that already relinquished its owner.
                if (channelOwners[channel] !== owner) return
                channelOwners.remove(channel)
                ++failureEpoch
                failureState.value = true
                pendingRecords.remove(channel)
            }
            try { rejected?.observation?.let(::finish) }
            finally { onStorageFailure(true) }
        }
    }

    private fun runChannel(channel: SyncSchedulingChannel, owner: Any) {
        val record = synchronized(healthLock) {
            if (channelOwners[channel] !== owner) return
            pendingRecords.remove(channel)
        }
        try { record?.let { applyRecord(channel, it.checkpoint, it.observation) } }
        finally {
            try { record?.observation?.let(::finish) }
            finally {
                val next = synchronized(healthLock) {
                    if (channelOwners[channel] !== owner) null
                    else if (channel in pendingRecords) Any().also { channelOwners[channel] = it }
                    else { channelOwners.remove(channel); null }
                }
                // Yield to the serial executor between snapshots; no drain loop or writer replay.
                next?.let { submitChannel(channel, it) }
            }
        }
    }

    private fun healthy(observation: Observation) {
        val notify = synchronized(healthLock) {
            if (!observation.armed || observation.expired || observation.finished ||
                failureEpoch != observation.admittedEpoch || pendingRecords.isNotEmpty()) false
            else { failureState.value = false; true }
        }
        if (notify) onStorageFailure(false)
    }
    private fun failed() {
        synchronized(healthLock) { ++failureEpoch; failureState.value = true }
        onStorageFailure(true)
    }
    private fun storage(): SyncSchedulingCheckpointStore = store ?: storeFactory().also { store = it }
    private class Observation(var admittedEpoch: Long) {
        var armed = false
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

    private fun arm(observation: Observation) {
        val cancel = try { deadline.schedule { expire(observation) } }
        catch (error: CancellationException) { finish(observation); failed(); throw error }
        catch (_: Exception) {
            synchronized(healthLock) { observation.expired = true }
            failed(); null
        }
        catch (error: Error) { finish(observation); failed(); throw error }
        val release = synchronized(healthLock) {
            if (observation.finished) true
            else { observation.cancelDeadline = cancel; observation.armed = cancel != null; false }
        }
        if (release) {
            try { cancel?.invoke() }
            catch (error: CancellationException) { failed(); throw error }
            catch (_: Exception) { failed() }
            catch (error: Error) { failed(); throw error }
        }
    }

    private fun queue(task: (Observation) -> Unit) {
        val observation = synchronized(healthLock) { Observation(failureEpoch) }
        arm(observation)
        try { executor.execute { try { task(observation) } finally { finish(observation) } } }
        catch (_: RejectedExecutionException) { finish(observation); failed() }
    }

}

