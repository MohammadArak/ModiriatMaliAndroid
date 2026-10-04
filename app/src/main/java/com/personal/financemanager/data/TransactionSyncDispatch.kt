package com.personal.financemanager.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A scheduling exception after commit cannot turn persisted financial data into a failed save. */
internal class TransactionSyncDispatch(private val requestSync: () -> Unit) {
    private val monitor = Any()
    private val retry = MutableStateFlow(false)
    val retryNeeded = retry.asStateFlow()

    fun request(required: Boolean = true): Boolean = synchronized(monitor) {
        if (!required) return@synchronized true
        try {
            requestSync()
            // Accepted by the scheduling API, not proof of network synchronization.
            retry.value = false
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Do not retain exception messages, keys, SMS, or record snapshots.
            retry.value = true
            false
        }
    }
}
