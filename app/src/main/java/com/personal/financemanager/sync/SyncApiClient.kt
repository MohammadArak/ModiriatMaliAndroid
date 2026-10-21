package com.personal.financemanager.sync

import com.personal.financemanager.data.BudgetEntity
import com.personal.financemanager.data.LearningRuleEntity
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.WealthItemEntity
import com.personal.financemanager.data.FinancialGoalEntity
import com.personal.financemanager.data.GoalMovementEntity
import com.personal.financemanager.util.Hashing
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class SyncApiClient(baseUrl: String, private val apiKey: String) {
    private val baseUrl = baseUrl.trim().trimEnd('/')

    init {
        require(isValidSyncEndpoint(this.baseUrl)) { "آدرس کامل و معتبر HTTPS سرور را وارد کن" }
    }

    data class PushResult(val accepted: Int, val idAliases: Map<String, String>)
    data class PullResult(
        val transactions: List<TransactionEntity>,
        val nextCursor: Long,
        val nextCursorId: String
    )
    data class ProfileResult(
        val learningRules: List<LearningRuleEntity>,
        val budgets: List<BudgetEntity>,
        val wealthItems: List<WealthItemEntity>,
        val financialGoals: List<FinancialGoalEntity>,
        val goalMovements: List<GoalMovementEntity>
    )

    fun health(): Boolean = request("GET", "/health", authenticated = false)
        .optBoolean("ok", false)

    fun authenticatedCheck(): Boolean = request("GET", "/api/v1/auth/check")
        .optBoolean("ok", false)

    fun push(items: List<TransactionEntity>): PushResult {
        if (items.isEmpty()) return PushResult(0, emptyMap())
        val body = JSONObject().put(
            "transactions",
            JSONArray().apply { items.forEach { put(it.toServerJson()) } }
        )
        val response = request("POST", "/api/v1/sync/push", body)
        val aliasesJson = response.optJSONObject("id_aliases") ?: JSONObject()
        val aliases = buildMap {
            aliasesJson.keys().forEach { key -> put(key, aliasesJson.getString(key)) }
        }
        return PushResult(response.getInt("accepted"), aliases)
    }

    fun pull(updatedAfter: Long, afterId: String = "", limit: Int = 500): PullResult {
        val encodedId = URLEncoder.encode(afterId, StandardCharsets.UTF_8.toString())
        val response = request(
            "GET",
            "/api/v1/sync/pull?updated_after=$updatedAfter&after_id=$encodedId&limit=$limit"
        )
        val rows = response.getJSONArray("transactions")
        val items = buildList {
            for (index in 0 until rows.length()) {
                add(rows.getJSONObject(index).toEntity())
            }
        }
        return PullResult(
            transactions = items,
            nextCursor = response.optLong("next_cursor", updatedAfter),
            nextCursorId = response.optString("next_id", afterId)
        )
    }

    fun pushProfile(
        learningRules: List<LearningRuleEntity>,
        budgets: List<BudgetEntity>,
        wealthItems: List<WealthItemEntity>,
        financialGoals: List<FinancialGoalEntity>,
        goalMovements: List<GoalMovementEntity>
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
            put(
                "wealth_items",
                JSONArray().apply { wealthItems.forEach { put(it.toServerJson()) } }
            )
            put(
                "financial_goals",
                JSONArray().apply { financialGoals.forEach { put(it.toServerJson()) } }
            )
            put(
                "goal_movements",
                JSONArray().apply { goalMovements.forEach { put(it.toServerJson()) } }
            )
        }
        val response = request("POST", "/api/v1/profile/push", body)
        return response.optInt("accepted_rules", 0) +
            response.optInt("accepted_budgets", 0) +
            response.optInt("accepted_wealth_items", 0) +
            response.optInt("accepted_financial_goals", 0) +
            response.optInt("accepted_goal_movements", 0)
    }

    fun pullProfile(): ProfileResult {
        val response = request("GET", "/api/v1/profile/pull")
        val rulesJson = response.optJSONArray("learning_rules") ?: JSONArray()
        val budgetsJson = response.optJSONArray("budgets") ?: JSONArray()
        val wealthJson = response.optJSONArray("wealth_items") ?: JSONArray()
        val goalsJson = response.optJSONArray("financial_goals") ?: JSONArray()
        val movementsJson = response.optJSONArray("goal_movements") ?: JSONArray()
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
        val wealthItems = buildList {
            for (index in 0 until wealthJson.length()) {
                add(wealthJson.getJSONObject(index).toWealthItem())
            }
        }
        val financialGoals = buildList {
            for (index in 0 until goalsJson.length()) add(goalsJson.getJSONObject(index).toFinancialGoal())
        }
        val goalMovements = buildList {
            for (index in 0 until movementsJson.length()) add(movementsJson.getJSONObject(index).toGoalMovement())
        }
        return ProfileResult(rules, budgets, wealthItems, financialGoals, goalMovements)
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        authenticated: Boolean = true
    ): JSONObject {
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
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
    put("dedupe_key", dedupeKey)
    put("type", type)
    put("amount", amount)
    put("amount_unit", amountUnit)
    putNullable("balance_after", balanceAfter)
    putNullable("balance_unit", balanceUnit)
    putNullable("bank_name", bankName)
    putNullable("account_hint", accountHint)
    put("sender", com.personal.financemanager.security.PrivacyRuntime.senderForSync(sender))
    put("raw_sms", com.personal.financemanager.security.PrivacyRuntime.rawSmsForSync(rawSms))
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
    putNullable("tags", tags)
    putNullable("splits", splits)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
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

private fun WealthItemEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("kind", kind)
    put("title", title)
    put("category", category)
    put("amount_toman", amountToman)
    putNullable("note", note)
    put("include_in_net_worth", includeInNetWorth)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
}

private fun FinancialGoalEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("category", category)
    put("target_amount_toman", targetAmountToman)
    putNullable("target_date_at", targetDateAt)
    put("priority", priority)
    put("status", status)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
}

private fun GoalMovementEntity.toServerJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("goal_id", goalId)
    put("amount_toman", amountToman)
    putNullable("note", note)
    put("occurred_at", occurredAt)
    put("created_at", createdAt)
    put("updated_at", updatedAt)
    putNullable("deleted_at", deletedAt)
}

private fun JSONObject.putNullable(key: String, value: Any?) {
    put(key, value ?: JSONObject.NULL)
}

private fun JSONObject.booleanValue(key: String, default: Boolean = false): Boolean {
    if (!has(key) || isNull(key)) return default
    return when (val value = get(key)) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> value.equals("true", ignoreCase = true) || value == "1"
        else -> default
    }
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
        dedupeKey = nullableString("dedupe_key") ?: Hashing.sha256("$sender|$raw|$txAt"),
        type = getString("type"),
        amount = getLong("amount"),
        amountUnit = getString("amount_unit"),
        balanceAfter = nullableLong("balance_after"),
        balanceUnit = nullableString("balance_unit"),
        bankName = nullableString("bank_name"),
        accountHint = nullableString("account_hint"),
        sender = com.personal.financemanager.security.PrivacyRuntime.senderForSync(sender),
        rawSms = com.personal.financemanager.security.PrivacyRuntime.rawSmsForSync(raw),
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
        updatedAt = getLong("updated_at"),
        deletedAt = nullableLong("deleted_at"),
        tags = nullableString("tags"),
        splits = nullableString("splits")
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
    enabled = booleanValue("enabled"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)

private fun JSONObject.toWealthItem(): WealthItemEntity = WealthItemEntity(
    id = getString("id"),
    kind = getString("kind"),
    title = getString("title"),
    category = getString("category"),
    amountToman = getLong("amount_toman"),
    note = nullableString("note"),
    includeInNetWorth = booleanValue("include_in_net_worth"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)

private fun JSONObject.toFinancialGoal(): FinancialGoalEntity = FinancialGoalEntity(
    id = getString("id"),
    title = getString("title"),
    category = getString("category"),
    targetAmountToman = getLong("target_amount_toman"),
    targetDateAt = nullableLong("target_date_at"),
    priority = getString("priority"),
    status = getString("status"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)

private fun JSONObject.toGoalMovement(): GoalMovementEntity = GoalMovementEntity(
    id = getString("id"),
    goalId = getString("goal_id"),
    amountToman = getLong("amount_toman"),
    note = nullableString("note"),
    occurredAt = getLong("occurred_at"),
    createdAt = getLong("created_at"),
    updatedAt = getLong("updated_at"),
    deletedAt = nullableLong("deleted_at")
)
