package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

internal enum class SyncSchedulingChannel { IMMEDIATE, PERIODIC }
internal data class SyncSchedulingCheckpoint(val version: Long, val uncertain: Boolean)
internal data class SyncSchedulingFlags(val immediate: Boolean = false, val periodic: Boolean = false)
internal interface SyncSchedulingCheckpointStore {
    fun read(): SyncSchedulingFlags
    fun write(flags: SyncSchedulingFlags)
}

/** One serial IO owner. The four-byte checkpoint contains no financial or profile data. */
internal class SyncSchedulingCheckpointJournal(
    private val storeFactory: () -> SyncSchedulingCheckpointStore,
    private val executor: Executor,
    private val onRestore: (SyncSchedulingFlags) -> Unit,
    private val onStorageFailure: (Boolean) -> Unit,
) {
    private var store: SyncSchedulingCheckpointStore? = null
    private var flags = SyncSchedulingFlags()
    private var persisted: SyncSchedulingFlags? = null
    private val versions = mutableMapOf<SyncSchedulingChannel, Long>()

    init { queue {
        flags = try {
            storage().read().also { persisted = it; onStorageFailure(false) }
        } catch (error: CancellationException) { onStorageFailure(true); throw error }
        catch (error: Exception) { onStorageFailure(true); SyncSchedulingFlags(true, true) }
        catch (error: Error) { onStorageFailure(true); throw error }
        onRestore(flags)
    } }

    fun record(channel: SyncSchedulingChannel, checkpoint: SyncSchedulingCheckpoint) = queue {
        if (checkpoint.version <= (versions[channel] ?: 0L)) return@queue
        versions[channel] = checkpoint.version
        flags = when (channel) {
            SyncSchedulingChannel.IMMEDIATE -> flags.copy(immediate = checkpoint.uncertain)
            SyncSchedulingChannel.PERIODIC -> flags.copy(periodic = checkpoint.uncertain)
        }
        try {
            if (flags != persisted) { storage().write(flags); persisted = flags }
            onStorageFailure(false)
        } catch (error: CancellationException) { persisted = null; onStorageFailure(true); throw error }
        catch (error: Exception) { persisted = null; onStorageFailure(true) }
        catch (error: Error) { persisted = null; onStorageFailure(true); throw error }
    }

    private fun storage(): SyncSchedulingCheckpointStore = store ?: storeFactory().also { store = it }
    private fun queue(task: () -> Unit) {
        try { executor.execute { task() } }
        catch (_: RejectedExecutionException) { onStorageFailure(true) }
    }
}
