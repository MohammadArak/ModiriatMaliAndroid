package com.personal.financemanager.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.financemanager.data.SmsPatternEntity
import com.personal.financemanager.data.SmsPatternRepository
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.sync.ServerPreferences
import com.personal.financemanager.sync.ServerState
import com.personal.financemanager.sync.SyncApiClient
import com.personal.financemanager.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val transactionsRepo = TransactionRepository(application)
    private val patternRepo = SmsPatternRepository(application)
    private val serverPrefs = ServerPreferences(application)

    val transactions: StateFlow<List<TransactionEntity>> = transactionsRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pending: StateFlow<List<TransactionEntity>> = transactionsRepo.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val patterns: StateFlow<List<SmsPatternEntity>> = patternRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val serverState: StateFlow<ServerState> = serverPrefs.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), serverPrefs.snapshot())

    val pendingSync: StateFlow<Int> = transactionsRepo.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val snapshot: StateFlow<FinanceSnapshot> = transactions.map(FinanceAnalytics::build)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FinanceAnalytics.build(emptyList()))

    fun confirm(transaction: TransactionEntity, category: String, reason: String?) {
        viewModelScope.launch { transactionsRepo.confirmReview(transaction.id, category, reason) }
    }

    fun acceptSuggestion(transaction: TransactionEntity) {
        val category = transaction.suggestedCategory ?: return
        confirm(transaction, category, transaction.suggestedReason)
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
            patternRepo.add(name, bankName, action, senderContains, requiredTerms, amountMarker, balanceMarker, accountMarker, amountUnit)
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
            if (!state.configured) return@launch onResult(false, "آدرس سرور و API Key را وارد کن")
            val result = withContext(Dispatchers.IO) { runCatching { SyncApiClient(state.baseUrl, state.apiKey).health() } }
            onResult(result.getOrDefault(false), result.exceptionOrNull()?.message ?: if (result.getOrDefault(false)) "اتصال برقرار است" else "پاسخ نامعتبر")
        }
    }
}
