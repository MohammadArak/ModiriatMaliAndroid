package com.personal.financemanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.BudgetRepository
import com.personal.financemanager.data.BudgetUndoReceipt
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.LearningRuleRepository
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.InstallmentPlanRule
import com.personal.financemanager.data.InstallmentPlanStore
import com.personal.financemanager.data.FinancialGoalRepository
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.GoalUndoReceipt
import com.personal.financemanager.data.SmsPatternDraft
import com.personal.financemanager.data.SmsPatternUndoReceipt
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternRepository
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.data.WealthRepository
import com.personal.financemanager.data.WealthUndoReceipt
import com.personal.financemanager.sync.ServerPreferences
import com.personal.financemanager.sync.ServerState
import com.personal.financemanager.sync.SyncApiClient
import com.personal.financemanager.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val displayPreferences = FinanceDisplayPreferences(application)
    private val _displaySettings = MutableStateFlow(displayPreferences.read())
    val displaySettings = _displaySettings.asStateFlow()
    fun setCompactTransactions(compact: Boolean) = saveDisplaySettings(_displaySettings.value.copy(compactTransactions = compact))
    fun toggleHomeSection(section: HomeSection) = saveDisplaySettings(_displaySettings.value.toggle(section))
    private fun saveDisplaySettings(next: FinanceDisplaySettings) {
        displayPreferences.save(next)
        _displaySettings.value = next
    }
    private val transactionsRepo = TransactionRepository(application)
    val syncSchedulingRetryNeeded = combine(transactionsRepo.syncSchedulingRetryNeeded, SyncScheduler.schedulingState) {
        localRetry, scheduling -> localRetry || scheduling.retryNeeded
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val _syncSchedulingBusy = MutableStateFlow(false)
    val syncSchedulingBusy = combine(_syncSchedulingBusy, SyncScheduler.schedulingState) {
        localBusy, scheduling -> localBusy || scheduling.requesting
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun retrySyncScheduling() {
        if (_syncSchedulingBusy.value || SyncScheduler.schedulingRequesting) return
        _syncSchedulingBusy.value = true
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) {
                SyncScheduler.retryScheduling(getApplication()) {
                    transactionsRepo.retrySyncScheduling()
                }
            } }
            finally { _syncSchedulingBusy.value = false }
        }
    }
    private val patternRepo = SmsPatternRepository(application)
    private val learningRepo = LearningRuleRepository(application)
    private val budgetRepo = BudgetRepository(application)
    private val wealthRepo = WealthRepository(application)
    private val goalRepo = FinancialGoalRepository(application)
    private val serverPrefs = ServerPreferences(application)
    private val installmentPlans = InstallmentPlanStore(application)
    private val duplicateReviews = com.personal.financemanager.data.DuplicateReviewStore(application)
    private val _duplicateBusy = MutableStateFlow(false)
    val duplicateBusy = _duplicateBusy.asStateFlow()
    val lastDeletion = transactionsRepo.observeLastDeletion()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _unknownLimit = MutableStateFlow(100)
    val unknownSms = _unknownLimit.flatMapLatest { transactionsRepo.observeUnknownSms(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val unknownSmsCount = transactionsRepo.observeUnknownSmsCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    fun loadMoreUnknownSms() { _unknownLimit.value = (_unknownLimit.value + 100).coerceAtMost(20_000) }
    suspend fun retryUnknownSms(key: String) = withContext(Dispatchers.IO) { transactionsRepo.retryUnknownSms(key) }
    suspend fun dismissUnknownSms(key: String) = withContext(Dispatchers.IO) { transactionsRepo.dismissUnknownSms(key) }

    private val _installmentReminders = MutableStateFlow(installmentPlans.remindersEnabled)
    val installmentReminders: StateFlow<Boolean> = _installmentReminders.asStateFlow()

    fun setInstallmentReminders(enabled: Boolean) {
        installmentPlans.remindersEnabled = enabled
        _installmentReminders.value = enabled
    }

    fun setInstallmentTotal(seriesId: String, total: Int?, title: String = "", done: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val saved = learningRepo.saveInstallmentTotal(seriesId, total, title)
            if (saved) SyncScheduler.enqueueNow(getApplication())
            done(saved)
        }
    }

    fun moveInstallmentPayments(seriesId: String, ids: Set<String>, destinationId: String?, total: Int?, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val moved = learningRepo.moveInstallmentPayments(seriesId, ids, destinationId, total)
            if (moved) SyncScheduler.enqueueNow(getApplication())
            done(moved)
        }
    }

    fun assignLegacyInstallmentTotal(seriesId: String, legacyId: String, total: Int?, title: String, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = learningRepo.assignLegacyInstallmentTotal(seriesId, legacyId, total, title)
            if (saved) SyncScheduler.enqueueNow(getApplication())
            done(saved)
        }
    }

    init {
        // Suggestions stored by an older app version (or before recent confirmations) are
        // recomputed once per launch so pending items reflect the current model.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { transactionsRepo.refreshPendingSuggestions() }
            // One-time move of plan lengths from device prefs into synced rules.
            runCatching {
                val legacy = installmentPlans.legacyTotals()
                if (legacy.isNotEmpty()) {
                    legacy.forEach { (id, total) -> learningRepo.setInstallmentTotal(id, total, "") }
                    installmentPlans.clearLegacyTotals()
                }
            }
        }
    }

    val transactions: StateFlow<List<TransactionEntity>> = transactionsRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pending: StateFlow<List<TransactionEntity>> = transactionsRepo.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val duplicateReport = combine(transactions, duplicateReviews.keptBoth) { rows, decisions ->
        com.personal.financemanager.data.DuplicateTransactions.review(rows, decisions)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
        com.personal.financemanager.data.DuplicateReviewReport(emptyList(), false))

    fun keepBothDuplicates(candidate: com.personal.financemanager.data.DuplicateCandidate, done: (Boolean) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { duplicateReviews.keepBoth(candidate) }
                done(true)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { done(false) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun resetDuplicateReviews(done: (Boolean) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { duplicateReviews.reset() }; done(true) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { done(false) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun removeReviewedDuplicate(candidate: com.personal.financemanager.data.DuplicateCandidate, removeId: String,
        done: (com.personal.financemanager.data.DuplicateDeleteResult?) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { transactionsRepo.deleteReviewedDuplicate(candidate, removeId) }
                done(result)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { done(null) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun undoLastDuplicateDeletion(done: (Boolean) -> Unit) {
        val receipt = lastDeletion.value ?: return
        undoDeletion(receipt, done)
    }

    fun undoDeletion(receipt: com.personal.financemanager.data.DuplicateDeleteReceipt, done: (Boolean) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try {
                val restored = withContext(Dispatchers.IO) { transactionsRepo.undoDuplicateDeletion(receipt) }
                done(restored)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { done(false) }
            finally { _duplicateBusy.value = false }
        }
    }

    val patterns: StateFlow<List<SmsPatternEntity>> = patternRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val allRules = learningRepo.observeAll()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            combine(transactionsRepo.observeAll(), allRules) { _, _ -> Unit }.collect {
                learningRepo.reconcileInstallments()
            }
        }
    }

    val installments: StateFlow<List<InstallmentSeries>> = combine(transactions, allRules) { rows, rules ->
        InstallmentTracker.build(rows, InstallmentPlanRule.totals(rules), InstallmentPlanRule.bindings(rules))
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Rules shown to the user; instalment-plan lengths are stored alongside but are not rules. */
    val learningRules: StateFlow<List<LearningRuleEntity>> = allRules
        .map { rules -> rules.filterNot(InstallmentPlanRule::isPlan) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val installmentTotals: StateFlow<Map<String, Int>> = allRules
        .map(InstallmentPlanRule::totals)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val legacyInstallmentTotals: StateFlow<Map<String, Int>> = allRules.map(InstallmentPlanRule::legacyTotals)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val budgets: StateFlow<List<BudgetEntity>> = budgetRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val allBudgets: StateFlow<List<BudgetEntity>> = budgetRepo.observeAllIncludingDeleted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val wealthItems: StateFlow<List<WealthItemEntity>> = wealthRepo.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val financialGoals: StateFlow<List<FinancialGoalEntity>> = goalRepo.observeGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goalMovements: StateFlow<List<GoalMovementEntity>> = goalRepo.observeMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val serverState: StateFlow<ServerState> = serverPrefs.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), serverPrefs.snapshot())

    val pendingSync: StateFlow<Int> = transactionsRepo.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val snapshot: StateFlow<FinanceSnapshot> = combine(
        transactions, allBudgets, wealthItems, allRules
    ) { rows, limits, wealth, rules ->
        FinanceAnalytics.build(rows, limits, wealth, installmentTotals = InstallmentPlanRule.totals(rules),
            installmentBindings = InstallmentPlanRule.bindings(rules))
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        FinanceAnalytics.build(emptyList(), emptyList(), emptyList())
    )

    private val _reportScope = MutableStateFlow(FinanceReportScope.ALL_RECORDED)

    fun setReportScope(scope: FinanceReportScope) { _reportScope.value = scope }

    /** The default reuses the existing calculation; the optional lens runs off the UI thread. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val reportSnapshot: StateFlow<FinanceSnapshot> = _reportScope
        .flatMapLatest { scope ->
            if (scope == FinanceReportScope.ALL_RECORDED) snapshot
            else combine(transactions, allBudgets, wealthItems, allRules) { rows, limits, wealth, rules ->
                FinanceAnalytics.build(rows, limits, wealth,
                    installmentTotals = InstallmentPlanRule.totals(rules),
                    installmentBindings = InstallmentPlanRule.bindings(rules), reportScope = scope)
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
            FinanceAnalytics.build(emptyList()))

    val goalPortfolio: StateFlow<GoalPortfolio> = combine(financialGoals, goalMovements, snapshot) { goals, movements, finance ->
        GoalAnalytics.build(goals, movements, finance.incomeToman)
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        GoalAnalytics.build(emptyList(), emptyList())
    )

    fun updateTransaction(
        transaction: TransactionEntity,
        type: String,
        category: String,
        reason: String?,
        amountUnit: String? = null,
        tags: String? = transaction.tags,
        splits: String? = transaction.splits,
        onComplete: (com.personal.financemanager.data.TransactionEditResult?) -> Unit
    ) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    transactionsRepo.updateTransaction(transaction, type, category, reason, amountUnit, tags, splits)
                }
                onComplete(result)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { onComplete(null) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun acceptSuggestion(
        transaction: TransactionEntity,
        amountUnit: String? = null,
        onComplete: (com.personal.financemanager.data.TransactionEditResult?) -> Unit
    ) {
        val category = transaction.suggestedCategory ?: return
        updateTransaction(
            transaction = transaction,
            type = transaction.type,
            category = category,
            reason = transaction.suggestedReason,
            amountUnit = amountUnit,
            onComplete = onComplete
        )
    }

    fun deleteTransaction(transaction: TransactionEntity,
        onComplete: (com.personal.financemanager.data.TransactionDeleteResult?) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { transactionsRepo.deleteTransaction(transaction) }
                onComplete(result)
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { onComplete(null) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun undoTransactionEdit(receipt: com.personal.financemanager.data.TransactionEditReceipt, done: (Boolean) -> Unit) {
        if (_duplicateBusy.value) return
        _duplicateBusy.value = true
        viewModelScope.launch {
            try { done(withContext(Dispatchers.IO) { transactionsRepo.undoTransactionEdit(receipt) }) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { done(false) }
            finally { _duplicateBusy.value = false }
        }
    }

    fun learnFromTransactionEdit(receipt: com.personal.financemanager.data.TransactionEditReceipt) {
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { transactionsRepo.learnFromConfirmedEdit(receipt) } }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { /* A learning failure must not falsely report that the financial save failed. */ }
        }
    }

    fun saveGoal(
        expected: FinancialGoalEntity?, title: String, category: String, targetAmountToman: Long,
        targetDateAt: Long?, priority: String, onComplete: (GoalUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val receipt = goalRepo.saveGoalWithUndo(expected, title, category, targetAmountToman, targetDateAt, priority)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun setGoalStatus(goal: FinancialGoalEntity, status: String, onComplete: (GoalUndoReceipt?) -> Unit = {}) {
        viewModelScope.launch {
            val receipt = goalRepo.setStatusWithUndo(goal, status)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun deleteGoal(goal: FinancialGoalEntity, onComplete: (GoalUndoReceipt?) -> Unit = {}) {
        viewModelScope.launch {
            val receipt = goalRepo.deleteGoalWithUndo(goal)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun addGoalMovement(goal: FinancialGoalEntity, amountToman: Long, note: String?,
        onComplete: (GoalUndoReceipt?) -> Unit = {}) {
        viewModelScope.launch {
            val receipt = goalRepo.addMovementWithUndo(goal, amountToman, note)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun deleteGoalMovement(movement: GoalMovementEntity, onComplete: (GoalUndoReceipt?) -> Unit = {}) {
        viewModelScope.launch {
            val receipt = goalRepo.deleteMovementWithUndo(movement)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun restoreGoal(receipt: GoalUndoReceipt, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val restored = goalRepo.undo(receipt) != null
            if (restored) SyncScheduler.enqueueNow(getApplication())
            onComplete(restored)
        }
    }

    fun saveWealthItem(
        expected: WealthItemEntity?,
        kind: String,
        title: String,
        category: String,
        amountToman: Long,
        note: String?,
        includeInNetWorth: Boolean = true,
        onComplete: (WealthUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val receipt = wealthRepo.saveWithUndo(expected, kind, title, category, amountToman, note, includeInNetWorth)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun deleteWealthItem(item: WealthItemEntity, onComplete: (WealthUndoReceipt?) -> Unit = {}) {
        viewModelScope.launch {
            val receipt = wealthRepo.deleteWithUndo(item)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun restoreWealthItem(receipt: WealthUndoReceipt, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val restored = wealthRepo.undo(receipt)
            if (restored != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(restored != null)
        }
    }

    fun setBudget(
        category: String,
        monthlyLimitToman: Long,
        expected: BudgetEntity?,
        onComplete: (BudgetUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val receipt = budgetRepo.setWithUndo(category, monthlyLimitToman, expected)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun toggleBudget(
        budget: BudgetEntity,
        enabled: Boolean,
        onComplete: (BudgetUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val receipt = budgetRepo.setEnabledWithUndo(budget, enabled)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun deleteBudget(
        budget: BudgetEntity,
        onComplete: (BudgetUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val receipt = budgetRepo.deleteWithUndo(budget)
            if (receipt != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(receipt)
        }
    }

    fun restoreBudget(receipt: BudgetUndoReceipt, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val restored = budgetRepo.undo(receipt)
            if (restored != null) SyncScheduler.enqueueNow(getApplication())
            onComplete(restored != null)
        }
    }

    fun saveUserRule(
        merchantContains: String,
        minToman: Long?,
        maxToman: Long?,
        category: String,
        expected: com.personal.financemanager.data.LearningRuleEntity? = null,
        onComplete: (com.personal.financemanager.data.LearningRuleUndoReceipt?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val label = com.personal.financemanager.data.UserCategoryRule.describe(merchantContains, minToman, maxToman) {
                MoneyFormatter.fullToman(it)
            } + " ← $category"
            val receipt = try {
                learningRepo.saveUserRuleWithUndo(expected, merchantContains, minToman, maxToman, category, label)
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { null }
            if (receipt != null) afterLearningRuleCommit()
            onComplete(receipt)
        }
    }

    fun deleteLearningRule(
        rule: LearningRuleEntity,
        onComplete: (com.personal.financemanager.data.LearningRuleUndoReceipt?) -> Unit
    ) {
        viewModelScope.launch {
            val receipt = try { learningRepo.deleteWithUndo(rule) }
            catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { null }
            if (receipt != null) afterLearningRuleCommit()
            onComplete(receipt)
        }
    }

    fun restoreLearningRule(
        receipt: com.personal.financemanager.data.LearningRuleUndoReceipt,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val restored = try { learningRepo.undo(receipt) }
            catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { false }
            if (restored) afterLearningRuleCommit()
            onComplete(restored)
        }
    }

    /** A refresh/scheduling failure cannot turn an already committed rule change into a failed save. */
    private suspend fun afterLearningRuleCommit() {
        try { withContext(Dispatchers.IO) { transactionsRepo.refreshPendingSuggestions() } }
        catch (error: kotlinx.coroutines.CancellationException) { throw error }
        catch (_: Exception) { /* Durable intent remains; never repeat the rule mutation. */ }
        try { SyncScheduler.enqueueNow(getApplication()) }
        catch (error: kotlinx.coroutines.CancellationException) { throw error }
        catch (_: Exception) { /* Durable intent remains for startup/explicit recovery. */ }
    }

    fun savePattern(expected: SmsPatternEntity?, draft: SmsPatternDraft, onComplete: (SmsPatternUndoReceipt?) -> Unit) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { patternRepo.saveWithUndo(expected, draft) }
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { null }
            onComplete(result)
        }
    }

    fun togglePattern(pattern: SmsPatternEntity, enabled: Boolean, onComplete: (SmsPatternUndoReceipt?) -> Unit) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { patternRepo.setEnabledWithUndo(pattern, enabled) }
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { null }
            onComplete(result)
        }
    }

    fun deletePattern(pattern: SmsPatternEntity, onComplete: (SmsPatternUndoReceipt?) -> Unit) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { patternRepo.deleteWithUndo(pattern) }
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { null }
            onComplete(result)
        }
    }

    fun restorePattern(receipt: SmsPatternUndoReceipt, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { patternRepo.undo(receipt) }
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { false }
            onComplete(result)
        }
    }

    fun saveServer(baseUrl: String, apiKey: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        changeServerSettings("تنظیمات سرور ذخیره شد", onResult) {
            serverPrefs.saveConfig(baseUrl, apiKey)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun clearServer(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        changeServerSettings("اتصال سرور پاک شد", onResult) { serverPrefs.clearConfig() }
    }

    private fun changeServerSettings(message: String, onResult: (Boolean, String) -> Unit, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                onResult(true, message)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                onResult(false, "ذخیرهٔ تنظیمات انجام نشد؛ دوباره تلاش کنید.")
            } catch (_: LinkageError) {
                onResult(false, "باز کردن پایگاه دادهٔ رمزگذاری‌شده ممکن نشد.")
            }
        }
    }

    fun syncNow() = retrySyncScheduling()

    fun testServer(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val state = serverPrefs.snapshot()
            if (!state.configured) {
                return@launch onResult(false, "آدرس سرور و API Key را وارد کن")
            }
            if (!state.baseUrl.startsWith("https://", ignoreCase = true)) {
                return@launch onResult(false, "برای امنیت اطلاعات بانکی، آدرس سرور باید HTTPS باشد")
            }
            try {
                val ok = withContext(Dispatchers.IO) {
                    SyncApiClient(state.baseUrl, state.apiKey).supportsRevisionSync()
                }
                onResult(ok, if (ok) "اتصال برقرار است" else "پاسخ نامعتبر")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onResult(false, com.personal.financemanager.sync.SyncV2Coordinator.errorMessage(error))
            }
        }
    }
}
