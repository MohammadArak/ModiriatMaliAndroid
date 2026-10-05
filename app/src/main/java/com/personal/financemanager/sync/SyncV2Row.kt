package com.personal.financemanager.sync

import com.personal.financemanager.util.Hashing
import org.json.JSONArray
import org.json.JSONObject

internal data class SyncV2Row(val kind: String, val payload: JSONObject) {
    val id: String get() = payload.getString(if (kind == "budgets") "category" else "id")
    val key: String get() = Hashing.sha256(JSONArray().put(kind).apply {
        when (kind) {
            "transactions" -> put(payload.optString("dedupe_key").takeUnless { it.isBlank() || it == "null" } ?: id)
            "learning_rules" -> { put(payload.getString("match_type")); put(payload.getString("match_value")) }
            else -> put(id)
        }
    }.toString())
    val fingerprint: String get() = Hashing.sha256(canonicalJson(payload))
}

private fun canonicalJson(value: Any?): String = when (value) {
    null, JSONObject.NULL -> "null"
    is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(",", "{", "}") {
        JSONObject.quote(it) + ":" + canonicalJson(value.get(it))
    }
    is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonicalJson(value.get(it)) }
    is Number -> value.toString().toBigDecimal().stripTrailingZeros().toPlainString()
    is Boolean -> value.toString()
    else -> JSONObject.quote(value.toString())
}
