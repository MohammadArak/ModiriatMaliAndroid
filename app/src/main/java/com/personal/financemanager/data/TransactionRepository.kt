package com.personal.financemanager.data

import android.content.Context
import com.personal.financemanager.parser.SmsProcessingInspector
import com.personal.financemanager.parser.SmsProcessingOutcome
import kotlinx.coroutines.sync.withLock
import com.personal.financemanager.parser.SmartTransactionClassifier
import com.personal.financemanager.parser.SmartTransactionSuggestion
import com.personal.financemanager.sync.SyncScheduler
import com.personal.financemanager.util.Hashing
import com.personal.financemanager.sms.SmsIdentity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class TransactionRepository internal constructor(
    private val database: FinanceDatabase,
    private val requestSync: () -> Unit
) {
    constructor(context: Context) : this(FinanceDatabase.get(context), { SyncScheduler.enqueueNow(context.applicationContext) })
    private val syncDispatch = TransactionSyncDispatch(requestSync)
    val syncSchedulingRetryNeeded = syncDispatch.retryNeeded
    /** Retry scheduling only; never repeat a financial mutation or learning operation. */
    fun retrySyncScheduling(): Boolean {
        check(!database.inTransaction()) { "Retry scheduling outside the caller transaction" }
        return syncDispatch.request()
    }
    private val dao = database.transactionDao()
    private val patternDao = database.smsPatternDao()
    private val contextDao = database.smsContextDao()
    private val learningRepo = LearningRuleRepository(database, requestSync)
    private val reviews = database.localReviewDao()

    fun observeUnknownSms(limit: Int = 100) = reviews.observeUnknown(limit.coerceIn(1, 20_000))
    fun observeUnknownSmsCount() = reviews.observeUnknownCount()
    // Compatibility for existing reviewed-duplicate tests; both paths share the latest slot.
    fun observeDuplicateUndo() = observeLastDeletion()
    fun observeLastDeletion(): Flow<DuplicateDeleteReceipt?> = reviews.observeUndo().map { saved ->
        saved?.takeIf { DuplicateUndoPolicy.canRestore(it.transaction, it.savedHash) }
            ?.let { DuplicateDeleteReceipt(it.transaction) }
    }

    suspend fun dismissUnknownSms(key: String) = database.withFinancialTransaction {
        reviews.closeUnknown(key, "DISMISSED")
    }

    /** Re-inspect only on explicit user action, with the current enabled patterns. */
    suspend fun retryUnknownSms(key: String): SmsIngestResult? {
        val committed = database.withFinancialTransaction {
            val row = reviews.findUnknown(key) ?: return@withFinancialTransaction null
            if (row.state != "OPEN" ||
                com.personal.financemanager.security.PrivacyRuntime.rawSmsForLocalStorage(row.rawSms, row.receivedAt).isBlank()) return@withFinancialTransaction null
            val inspected = ingestSmsLocked(row.sender, row.rawSms, row.smsTimestamp, row.receivedAt,
                "SMS_REVIEW", row.receivedAt, null)
            if (inspected.needsSync) syncDispatch.afterCommit(database)
            inspected
        }
        return committed?.result
    }

    private suspend fun closeUnknownForKeys(keys: List<String>) {
        keys.forEach { key -> reviews.findUnknown(key)?.let { reviews.closeUnknown(it.dedupeKey, "RESOLVED") } }
    }


    fun observeAll(): Flow<List<TransactionEntity>> = dao.observeAll()
    fun observePending(): Flow<List<TransactionEntity>> = dao.observePending()
    fun observePendingCount(): Flow<Int> = dao.observePendingCount()
    fun observePendingSyncCount(): Flow<Int> = dao.observePendingSyncCount()

    suspend fun ingestSms(
        sender: String,
        body: String,
        smsTimestamp: Long,
        receivedAt: Long = System.currentTimeMillis(),
        source: String = "SMS",
        scheduleSync: Boolean = true,
        legacySmsTimestamp: Long? = null
    ): TransactionEntity? = when (
        val result = ingestSmsDetailed(sender, body, smsTimestamp, receivedAt, source, scheduleSync, legacySmsTimestamp)
    ) {
        is SmsIngestResult.Inserted -> result.transaction
        else -> null
    }

    suspend fun ingestSmsDetailed(
        sender: String,
        body: String,
        smsTimestamp: Long,
        receivedAt: Long = System.currentTimeMillis(),
        source: String = "SMS",
        scheduleSync: Boolean = true,
        legacySmsTimestamp: Long? = null,
        patternsSnapshot: List<SmsPatternEntity>? = null
    ): SmsIngestResult {
        // Only this owner dispatches, after the complete insertion/enrichment/queue commit.
        val committed = database.withFinancialTransaction {
            val inspected = ingestSmsLocked(sender, body, smsTimestamp, receivedAt, source, legacySmsTimestamp, patternsSnapshot)
            if (scheduleSync && inspected.needsSync) syncDispatch.afterCommit(database)
            inspected
        }
        return committed.result
    }

    private data class IngestionCommit(val result: SmsIngestResult, val needsSync: Boolean = false)

    /** No scheduler calls here or in matching helpers, including nested Room transactions. */
    private suspend fun ingestSmsLocked(
        sender: String, body: String, smsTimestamp: Long, receivedAt: Long,
        source: String, legacySmsTimestamp: Long?, patternsSnapshot: List<SmsPatternEntity>?
    ): IngestionCommit {
        val inspection = SmsProcessingInspector.inspect(sender, body, patternsSnapshot ?: patternDao.getEnabled())
        when (inspection.outcome) {
            SmsProcessingOutcome.CONTEXT -> {
                val parsed = requireNotNull(inspection.parsedContext)
                val (inserted, attached) = database.withFinancialTransaction {
                    val saved = saveContextAndTryMatch(sender, body, smsTimestamp, parsed, legacySmsTimestamp)
                    closeUnknownForKeys(SmsIdentity.transactionKeys(sender, body, smsTimestamp, legacySmsTimestamp))
                    saved
                }
                return IngestionCommit(SmsIngestResult.ContextHandled(inserted, inspection), attached)
            }

            SmsProcessingOutcome.UNRECOGNIZED -> {
                if (!source.startsWith("DEBUG")) database.withFinancialTransaction {
                    val keys = SmsIdentity.transactionKeys(sender, body, smsTimestamp, legacySmsTimestamp)
                    // Reviewed financial tombstones and dismissed queue entries remain authoritative.
                    if (keys.none { dao.findByDedupeKey(it) != null || reviews.findUnknown(it) != null }) {
                        reviews.insertUnknown(UnknownSmsReviewEntity(keys.first(), keys.getOrNull(1),
                            receivedAt, smsTimestamp, sender,
                            com.personal.financemanager.security.PrivacyRuntime.rawSmsForLocalStorage(body, receivedAt),
                            inspection.reason.name, "OPEN", System.currentTimeMillis()))
                    }
                }
                return IngestionCommit(SmsIngestResult.Skipped(inspection))
            }
            SmsProcessingOutcome.IGNORED,
            SmsProcessingOutcome.NOT_FINANCIAL -> {
                database.withFinancialTransaction { closeUnknownForKeys(SmsIdentity.transactionKeys(sender, body, smsTimestamp, legacySmsTimestamp)) }
                return IngestionCommit(SmsIngestResult.Skipped(inspection))
            }

            SmsProcessingOutcome.TRANSACTION -> Unit
        }

        val parsed = requireNotNull(inspection.parsedTransaction)
        val keys = SmsIdentity.transactionKeys(sender, body, smsTimestamp, legacySmsTimestamp)
        val dedupeKey = keys.first()

        val now = System.currentTimeMillis()
        val bodySuggestion = SmartTransactionClassifier.classifyBody(parsed.type, body)
        val entity = TransactionEntity(
            id = UUID.nameUUIDFromBytes(dedupeKey.toByteArray(Charsets.UTF_8)).toString(),
            dedupeKey = dedupeKey,
            type = parsed.type,
            amount = parsed.amount,
            amountUnit = parsed.amountUnit,
            balanceAfter = parsed.balanceAfter,
            balanceUnit = parsed.balanceUnit,
            bankName = parsed.bankName,
            accountHint = parsed.accountHint,
            sender = sender,
            rawSms = com.personal.financemanager.security.PrivacyRuntime.rawSmsForLocalStorage(body),
            transactionAt = smsTimestamp,
            receivedAt = receivedAt,
            category = null,
            subcategory = null,
            note = null,
            status = "PENDING",
            source = source,
            confidence = parsed.confidence,
            syncStatus = if (source.startsWith("DEBUG")) "LOCAL_ONLY" else "PENDING",
            merchantName = null,
            counterpartyHint = null,
            contextKind = null,
            contextAmount = null,
            contextAmountUnit = null,
            feeAmount = null,
            suggestedCategory = bodySuggestion?.category,
            suggestedReason = bodySuggestion?.reason,
            suggestionConfidence = bodySuggestion?.confidence,
            createdAt = now,
            updatedAt = now,
            deletedAt = null
        )
        // Lookup of both identities and insertion must be atomic when imports overlap.
        val existing = database.withFinancialTransaction {
            val known = keys.firstNotNullOfOrNull { dao.findByDedupeKey(it) }
            closeUnknownForKeys(keys)
            if (known != null) known
            else if (dao.insert(entity) != -1L) null
            else requireNotNull(dao.findByDedupeKey(dedupeKey))
        }
        if (existing != null) return IngestionCommit(SmsIngestResult.Duplicate(existing, inspection))
        tryMatchTransaction(entity)
        suggestFromHistoryIfUnpaired(entity.id)
        return IngestionCommit(SmsIngestResult.Inserted(entity, inspection), entity.syncStatus == "PENDING")
    }

    private suspend fun saveContextAndTryMatch(
        sender: String,
        body: String,
        smsTimestamp: Long,
        parsed: com.personal.financemanager.parser.ParsedSmsContext,
        legacySmsTimestamp: Long? = null
    ): Pair<Boolean, Boolean> {
        val keys = SmsIdentity.contextKeys(sender, body, smsTimestamp, legacySmsTimestamp)
        val key = keys.first()
        val context = SmsContextEntity(
            id = UUID.randomUUID().toString(),
            dedupeKey = key,
            bankName = parsed.bankName,
            kind = parsed.kind,
            amount = parsed.amount,
            amountUnit = parsed.amountUnit,
            merchantName = parsed.merchantName,
            counterpartyHint = parsed.counterpartyHint,
            sender = sender,
            rawSms = com.personal.financemanager.security.PrivacyRuntime.rawSmsForLocalStorage(body),
            smsTimestamp = smsTimestamp,
            matchedTransactionId = null,
            createdAt = System.currentTimeMillis()
        )
        val inserted = database.withFinancialTransaction {
            if (keys.any { contextDao.findByDedupeKey(it) != null }) false
            else contextDao.insert(context) != -1L
        }
        val attached = inserted && tryMatchContext(context)
        return inserted to attached
    }

    private suspend fun tryMatchTransaction(transaction: TransactionEntity) {
        if (transaction.type != "EXPENSE" && transaction.type != "INCOME") return
        val bank = transaction.bankName ?: return
        val contexts = contextDao.findUnmatchedNear(
            bankName = bank,
            from = transaction.transactionAt - MAX_CONTEXT_WINDOW_MS,
            to = transaction.transactionAt + MAX_CONTEXT_WINDOW_MS,
            targetTime = transaction.transactionAt
        )
        // The same path handles either arrival order and rechecks both sides under Room's transaction.
        contexts.forEach { tryMatchContext(it) }
    }

    private suspend fun tryMatchContext(context: SmsContextEntity): Boolean = database.withFinancialTransaction {
            val current = contextDao.findById(context.id)?.takeIf { it.matchedTransactionId == null }
                ?: return@withFinancialTransaction false
            val window = SmsContextMatching.windowMs(current.kind)
            val candidates = dao.findNear(SmsContextMatching.expectedType(current.kind), current.bankName,
                current.smsTimestamp - window, current.smsTimestamp + window, current.smsTimestamp)
            val tx = SmsContextMatching.uniqueTransaction(candidates, current) ?: return@withFinancialTransaction false
            val contexts = contextDao.findUnmatchedNear(current.bankName,
                tx.transactionAt - MAX_CONTEXT_WINDOW_MS, tx.transactionAt + MAX_CONTEXT_WINDOW_MS, tx.transactionAt)
            if (SmsContextMatching.uniqueContext(tx, contexts)?.id != current.id) return@withFinancialTransaction false
            attach(tx, current)
            true
    }

    private suspend fun attach(tx: TransactionEntity, context: SmsContextEntity) {
        val txRial = requireNotNull(SmsContextMatching.toRial(tx.amount, tx.amountUnit))
        val contextRial = requireNotNull(SmsContextMatching.toRial(context.amount, context.amountUnit))
        val feeRial = (txRial - contextRial)
            .takeIf { context.kind == "TRANSFER" && it > 0L }
        val feeInTxUnit = feeRial?.let { fromRial(it, tx.amountUnit) }

        val enriched = tx.copy(
            merchantName = context.merchantName,
            counterpartyHint = context.counterpartyHint,
            contextKind = context.kind,
            contextAmount = context.amount,
            contextAmountUnit = context.amountUnit,
            feeAmount = feeInTxUnit
        )
        val suggestion = bestSuggestion(enriched, confirmedHistory()) ?: tx.suggestedCategory?.let {
            // Keep a suggestion the balance SMS itself produced when the context adds nothing.
            SmartTransactionSuggestion(it, tx.suggestedReason.orEmpty(), tx.suggestionConfidence ?: 0.0)
        }

        check(dao.attachContext(
            transactionId = tx.id,
            merchantName = context.merchantName,
            counterpartyHint = context.counterpartyHint,
            contextKind = context.kind,
            contextAmount = context.amount,
            contextAmountUnit = context.amountUnit,
            feeAmount = feeInTxUnit,
            suggestedCategory = suggestion?.category,
            suggestedReason = suggestion?.reason,
            suggestionConfidence = suggestion?.confidence,
            updatedAt = System.currentTimeMillis(),
            expectedUpdatedAt = tx.updatedAt
        ) == 1) { "SMS transaction changed during attachment" }
        // If this fails, throwing rolls the enrichment back with the enclosing Room transaction.
        check(contextDao.markMatched(context.id, tx.id) == 1) { "SMS context already attached" }
    }

    private fun fromRial(amount: Long, unit: String): Long = when (unit) {
        "RIAL" -> amount
        "TOMAN" -> amount / 10L
        else -> 0L
    }

    suspend fun insertDemo(
        type: String,
        amountToman: Long,
        bank: String,
        category: String?,
        note: String,
        hoursAgo: Int,
        status: String = "CONFIRMED"
    ) {
        val now = System.currentTimeMillis()
        val ts = now - hoursAgo * 60L * 60L * 1000L
        val body = "DEMO|$type|$amountToman|$bank|$note|$ts"
        val key = Hashing.sha256(body)
        if (dao.findByDedupeKey(key) != null) return
        dao.insert(
            TransactionEntity(
                id = UUID.randomUUID().toString(),
                dedupeKey = key,
                type = type,
                amount = amountToman,
                amountUnit = "TOMAN",
                balanceAfter = null,
                balanceUnit = null,
                bankName = bank,
                accountHint = "•• ۱۲۳۴",
                sender = "DEMO",
                rawSms = com.personal.financemanager.security.PrivacyRuntime.rawSmsForLocalStorage(body),
                transactionAt = ts,
                receivedAt = ts,
                category = category,
                subcategory = null,
                note = note,
                status = status,
                source = "DEMO",
                confidence = 1.0,
                syncStatus = "LOCAL_ONLY",
                merchantName = null,
                counterpartyHint = null,
                contextKind = null,
                contextAmount = null,
                contextAmountUnit = null,
                feeAmount = null,
                suggestedCategory = null,
                suggestedReason = null,
                suggestionConfidence = null,
                createdAt = ts,
                updatedAt = ts,
                deletedAt = null
            )
        )
    }

    suspend fun updateTransaction(
        transaction: TransactionEntity,
        type: String,
        category: String,
        note: String?,
        correctedAmountUnit: String? = null,
        tags: String? = transaction.tags,
        splits: String? = transaction.splits
    ): TransactionEditResult {
        val cleanCategory = category.trim().takeIf { it.isNotEmpty() } ?: return TransactionEditResult.Invalid
        val result = database.withFinancialTransaction {
            val current = dao.findById(transaction.id)
            if (!TransactionEditPolicy.matches(transaction, current)) return@withFinancialTransaction TransactionEditResult.Changed
            requireNotNull(current)
            if (current.updatedAt == Long.MAX_VALUE) return@withFinancialTransaction TransactionEditResult.Invalid
            val cleanType = type.takeIf { it in setOf("INCOME", "EXPENSE", "TRANSFER") } ?: current.type
            val safeType = if (TransferCategories.isTransferSource(current)) current.type else cleanType
            val cleanUnit = correctedAmountUnit?.takeIf { it in setOf("RIAL", "TOMAN") }
            val safeSplits = if (safeType == "EXPENSE" && !TransferCategories.isOwnAccount(cleanCategory)) splits else null
            val after = current.copy(type = safeType, category = cleanCategory,
                // Preserve an unchanged or copied description byte-for-byte; clean only newly typed text.
                note = if (note == current.note || note == current.suggestedReason) note
                    else note?.trim()?.takeIf { it.isNotEmpty() },
                amountUnit = cleanUnit ?: current.amountUnit,
                balanceUnit = if (current.balanceUnit == "UNKNOWN" && cleanUnit != null) cleanUnit else current.balanceUnit,
                status = "CONFIRMED", tags = tags, splits = safeSplits,
                syncStatus = nextSyncStatus(current), updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1))
            dao.update(after)
            scheduleSyncIfNeeded(after.syncStatus)
            TransactionEditResult.Saved(TransactionEditReceipt(current, after))
        }
        return result
    }

    /** Undo the exact saved review only, retaining every current non-review field. */
    suspend fun undoTransactionEdit(receipt: TransactionEditReceipt): Boolean {
        database.requireStandaloneFinancialAction()
        return receipt.dispositionMutex.withLock {
            if (receipt.consumed || !TransactionEditPolicy.valid(receipt)) return@withLock false
            val restored = database.withFinancialTransaction {
                val current = dao.findById(receipt.after.id)
                if (!TransactionEditPolicy.matches(receipt.after, current)) return@withFinancialTransaction null
                requireNotNull(current)
                if (current.updatedAt == Long.MAX_VALUE) return@withFinancialTransaction null
                val before = receipt.before
                val restored = current.copy(type = before.type, category = before.category, note = before.note,
                    amountUnit = before.amountUnit, balanceUnit = before.balanceUnit, status = before.status,
                    tags = before.tags, splits = before.splits, syncStatus = nextSyncStatus(current),
                    updatedAt = maxOf(System.currentTimeMillis(), current.updatedAt + 1))
                dao.update(restored)
                database.recordSyncDispatchIntent(restored.syncStatus == "PENDING")
                restored
            } ?: return@withLock false
            receipt.consumed = true
            scheduleSyncIfNeeded(restored.syncStatus)
            true
        }
    }

    /** Confirmation and the durable undo journal are committed atomically. */
    suspend fun deleteTransaction(transaction: TransactionEntity): TransactionDeleteResult {
        val result = database.withFinancialTransaction {
            val current = dao.findById(transaction.id)
            if (!TransactionDeletionPolicy.canDelete(transaction, current)) {
                return@withFinancialTransaction TransactionDeleteResult.Changed
            }
            requireNotNull(current)
            val now = maxOf(System.currentTimeMillis(), current.updatedAt + 1)
            val after = current.copy(deletedAt = now, updatedAt = now, syncStatus = nextSyncStatus(current))
            dao.update(after)
            // One shared slot for ordinary and reviewed-duplicate deletions. Latest wins;
            // old snackbar receipts can never consume a newer deletion's undo.
            reviews.saveUndo(DuplicateUndoEntity(transactionId = after.id,
                snapshotHash = DuplicateUndoPolicy.fingerprint(after), createdAt = now))
            scheduleSyncIfNeeded(after.syncStatus)
            TransactionDeleteResult.Deleted(DuplicateDeleteReceipt(after))
        }
        return result
    }

    /** Recheck both exact snapshots and relationships under the same Room transaction. */
    suspend fun deleteReviewedDuplicate(candidate: DuplicateCandidate, removeId: String): DuplicateDeleteResult {
        val result = database.withFinancialTransaction {
            val first = dao.findById(candidate.first.id) ?: return@withFinancialTransaction DuplicateDeleteResult.Changed
            val second = dao.findById(candidate.second.id) ?: return@withFinancialTransaction DuplicateDeleteResult.Changed
            if (first != candidate.first || second != candidate.second ||
                removeId !in setOf(candidate.first.id, candidate.second.id) ||
                DuplicateTransactions.evidence(candidate.first, candidate.second) == null) {
                return@withFinancialTransaction DuplicateDeleteResult.Changed
            }
            val removed = if (removeId == first.id) first else second
            val bindings = InstallmentPlanRule.bindings(database.learningRuleDao().getAll())
            if (removed.dedupeKey in bindings || com.personal.financemanager.ui.InstallmentTracker.isInstallment(removed) ||
                contextDao.linkedCount(removed.id) > 0 || removed.contextKind != null || removed.feeAmount != null) {
                return@withFinancialTransaction DuplicateDeleteResult.Linked
            }
            val now = maxOf(System.currentTimeMillis(), removed.updatedAt + 1)
            val after = removed.copy(deletedAt = now, updatedAt = now, syncStatus = nextSyncStatus(removed))
            dao.update(after)
            reviews.saveUndo(DuplicateUndoEntity(transactionId = after.id,
                snapshotHash = DuplicateUndoPolicy.fingerprint(after), createdAt = now))
            scheduleSyncIfNeeded(after.syncStatus)
            DuplicateDeleteResult.Deleted(DuplicateDeleteReceipt(after))
        }
        return result
    }

    /** Restore current data, allowing a sync ACK but never overwrite a later financial edit. */
    suspend fun undoDuplicateDeletion(receipt: DuplicateDeleteReceipt): Boolean {
        val restored = database.withFinancialTransaction {
            val saved = reviews.lastUndo() ?: return@withFinancialTransaction null
            if (saved.transactionId != receipt.removedAfter.id ||
                saved.snapshotHash != DuplicateUndoPolicy.fingerprint(receipt.removedAfter)) return@withFinancialTransaction null
            val row = dao.findById(saved.transactionId)
            if (!DuplicateUndoPolicy.canRestore(row, saved.snapshotHash)) {
                reviews.clearUndo()
                return@withFinancialTransaction null
            }
            requireNotNull(row)
            val now = maxOf(System.currentTimeMillis(), row.updatedAt + 1)
            val restored = row.copy(deletedAt = null, updatedAt = now, syncStatus = nextSyncStatus(row))
            dao.update(restored)
            reviews.clearUndo()
            scheduleSyncIfNeeded(restored.syncStatus)
            restored
        } ?: return false
        return true
    }

    /**
     * Confirms the parser's suggested category without opening the app (notification
     * action). Returns false when there is nothing to confirm, e.g. the row was already
     * reviewed in the app or has no suggestion.
     */
    suspend fun confirmSuggestion(transactionId: String): Boolean {
        database.requireStandaloneFinancialAction()
        val transaction = dao.findById(transactionId) ?: return false
        val category = transaction.suggestedCategory ?: return false
        if (transaction.status != "PENDING" || transaction.deletedAt != null) return false
        val result = updateTransaction(transaction, transaction.type, category, transaction.note ?: transaction.suggestedReason)
        if (result !is TransactionEditResult.Saved) return false
        try { learnFromConfirmedEdit(result.receipt) }
        catch (error: kotlinx.coroutines.CancellationException) { throw error }
        catch (error: Exception) { /* Financial confirmation already committed; learning can fail separately. */ }
        return true
    }

    /** Delayed learning must still refer to the saved revision and cannot consume it twice. */
    suspend fun learnFromConfirmedEdit(receipt: TransactionEditReceipt): Boolean {
        database.requireStandaloneFinancialAction()
        return receipt.dispositionMutex.withLock {
            if (receipt.consumed || !receipt.shouldLearn || !TransactionEditPolicy.valid(receipt)) return@withLock false
            val accepted = database.withFinancialTransaction {
                val current = dao.findById(receipt.after.id)
                if (!TransactionEditPolicy.matches(receipt.after, current)) return@withFinancialTransaction false
                val before = receipt.before; val after = receipt.after
                refreshPendingSuggestions()
                val category = requireNotNull(after.category)
                if (after.type == "EXPENSE" && category != TransferCategories.LEGACY) {
                    learningRepo.learnFrom(transaction = before.copy(type = after.type), category = category,
                        reason = after.note, differedFromSuggestion = before.suggestedCategory != null &&
                            before.suggestedCategory != category)
                }
                database.recordSyncDispatchIntent(receipt.after.syncStatus == "PENDING")
                true
            }
            if (accepted) {
                receipt.consumed = true
                scheduleSyncIfNeeded(receipt.after.syncStatus)
            }
            accepted
        }
    }

    private fun nextSyncStatus(transaction: TransactionEntity): String =
        if (transaction.syncStatus == "LOCAL_ONLY" || transaction.source.startsWith("DEBUG")) {
            "LOCAL_ONLY"
        } else {
            "PENDING"
        }

    private suspend fun scheduleSyncIfNeeded(syncStatus: String) {
        syncDispatch.afterCommit(database, required = syncStatus == "PENDING")
    }

    private suspend fun confirmedHistory(): List<TransactionEntity> =
        dao.getConfirmedSince(System.currentTimeMillis() - PersonalCategoryModel.HISTORY_DAYS * DAY_MS)

    /**
     * Personal evidence (similar confirmed transactions, then the per-merchant learning rule)
     * beats the generic rules unless it is weak and disagrees with them.
     */
    private suspend fun bestSuggestion(
        tx: TransactionEntity,
        history: List<TransactionEntity>,
        userRules: List<UserCategoryRule>? = null
    ): SmartTransactionSuggestion? {
        // The user's own rules are explicit instructions and always win.
        UserCategoryRule.firstMatch(userRules ?: learningRepo.userRules(), tx)?.let { return it.suggestion() }
        val personal = PersonalCategoryModel.suggest(tx, history) ?: learningRepo.suggestionFor(tx)
        val generic = tx.contextKind?.let { SmartTransactionClassifier.classify(it, tx.merchantName, tx.counterpartyHint) }
            ?: tx.rawSms.takeIf { it.isNotBlank() }?.let { SmartTransactionClassifier.classifyBody(tx.type, it) }
        return when {
            personal != null && (generic == null || personal.confidence >= PERSONAL_OVERRIDE_CONFIDENCE ||
                personal.category == generic.category) -> personal
            else -> generic ?: personal
        }
    }

    /** A withdrawal with no merchant SMS can still match history (rent, a fixed instalment). */
    private suspend fun suggestFromHistoryIfUnpaired(transactionId: String) {
        val tx = dao.findById(transactionId) ?: return
        if (tx.contextKind != null || tx.type == "TRANSFER") return
        val suggestion = PersonalCategoryModel.suggest(tx, confirmedHistory()) ?: return
        if (tx.suggestedCategory == null || suggestion.confidence > (tx.suggestionConfidence ?: 0.0)) {
            updateSuggestionLocked(tx, suggestion)
        }
    }

    /** Re-suggest and retain dispatch intent atomically; one post-commit request per changed batch. */
    suspend fun refreshPendingSuggestions() = database.withFinancialTransaction {
        val now = System.currentTimeMillis()
        val history = confirmedHistory()
        val rules = learningRepo.userRules()
        var needsSync = false
        dao.getPendingSince(now - PENDING_REFRESH_DAYS * DAY_MS).forEach { tx ->
            val next = bestSuggestion(tx, history, rules) ?: return@forEach
            if (updateSuggestionLocked(tx, next) && nextSyncStatus(tx) == "PENDING") needsSync = true
        }
        scheduleSyncIfNeeded(if (needsSync) "PENDING" else "LOCAL_ONLY")
    }

    /** Caller owns the Room transaction; never modify reviewed/deleted or exhausted revisions. */
    private suspend fun updateSuggestionLocked(tx: TransactionEntity, next: SmartTransactionSuggestion): Boolean {
        if (tx.status != "PENDING" || tx.deletedAt != null || tx.updatedAt == Long.MAX_VALUE ||
            (next.category == tx.suggestedCategory && next.reason == tx.suggestedReason &&
                next.confidence == tx.suggestionConfidence)) return false
        val syncStatus = nextSyncStatus(tx)
        val changed = dao.updateSuggestion(tx.id, next.category, next.reason, next.confidence, syncStatus,
            maxOf(System.currentTimeMillis(), tx.updatedAt + 1L), tx.updatedAt) == 1
        if (changed) database.recordSyncDispatchIntent(syncStatus == "PENDING")
        return changed
    }

    private companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val PENDING_REFRESH_DAYS = 120L
        const val PERSONAL_OVERRIDE_CONFIDENCE = 0.6
        /** Widest pairing window, used by loan deposit notices. */
        const val MAX_CONTEXT_WINDOW_MS = 36L * 60L * 60L * 1000L
    }
}
