package com.personal.financemanager.data

import android.content.Context
import com.personal.financemanager.parser.SmsProcessingInspector
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.BankSmsContextParser
import com.personal.financemanager.parser.SmartTransactionClassifier
import com.personal.financemanager.parser.SmartTransactionSuggestion
import com.personal.financemanager.sync.SyncScheduler
import com.personal.financemanager.util.Hashing
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.abs

class TransactionRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = FinanceDatabase.get(context)
    private val dao = database.transactionDao()
    private val patternDao = database.smsPatternDao()
    private val contextDao = database.smsContextDao()
    private val learningRepo = LearningRuleRepository(context)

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
        scheduleSync: Boolean = true
    ): TransactionEntity? = when (
        val result = ingestSmsDetailed(sender, body, smsTimestamp, receivedAt, source, scheduleSync)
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
        scheduleSync: Boolean = true
    ): SmsIngestResult {
        val inspection = SmsProcessingInspector.inspect(sender, body, patternDao.getEnabled())
        when (inspection.outcome) {
            SmsProcessingOutcome.CONTEXT -> {
                val parsed = requireNotNull(inspection.parsedContext)
                val inserted = saveContextAndTryMatch(sender, body, smsTimestamp, parsed)
                return SmsIngestResult.ContextHandled(inserted, inspection)
            }

            SmsProcessingOutcome.IGNORED,
            SmsProcessingOutcome.UNRECOGNIZED,
            SmsProcessingOutcome.NOT_FINANCIAL -> return SmsIngestResult.Skipped(inspection)

            SmsProcessingOutcome.TRANSACTION -> Unit
        }

        val parsed = requireNotNull(inspection.parsedTransaction)
        val dedupeKey = Hashing.sha256("$sender|$body|$smsTimestamp")
        dao.findByDedupeKey(dedupeKey)?.let { existing ->
            return SmsIngestResult.Duplicate(existing, inspection)
        }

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
        val inserted = dao.insert(entity) != -1L
        if (!inserted) {
            val existing = dao.findByDedupeKey(dedupeKey) ?: entity
            return SmsIngestResult.Duplicate(existing, inspection)
        }
        tryMatchTransaction(entity)
        suggestFromHistoryIfUnpaired(entity.id)
        if (scheduleSync) SyncScheduler.enqueueNow(appContext)
        return SmsIngestResult.Inserted(entity, inspection)
    }

    private suspend fun saveContextAndTryMatch(
        sender: String,
        body: String,
        smsTimestamp: Long,
        parsed: com.personal.financemanager.parser.ParsedSmsContext
    ): Boolean {
        val key = Hashing.sha256("CTX|$sender|$body|$smsTimestamp")
        if (contextDao.findByDedupeKey(key) != null) return false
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
        val inserted = contextDao.insert(context) != -1L
        if (inserted) tryMatchContext(context)
        return inserted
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
        val best = contexts
            .filter { compatible(transaction, it) }
            .minByOrNull { matchScore(transaction, it) }
            ?: return
        attach(transaction, best)
    }

    private suspend fun tryMatchContext(context: SmsContextEntity) {
        val window = contextWindowMs(context.kind)
        val candidates = dao.findNear(
            type = expectedType(context.kind),
            bankName = context.bankName,
            from = context.smsTimestamp - window,
            to = context.smsTimestamp + window,
            targetTime = context.smsTimestamp
        )
        val best = candidates
            .filter { compatible(it, context) }
            .minByOrNull { matchScore(it, context) }
            ?: return
        attach(best, context)
    }

    /** A loan deposit notice can arrive hours after the deposit; everything else within minutes. */
    private fun contextWindowMs(kind: String): Long =
        if (kind == BankSmsContextParser.KIND_LOAN_DISBURSEMENT) MAX_CONTEXT_WINDOW_MS else 10 * 60 * 1000L

    private fun expectedType(kind: String): String =
        if (kind == BankSmsContextParser.KIND_LOAN_DISBURSEMENT) "INCOME" else "EXPENSE"

    private fun compatible(tx: TransactionEntity, context: SmsContextEntity): Boolean {
        if (tx.bankName != context.bankName || tx.type != expectedType(context.kind)) return false
        if (abs(tx.transactionAt - context.smsTimestamp) > contextWindowMs(context.kind)) return false
        val txRial = toRial(tx.amount, tx.amountUnit)
        val ctxRial = toRial(context.amount, context.amountUnit)
        if (txRial <= 0 || ctxRial <= 0) return false
        val diff = txRial - ctxRial
        return when (context.kind) {
            "PURCHASE",
            BankSmsContextParser.KIND_LOAN_REPAYMENT,
            BankSmsContextParser.KIND_LOAN_DISBURSEMENT -> abs(diff) <= 1_000L
            "TRANSFER" -> diff in 0L..250_000L
            else -> false
        }
    }

    private fun matchScore(tx: TransactionEntity, context: SmsContextEntity): Long {
        val timeSeconds = abs(tx.transactionAt - context.smsTimestamp) / 1000L
        val amountDiff = abs(
            toRial(tx.amount, tx.amountUnit) - toRial(context.amount, context.amountUnit)
        )
        return timeSeconds * 100_000L + amountDiff
    }

    private suspend fun attach(tx: TransactionEntity, context: SmsContextEntity) {
        val txRial = toRial(tx.amount, tx.amountUnit)
        val contextRial = toRial(context.amount, context.amountUnit)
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

        dao.attachContext(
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
            updatedAt = System.currentTimeMillis()
        )
        contextDao.markMatched(context.id, tx.id)
        SyncScheduler.enqueueNow(appContext)
    }

    private fun toRial(amount: Long, unit: String): Long = when (unit) {
        "RIAL" -> amount
        "TOMAN" -> amount * 10L
        else -> 0L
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
    ) {
        val cleanType = type.takeIf { it == "INCOME" || it == "EXPENSE" || it == "TRANSFER" }
            ?: transaction.type
        val safeType = if (transaction.contextKind == "TRANSFER" || transaction.type == "TRANSFER") {
            transaction.type
        } else {
            cleanType
        }
        val cleanCategory = category.trim().takeIf { it.isNotEmpty() } ?: return
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanUnit = correctedAmountUnit?.takeIf { it == "RIAL" || it == "TOMAN" }
        val syncStatus = nextSyncStatus(transaction)
        dao.updateReview(
            id = transaction.id,
            type = safeType,
            category = if (safeType == "TRANSFER" || transaction.contextKind == "TRANSFER") "انتقال" else cleanCategory,
            note = cleanNote,
            amountUnit = cleanUnit,
            syncStatus = syncStatus,
            updatedAt = System.currentTimeMillis()
        )
        // Transfers never split: the whole amount moved between accounts.
        val safeSplits = if (safeType == "EXPENSE" && transaction.contextKind != "TRANSFER") splits else null
        if (tags != transaction.tags || safeSplits != transaction.splits) {
            dao.updateTagsAndSplits(transaction.id, tags, safeSplits, syncStatus, System.currentTimeMillis())
        }
        scheduleSyncIfNeeded(syncStatus)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        val now = System.currentTimeMillis()
        val syncStatus = nextSyncStatus(transaction)
        dao.softDelete(
            id = transaction.id,
            deletedAt = now,
            syncStatus = syncStatus,
            updatedAt = now
        )
        scheduleSyncIfNeeded(syncStatus)
    }

    suspend fun restoreTransaction(snapshot: TransactionEntity) {
        val now = System.currentTimeMillis()
        val syncStatus = nextSyncStatus(snapshot)
        dao.update(
            snapshot.copy(
                syncStatus = syncStatus,
                updatedAt = now,
                deletedAt = null
            )
        )
        scheduleSyncIfNeeded(syncStatus)
    }

    /**
     * Confirms the parser's suggested category without opening the app (notification
     * action). Returns false when there is nothing to confirm, e.g. the row was already
     * reviewed in the app or has no suggestion.
     */
    suspend fun confirmSuggestion(transactionId: String): Boolean {
        val transaction = dao.findById(transactionId) ?: return false
        val category = transaction.suggestedCategory ?: return false
        if (transaction.status != "PENDING" || transaction.deletedAt != null) return false
        updateTransaction(transaction, transaction.type, category, transaction.suggestedReason)
        learnFromConfirmedEdit(transaction, transaction.type, category, transaction.suggestedReason)
        return true
    }

    suspend fun learnFromConfirmedEdit(
        transaction: TransactionEntity,
        type: String,
        category: String,
        note: String?
    ) {
        // Every confirmation is new evidence for the personal model.
        refreshPendingSuggestions()
        if (type != "EXPENSE" || transaction.contextKind == "TRANSFER") return
        val cleanCategory = category.trim().takeIf { it.isNotEmpty() } ?: return
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val differed = transaction.suggestedCategory != null &&
            transaction.suggestedCategory != cleanCategory
        learningRepo.learnFrom(
            transaction = transaction.copy(type = type),
            category = cleanCategory,
            reason = cleanNote,
            differedFromSuggestion = differed
        )
        SyncScheduler.enqueueNow(appContext)
    }

    private fun nextSyncStatus(transaction: TransactionEntity): String =
        if (transaction.syncStatus == "LOCAL_ONLY" || transaction.source.startsWith("DEBUG")) {
            "LOCAL_ONLY"
        } else {
            "PENDING"
        }

    private fun scheduleSyncIfNeeded(syncStatus: String) {
        if (syncStatus == "PENDING") SyncScheduler.enqueueNow(appContext)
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
            dao.updateSuggestion(tx.id, suggestion.category, suggestion.reason, suggestion.confidence, System.currentTimeMillis())
        }
    }

    /** Re-suggests every pending transaction after the user confirms or corrects one. */
    suspend fun refreshPendingSuggestions() {
        val now = System.currentTimeMillis()
        val history = confirmedHistory()
        val rules = learningRepo.userRules()
        dao.getPendingSince(now - PENDING_REFRESH_DAYS * DAY_MS).forEach { tx ->
            if (tx.type == "TRANSFER" || tx.contextKind == "TRANSFER") return@forEach
            val next = bestSuggestion(tx, history, rules) ?: return@forEach
            if (next.category != tx.suggestedCategory || next.reason != tx.suggestedReason ||
                next.confidence != tx.suggestionConfidence
            ) {
                dao.updateSuggestion(tx.id, next.category, next.reason, next.confidence, now)
            }
        }
    }

    private companion object {
        const val DAY_MS = 24L * 60L * 60L * 1000L
        const val PENDING_REFRESH_DAYS = 120L
        const val PERSONAL_OVERRIDE_CONFIDENCE = 0.6
        /** Widest pairing window, used by loan deposit notices. */
        const val MAX_CONTEXT_WINDOW_MS = 36L * 60L * 60L * 1000L
    }
}
