package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SmsPatternRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).smsPatternDao()

    fun observeAll(): Flow<List<SmsPatternEntity>> = dao.observeAll()

    suspend fun add(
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
        val now = System.currentTimeMillis()
        dao.upsert(
            SmsPatternEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                bankName = bankName.trim(),
                enabled = true,
                priority = 100,
                action = action,
                senderContains = senderContains?.trim()?.takeIf { it.isNotBlank() },
                requiredTerms = requiredTerms.trim(),
                amountMarker = amountMarker?.trim()?.takeIf { it.isNotBlank() },
                balanceMarker = balanceMarker?.trim()?.takeIf { it.isNotBlank() },
                accountMarker = accountMarker?.trim()?.takeIf { it.isNotBlank() },
                amountUnit = amountUnit,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun setEnabled(id: String, enabled: Boolean) =
        dao.setEnabled(id, enabled, System.currentTimeMillis())

    suspend fun delete(pattern: SmsPatternEntity) = dao.delete(pattern)
}
