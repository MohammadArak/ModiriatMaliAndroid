package com.personal.financemanager.sync

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Must be read/written by the journal's serial IO executor, never by UI callbacks. */
internal class SyncSchedulingCheckpointFile(internal val file: File) : SyncSchedulingCheckpointStore {
    constructor(context: Context) : this(File(context.applicationContext.noBackupFilesDir, "sync-scheduling-checkpoint.bin"))
    private val atomic = AtomicFile(file)

    override fun read(): SyncSchedulingFlags {
        val bytes = try {
            atomic.openRead().use { input ->
                val data = ByteArray(4)
                for (i in data.indices) { val next = input.read(); if (next < 0) throw IOException("Invalid checkpoint"); data[i] = next.toByte() }
                if (input.read() != -1) throw IOException("Invalid checkpoint")
                data
            }
        } catch (error: FileNotFoundException) {
            if (file.exists() || File(file.path + ".bak").exists()) throw error
            return SyncSchedulingFlags()
        }
        val mask = bytes[3].toInt()
        if (bytes[0] != 0x53.toByte() || bytes[1] != 0x43.toByte() || bytes[2] != 1.toByte() || mask !in 0..3)
            throw IOException("Invalid checkpoint")
        return SyncSchedulingFlags(mask and 1 != 0, mask and 2 != 0)
    }

    override fun write(flags: SyncSchedulingFlags) {
        val mask = (if (flags.immediate) 1 else 0) or (if (flags.periodic) 2 else 0)
        val output = atomic.startWrite()
        try {
            output.write(byteArrayOf(0x53, 0x43, 1, mask.toByte()))
            atomic.finishWrite(output)
        } catch (error: Throwable) { atomic.failWrite(output); throw error }
        // AtomicFile can log a failed finish rather than throw; verify replacement explicitly.
        if (read() != flags) throw IOException("Checkpoint replacement unconfirmed")
    }
}
