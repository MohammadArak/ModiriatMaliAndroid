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

/** One serial IO owner; a rejected newer write cannot be hidden by an older successful write. */
internal class SyncSchedulingCheckpointJournal(
    private val storeFactory: () -> SyncSchedulingCheckpointStore,
    private val executor: Executor,
    private val onRestore: (SyncSchedulingFlags) -> Unit,
    private val onStorageFailure: (Boolean) -> Unit,
    private val failureState: MutableStateFlow<Boolean> = MutableStateFlow(false),
) {
    private var store: SyncSchedulingCheckpointStore? = null
    private var flags = SyncSchedulingFlags()
    private var persisted: SyncSchedulingFlags? = null
    private val versions = mutableMapOf<SyncSchedulingChannel, Long>()
    private val healthLock = Any()
    private var failureEpoch = 0L

    init { queue { admittedEpoch ->
        flags = try {
            storage().read().also { persisted = it; healthy(admittedEpoch) }
        } catch (error: CancellationException) { failed(); throw error }
        catch (_: Exception) { failed(); SyncSchedulingFlags(true, true) }
        catch (error: Error) { failed(); throw error }
        onRestore(flags)
    } }

    fun record(channel: SyncSchedulingChannel, checkpoint: SyncSchedulingCheckpoint) = queue { admittedEpoch ->
        if (checkpoint.version <= (versions[channel] ?: 0L)) return@queue
        versions[channel] = checkpoint.version
        flags = when (channel) {
            SyncSchedulingChannel.IMMEDIATE -> flags.copy(immediate = checkpoint.uncertain)
            SyncSchedulingChannel.PERIODIC -> flags.copy(periodic = checkpoint.uncertain)
        }
        try {
            if (flags != persisted) { storage().write(flags); persisted = flags }
            healthy(admittedEpoch)
        } catch (error: CancellationException) { persisted = null; failed(); throw error }
        catch (_: Exception) { persisted = null; failed() }
        catch (error: Error) { persisted = null; failed(); throw error }
    }

    private fun healthy(admittedEpoch: Long) {
        val notify = synchronized(healthLock) {
            if (failureEpoch != admittedEpoch) false
            else { failureState.value = false; true }
        }
        if (notify) onStorageFailure(false)
    }
    private fun failed() {
        synchronized(healthLock) { ++failureEpoch; failureState.value = true }
        onStorageFailure(true)
    }
    private fun storage(): SyncSchedulingCheckpointStore = store ?: storeFactory().also { store = it }
    private fun queue(task: (Long) -> Unit) {
        val admittedEpoch = synchronized(healthLock) { failureEpoch }
        try { executor.execute { task(admittedEpoch) } }
        catch (_: RejectedExecutionException) { failed() }
    }
}

