package com.personal.financemanager.data

import androidx.room.withTransaction
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Own the outer Room transaction when combining repository mutations.
 * Use this at every nesting level; a raw Room transaction is not an after-commit owner.
 * Each producer request is retained independently and dispatched only after this owner commits.
 * An exception/cancellation discards requests. A caught failure in a nested owner still aborts
 * the whole transaction. Dispatch runs in-process; required mutations also retain a durable scheduling intent.
 */
suspend fun <T> FinanceDatabase.withFinancialTransaction(block: suspend () -> T): T {
    val parent = currentCoroutineContext()[FinancialTransactionBoundary]
    if (parent != null) {
        parent.requireOpen(this)
        return try {
            withTransaction { block() }
        } catch (error: Throwable) {
            parent.abort()
            throw error
        }
    }
    requireNoCallerTransaction()
    val owner = FinancialTransactionBoundary(this)
    val result = try {
        withContext(owner) {
            withTransaction {
                val value = block()
                owner.requireCommittable()
                value
            }
        }
    } catch (error: Throwable) {
        owner.close(committed = false)
        throw error
    }
    // Room has returned from the outer transaction; no database/context lock covers callbacks.
    owner.close(committed = true).forEach { it.request() }
    return result
}

internal class FinancialTransactionBoundary(val database: FinanceDatabase) :
    AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<FinancialTransactionBoundary>
    private val lock = Any()
    private var open = true
    private var rollbackOnly = false
    private val requests = mutableListOf<TransactionSyncDispatch>()

    fun requireOpen(database: FinanceDatabase) = synchronized(lock) {
        check(open) { "Financial transaction owner is closed" }
        check(this.database === database) { "Financial transaction owner uses another database" }
    }
    fun defer(database: FinanceDatabase, dispatch: TransactionSyncDispatch) = synchronized(lock) {
        requireOpen(database)
        requests.add(dispatch)
    }
    fun abort() = synchronized(lock) { rollbackOnly = true }
    fun requireCommittable() = synchronized(lock) {
        check(open && !rollbackOnly) { "Financial transaction cannot commit after a nested failure" }
    }
    fun close(committed: Boolean): List<TransactionSyncDispatch> = synchronized(lock) {
        check(open) { "Financial transaction owner is closed" }
        open = false
        val ready = if (committed && !rollbackOnly) requests.toList() else emptyList()
        requests.clear()
        ready
    }
}

/** Receipt consumption and profile locking currently own their complete standalone operation. */
internal suspend fun FinanceDatabase.requireStandaloneFinancialAction() {
    check(currentCoroutineContext()[FinancialTransactionBoundary] == null) {
        "Run receipt consumption or installment reconciliation outside a caller transaction"
    }
    requireNoCallerTransaction()
}

private suspend fun FinanceDatabase.requireNoCallerTransaction() {
    check(!inTransaction()) { "Use withFinancialTransaction as the outer transaction owner" }
    // inTransaction() is thread-local in SupportSQLite. A caller can switch dispatchers while
    // still inheriting Room's suspending transaction. This public query invokes Room's own
    // context guard without inspecting its restricted TransactionElement/thread-local APIs.
    // Probe off the UI thread before any financial write; never query financial/user data.
    withContext(Dispatchers.IO) { query("SELECT 1", emptyArray()).use { } }
}

internal suspend fun TransactionSyncDispatch.afterCommit(database: FinanceDatabase, required: Boolean = true) {
    if (!required) return
    val owner = currentCoroutineContext()[FinancialTransactionBoundary]
    if (owner != null) {
        owner.requireOpen(database)
        database.recordSyncDispatchIntent()
        owner.defer(database, this)
    }
    else {
        check(!database.inTransaction()) { "Scheduling requires the outer financial transaction owner" }
        request()
    }
}
