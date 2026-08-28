package com.personal.financemanager.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SmsPatternRepository(context: Context) {
    private val dao = FinanceDatabase.get(context).smsPatternDao()

    fun observeAll(): Flow<List<SmsPatternEntity>> = dao.observeAll()

    suspend fun save(draft: SmsPatternDraft): SmsPatternEntity? {
        if (SmsPatternValidation.error(draft) != null) return null
        val now = System.currentTimeMillis()
        val existing = draft.id?.let { dao.findById(it) }
        val entity = SmsPatternEntity(
            id = existing?.id ?: draft.id ?: UUID.randomUUID().toString(),
            name = draft.name.trim(),
            bankName = draft.bankName.trim(),
            enabled = draft.enabled,
            priority = draft.priority.coerceIn(0, 1_000),
            action = draft.action,
            senderContains = draft.senderContains?.trim()?.takeIf { it.isNotBlank() },
            requiredTerms = draft.requiredTerms.trim(),
            amountMarker = draft.amountMarker?.trim()?.takeIf { it.isNotBlank() },
            balanceMarker = draft.balanceMarker?.trim()?.takeIf { it.isNotBlank() },
            accountMarker = draft.accountMarker?.trim()?.takeIf { it.isNotBlank() },
            amountUnit = draft.amountUnit,
            createdAt = existing?.createdAt ?: draft.createdAt ?: now,
            updatedAt = now
        )
        dao.upsert(entity)
        return entity
    }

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
    ): SmsPatternEntity? = save(
        SmsPatternDraft(
            name = name,
            bankName = bankName,
            action = action,
            senderContains = senderContains,
            requiredTerms = requiredTerms,
            amountMarker = amountMarker,
            balanceMarker = balanceMarker,
            accountMarker = accountMarker,
            amountUnit = amountUnit
        )
    )

    suspend fun setEnabled(id: String, enabled: Boolean) =
        dao.setEnabled(id, enabled, System.currentTimeMillis())

    suspend fun delete(pattern: SmsPatternEntity) = dao.delete(pattern)

    suspend fun restore(pattern: SmsPatternEntity) = dao.upsert(
        pattern.copy(updatedAt = System.currentTimeMillis())
    )
}
