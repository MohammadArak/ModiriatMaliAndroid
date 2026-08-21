package com.personal.financemanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.BudgetRepository
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.LearningRuleRepository
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.FinancialGoalRepository
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternRepository
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.data.WealthRepository
import com.personal.financemanager.sync.ServerPreferences
import com.personal.financemanager.sync.ServerState
import com.personal.financemanager.sync.SyncApiClient
import com.personal.financemanager.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val transactionsRepo = TransactionRepository(application)
    private val patternRepo = SmsPatternRepository(application)
    private val learningRepo = LearningRuleRepository(application)
    private val budgetRepo = BudgetRepository(application)
    private val wealthRepo = WealthRepository(application)
    private val goalRepo = FinancialGoalRepository(application)
    private val serverPrefs = ServerPreferences(application)

    val transactions: StateFlow<List<TransactionEntity>> = transactionsRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pending: StateFlow<List<TransactionEntity>> = transactionsRepo.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val patterns: StateFlow<List<SmsPatternEntity>> = patternRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val learningRules: StateFlow<List<LearningRuleEntity>> = learningRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val budgets: StateFlow<List<BudgetEntity>> = budgetRepo.observeAll()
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

    val snapshot: StateFlow<FinanceSnapshot> = combine(transactions, budgets, wealthItems) { rows, limits, wealth ->
        FinanceAnalytics.build(rows, limits, wealth)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        FinanceAnalytics.build(emptyList(), emptyList(), emptyList())
    )

    val goalPortfolio: StateFlow<GoalPortfolio> = combine(financialGoals, goalMovements, snapshot) { goals, movements, finance ->
        GoalAnalytics.build(goals, movements, finance.incomeToman)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        GoalAnalytics.build(emptyList(), emptyList())
    )

    fun confirm(transaction: TransactionEntity, category: String, reason: String?, amountUnit: String? = null) {
        viewModelScope.launch { transactionsRepo.confirmReview(transaction.id, category, reason, amountUnit) }
    }

    fun acceptSuggestion(transaction: TransactionEntity, amountUnit: String? = null) {
        val category = transaction.suggestedCategory ?: return
        confirm(transaction, category, transaction.suggestedReason, amountUnit)
    }



    fun saveGoal(id: String?, title: String, category: String, targetAmountToman: Long, targetDateAt: Long?, priority: String) {
        viewModelScope.launch {
            goalRepo.saveGoal(id, title, category, targetAmountToman, targetDateAt, priority)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            goalRepo.deleteGoal(id)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun addGoalMovement(goalId: String, amountToman: Long, note: String?) {
        viewModelScope.launch {
            goalRepo.addMovement(goalId, amountToman, note)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun saveWealthItem(
        id: String?,
        kind: String,
        title: String,
        category: String,
        amountToman: Long,
        note: String?,
        includeInNetWorth: Boolean = true
    ) {
        viewModelScope.launch {
            wealthRepo.save(id, kind, title, category, amountToman, note, includeInNetWorth)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun deleteWealthItem(id: String) {
        viewModelScope.launch {
            wealthRepo.delete(id)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun setBudget(category: String, monthlyLimitToman: Long) {
        viewModelScope.launch {
            budgetRepo.set(category, monthlyLimitToman)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun toggleBudget(category: String, enabled: Boolean) {
        viewModelScope.launch {
            budgetRepo.setEnabled(category, enabled)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun deleteBudget(category: String) {
        viewModelScope.launch {
            budgetRepo.delete(category)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun deleteLearningRule(id: String) {
        viewModelScope.launch {
            learningRepo.delete(id)
            SyncScheduler.enqueueNow(getApplication())
        }
    }

    fun addPattern(
        name: String,
        bankName: String,
        action: String,
        senderContains: String?,
        requiredTerms: String,
        amountMarker: String?,
        balanceMarker: String?,
        accountMarker: String?,
        amountUnit: String
    ) {
        viewModelScope.launch {
            patternRepo.add(
                name,
                bankName,
                action,
                senderContains,
                requiredTerms,
                amountMarker,
                balanceMarker,
                accountMarker,
                amountUnit
            )
        }
    }

    fun togglePattern(pattern: SmsPatternEntity, enabled: Boolean) {
        viewModelScope.launch { patternRepo.setEnabled(pattern.id, enabled) }
    }

    fun saveServer(baseUrl: String, apiKey: String) {
        serverPrefs.saveConfig(baseUrl, apiKey)
        SyncScheduler.enqueueNow(getApplication())
    }

    fun syncNow() = SyncScheduler.enqueueNow(getApplication())

    fun testServer(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val state = serverPrefs.snapshot()
            if (!state.configured) {
                return@launch onResult(false, "آدرس سرور و API Key را وارد کن")
            }
            if (!state.baseUrl.startsWith("https://", ignoreCase = true)) {
                return@launch onResult(false, "برای امنیت اطلاعات بانکی، آدرس سرور باید HTTPS باشد")
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { SyncApiClient(state.baseUrl, state.apiKey).authenticatedCheck() }
            }
            onResult(
                result.getOrDefault(false),
                result.exceptionOrNull()?.message
                    ?: if (result.getOrDefault(false)) "اتصال برقرار است" else "پاسخ نامعتبر"
            )
        }
    }
}
