package com.personal.financemanager.sync

import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/** One bounded startup check per process; normal financial producers are independent. */
internal class SyncDispatchRecovery(
    private val readEligibleIntent: suspend () -> Boolean,
    private val requestSync: () -> Unit,
    private val onFailure: () -> Unit,
) {
    enum class Result { NOT_PENDING, REQUESTED, FAILED, ALREADY_CHECKED }
    private val admitted = AtomicBoolean(false)

    suspend fun recover(): Result {
        if (!admitted.compareAndSet(false, true)) return Result.ALREADY_CHECKED
        return try {
            if (!readEligibleIntent()) Result.NOT_PENDING
            else {
                requestSync() // Scheduling only; never replay financial operations or clear intent.
                Result.REQUESTED
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure() // Never retain exception text, configuration or financial payloads.
            Result.FAILED
        }
    }
}
