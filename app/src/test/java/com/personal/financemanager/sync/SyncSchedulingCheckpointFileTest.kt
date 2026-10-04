package com.personal.financemanager.sync

import android.app.Application
import android.content.Context
import android.util.AtomicFile
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SyncSchedulingCheckpointFileTest {
    private lateinit var context: Context
    private lateinit var file: File
    private lateinit var store: SyncSchedulingCheckpointFile
    @Before fun setup() {
        context = RuntimeEnvironment.getApplication()
        file = File(context.noBackupFilesDir, "phase20-synthetic-${UUID.randomUUID()}.bin")
        store = SyncSchedulingCheckpointFile(file)
    }
    @After fun cleanup() { AtomicFile(file).delete() }
    @Test fun missingCheckpointIsHealthyAndDoesNotCreateAFile() {
        assertEquals(SyncSchedulingFlags(), store.read()); assertFalse(file.exists())
    }
    @Test fun allFlagCombinationsSurviveStoreRecreationWithOnlyFourBytes() {
        for (flags in listOf(SyncSchedulingFlags(), SyncSchedulingFlags(true), SyncSchedulingFlags(false, true), SyncSchedulingFlags(true, true))) {
            store.write(flags); assertEquals(flags, SyncSchedulingCheckpointFile(file).read()); assertEquals(4L, file.length())
            val data = file.readBytes(); assertArrayEquals(byteArrayOf(0x53, 0x43, 1), data.copyOf(3))
        }
    }
    @Test fun productionPathIsInNoBackupAndContainsNoProfileOrFinancialIdentifier() {
        val actual = SyncSchedulingCheckpointFile(context).file
        assertEquals(context.noBackupFilesDir.canonicalFile, actual.parentFile.canonicalFile)
        assertEquals("sync-scheduling-checkpoint.bin", actual.name)
    }
    @Test fun corruptHeaderIsRejectedRatherThanSilentlyClearingWarning() {
        file.writeBytes(byteArrayOf(0x41, 0x42, 1, 0)); assertInvalid()
    }
    @Test fun truncatedAndOversizedCheckpointsAreRejected() {
        file.writeBytes(byteArrayOf(0x53, 0x43, 1)); assertInvalid()
        file.writeBytes(byteArrayOf(0x53, 0x43, 1, 0, 0)); assertInvalid()
    }
    @Test fun unsupportedVersionAndFlagBitsAreRejected() {
        file.writeBytes(byteArrayOf(0x53, 0x43, 2, 0)); assertInvalid()
        file.writeBytes(byteArrayOf(0x53, 0x43, 1, 4)); assertInvalid()
    }
    @Test fun abortedAtomicReplacementPreservesPreviousCheckpoint() {
        val previous = SyncSchedulingFlags(true, false); store.write(previous)
        val atomic = AtomicFile(file); val output = atomic.startWrite(); output.write(byteArrayOf(0))
        atomic.failWrite(output); assertEquals(previous, SyncSchedulingCheckpointFile(file).read())
    }
    @Test fun persistedUncertaintyRestoresIdleAndSuccessfulRetryCanClearOnlyItsChannel() {
        store.write(SyncSchedulingFlags(true, true)); val restored = SyncSchedulingCheckpointFile(file).read()
        val monitor = SyncOperationMonitor(); monitor.restoreRetryNeeded(restored.immediate)
        assertEquals(SyncSchedulingState(true), monitor.state.value)
        monitor.enqueue { androidx.concurrent.futures.CallbackToFutureAdapter.getFuture<Unit> { it.set(Unit); "synthetic" } }
        assertEquals(SyncSchedulingState(), monitor.state.value)
        store.write(restored.copy(immediate = monitor.state.value.retryNeeded))
        assertEquals(SyncSchedulingFlags(false, true), SyncSchedulingCheckpointFile(file).read())
    }
    private fun assertInvalid() {
        try { store.read(); fail("Expected invalid checkpoint") } catch (_: IOException) { }
    }
}
