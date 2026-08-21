package com.personal.financemanager.data

import android.content.Context
import com.personal.financemanager.parser.BankSmsContextParser
import com.personal.financemanager.parser.CustomSmsPatternParser
import com.personal.financemanager.parser.GenericBankSmsParser
import com.personal.financemanager.parser.PatternDecision
import com.personal.financemanager.parser.SmartTransactionClassifier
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
    ): TransactionEntity? {
        BankSmsContextParser.parse(sender, body)?.let { parsedContext ->
            saveContextAndTryMatch(sender, body, smsTimestamp, parsedContext)
            return null
        }

        val customDecision = CustomSmsPatternParser.evaluate(sender, body, patternDao.getEnabled())
        val parsed = when (customDecision) {
            is PatternDecision.Transaction -> customDecision.parsed
            PatternDecision.Ignore -> return null
            null -> GenericBankSmsParser.parse(sender, body) ?: return null
        }
        val dedupeKey = Hashing.sha256("$sender|$body|$smsTimestamp")
        if (dao.findByDedupeKey(dedupeKey) != null) return null

        val now = System.currentTimeMillis()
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
            rawSms = body,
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
            suggestedCategory = null,
            suggestedReason = null,
            suggestionConfidence = null,
            createdAt = now,
            updatedAt = now,
            deletedAt = null
        )
        val inserted = dao.insert(entity) != -1L
        if (!inserted) return null
        tryMatchTransaction(entity)
        if (scheduleSync) SyncScheduler.enqueueNow(appContext)
        return entity
    }

    private suspend fun saveContextAndTryMatch(
        sender: String,
        body: String,
        smsTimestamp: Long,
        parsed: com.personal.financemanager.parser.ParsedSmsContext
    ) {
        val key = Hashing.sha256("CTX|$sender|$body|$smsTimestamp")
        if (contextDao.findByDedupeKey(key) != null) return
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
            rawSms = body,
            smsTimestamp = smsTimestamp,
            matchedTransactionId = null,
            createdAt = System.currentTimeMillis()
        )
        if (contextDao.insert(context) != -1L) tryMatchContext(context)
    }

    private suspend fun tryMatchTransaction(transaction: TransactionEntity) {
        if (transaction.type != "EXPENSE") return
        val bank = transaction.bankName ?: return
        val window = 10 * 60 * 1000L
        val contexts = contextDao.findUnmatchedNear(
            bankName = bank,
            from = transaction.transactionAt - window,
            to = transaction.transactionAt + window,
            targetTime = transaction.transactionAt
        )
        val best = contexts
            .filter { compatible(transaction, it) }
            .minByOrNull { matchScore(transaction, it) }
            ?: return
        attach(transaction, best)
    }

    private suspend fun tryMatchContext(context: SmsContextEntity) {
        val window = 10 * 60 * 1000L
        val candidates = dao.findExpenseNear(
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

    private fun compatible(tx: TransactionEntity, context: SmsContextEntity): Boolean {
        if (tx.bankName != context.bankName || tx.type != "EXPENSE") return false
        val txRial = toRial(tx.amount, tx.amountUnit)
        val ctxRial = toRial(context.amount, context.amountUnit)
        if (txRial <= 0 || ctxRial <= 0) return false
        val diff = txRial - ctxRial
        return when (context.kind) {
            "PURCHASE" -> abs(diff) <= 1_000L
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
        val personalSuggestion = learningRepo.suggestionFor(enriched)
        val genericSuggestion = SmartTransactionClassifier.classify(
            context.kind,
            context.merchantName,
            context.counterpartyHint
        )
        val suggestion = personalSuggestion ?: genericSuggestion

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
                rawSms = body,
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

    suspend fun confirmReview(id: String, category: String, note: String?, correctedAmountUnit: String? = null) {
        val transaction = dao.findById(id)
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val cleanUnit = correctedAmountUnit?.takeIf { it == "RIAL" || it == "TOMAN" }
        dao.confirmReview(id, category, cleanNote, cleanUnit, System.currentTimeMillis())

        if (transaction != null && transaction.type == "EXPENSE") {
            val differed = transaction.suggestedCategory != null &&
                transaction.suggestedCategory != category
            learningRepo.learnFrom(
                transaction = transaction,
                category = category,
                reason = cleanNote,
                differedFromSuggestion = differed
            )
        }
        SyncScheduler.enqueueNow(appContext)
    }
}
