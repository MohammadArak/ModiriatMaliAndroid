package com.personal.financemanager.sync

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.util.Hashing
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class SyncApiClient(private val baseUrl: String, private val apiKey: String) {
    data class PullResult(val transactions: List<TransactionEntity>, val nextCursor: Long)
    data class ProfileResult(
        val learningRules: List<LearningRuleEntity>,
        val budgets: List<BudgetEntity>
    )

    fun health(): Boolean = request("GET", "/health", authenticated = false)
        .optBoolean("ok", false)

    fun push(items: List<TransactionEntity>): Int {
        if (items.isEmpty()) return 0
        val body = JSONObject().put(
            "transactions",
            JSONArray().apply { items.forEach { put(it.toServerJson()) } }
        )
        return request("POST", "/api/v1/sync/push", body).getInt("accepted")
    }

    fun pull(updatedAfter: Long, limit: Int = 500): PullResult {
        val response = request(
            "GET",
            "/api/v1/sync/pull?updated_after=$updatedAfter&limit=$limit"
        )
        val rows = response.getJSONArray("transactions")
        val items = buildList {
            for (index in 0 until rows.length()) {
                add(rows.getJSONObject(index).toEntity())
            }
        }
        return PullResult(items, response.optLong("next_cursor", updatedAfter))
    }

    fun pushProfile(
        learningRules: List<LearningRuleEntity>,
        budgets: List<BudgetEntity>
    ): Int {
        val body = JSONObject().apply {
            put(
                "learning_rules",
                JSONArray().apply { learningRules.forEach { put(it.toServerJson()) } }
            )
            put(
                "budgets",
                JSONArray().apply { budgets.forEach { put(it.toServerJson()) } }
            )
        }
        val response = request("POST", "/api/v1/profile/push", body)
        return response.optInt("accepted_rules", 0) + response.optInt("accepted_budgets", 0)
    }

    fun pullProfile(): ProfileResult {
        val response = request("GET", "/api/v1/profile/pull")
        val rulesJson = response.optJSONArray("learning_rules") ?: JSONArray()
        val budgetsJson = response.optJSONArray("budgets") ?: JSONArray()
        val rules = buildList {
            for (index in 0 until rulesJson.length()) {
                add(rulesJson.getJSONObject(index).toLearningRule())
            }
        }
        val budgets = buildList {
            for (index in 0 until budgetsJson.length()) {
                add(budgetsJson.getJSONObject(index).toBudget())
            }
        }
        return ProfileResult(rules, budgets)
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        authenticated: Boolean = true
    ): JSONObject {
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            if (authenticated) setRequestProperty("X-API-Key", apiKey)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }
            }
            val code = connection.responseCode
            val input = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = input?.readUtf8().orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException(
                    "HTTP $code${if (text.isNotBlank()) ": $text" else ""}"
                )
            }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun InputStream.readUtf8(): String =
        BufferedReader(InputStreamReader(this, Charsets.UTF_8)).use { it.readText() }
}

private fun TransactionEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("type", type)
    put("amount", amount)
    put("amount_unit", amountUnit)
    putNullable("balance_after", balanceAfter)
    putNullable("balance_unit", balanceUnit)
    putNullable("bank_name", bankName)
    putNullable("account_hint", accountHint)
    put("sender", sender)
    put("raw_sms", rawSms)
    put("transaction_at", transactionAt)
    put("received_at", receivedAt)
    putNullable("category", category)
    putNullable("subcategory", subcategory)
    putNullable("note", note)
    put("status", status)
    put("source", source)
    put("confidence", confidence)
    putNullable("merchant_name", merchantName)
    putNullable("counterparty_hint", counterpartyHint)
    putNullable("context_kind", contextKind)
    putNullable("context_amount", contextAmount)
    putNullable("context_amount_unit", contextAmountUnit)
    putNullable("fee_amount", feeAmount)
    putNullable("suggested_category", suggestedCategory)
    putNullable("suggested_reason", suggestedReason)
    putNullable("suggestion_confidence", suggestionConfidence)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    put("deleted_at", JSONObject.NULL)
}

private fun LearningRuleEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("match_type", matchType)
    put("match_value", matchValue)
    put("display_value", displayValue)
    put("category", category)
    putNullable("reason", reason)
    put("confirmations", confirmations)
    put("corrections", corrections)
    put("confidence", confidence)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
}

private fun BudgetEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("category", category)
    put("monthly_limit_toman", monthlyLimitToman)
    put("enabled", enabled)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
}

private fun JSONObject.putNullable(key: String, value: Any?) {
    put(key, value ?: JSONObject.NULL)
}

private fun JSONObject.nullableString(key: String): String? =
    if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.nullableLong(key: String): Long? =
    if (isNull(key) || !has(key)) null else getLong(key)

private fun JSONObject.nullableDouble(key: String): Double? =
    if (isNull(key) || !has(key)) null else getDouble(key)

private fun JSONObject.toEntity(): TransactionEntity {
    val sender = nullableString("sender").orEmpty()
    val raw = nullableString("raw_sms").orEmpty()
    val txAt = getLong("transaction_at")
    return TransactionEntity(
        id = getString("id"),
        dedupeKey = Hashing.sha256("$sender|$raw|$txAt"),
        type = getString("type"),
        amount = getLong("amount"),
        amountUnit = getString("amount_unit"),
        balanceAfter = nullableLong("balance_after"),
        balanceUnit = nullableString("balance_unit"),
        bankName = nullableString("bank_name"),
        accountHint = nullableString("account_hint"),
        sender = sender,
        rawSms = raw,
        transactionAt = txAt,
        receivedAt = getLong("received_at"),
        category = nullableString("category"),
        subcategory = nullableString("subcategory"),
        note = nullableString("note"),
        status = getString("status"),
        source = getString("source"),
        confidence = getDouble("confidence"),
        syncStatus = "SYNCED",
        merchantName = nullableString("merchant_name"),
        counterpartyHint = nullableString("counterparty_hint"),
        contextKind = nullableString("context_kind"),
        contextAmount = nullableLong("context_amount"),
        contextAmountUnit = nullableString("context_amount_unit"),
        feeAmount = nullableLong("fee_amount"),
        suggestedCategory = nullableString("suggested_category"),
        suggestedReason = nullableString("suggested_reason"),
        suggestionConfidence = nullableDouble("suggestion_confidence"),
        createdAt = getLong("created_at"),
        updatedAt = getLong("updated_at")
    )
}

private fun JSONObject.toLearningRule(): LearningRuleEntity = LearningRuleEntity(
    id = getString("id"),
    matchType = getString("match_type"),
    matchValue = getString("match_value"),
    displayValue = getString("display_value"),
    category = getString("category"),
    reason = nullableString("reason"),
    confirmations = getInt("confirmations"),
    corrections = getInt("corrections"),
    confidence = getDouble("confidence"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)

private fun JSONObject.toBudget(): BudgetEntity = BudgetEntity(
    category = getString("category"),
    monthlyLimitToman = getLong("monthly_limit_toman"),
    enabled = getBoolean("enabled"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)
