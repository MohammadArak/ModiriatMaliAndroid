package com.personal.financemanager.sync

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

internal class SyncHttpException(val status: Int, val response: String) : IllegalStateException("HTTP $status") {
    fun isCode(code: String): Boolean = runCatching { JSONObject(response).optString("detail") == code }.getOrDefault(false)
}

internal class SyncV2Api(private val client: SyncApiClient, private val clientId: String, private val operationScope: String) {
    fun state(): JSONObject {
        val result = client.request("GET", "/api/v2/sync/state")
        check(result.getInt("protocol") == 2) { "سرور باید به نسخهٔ همگام‌سازی جدید ارتقا یابد." }
        return result
    }
    fun pull(dataset: String, cursor: Long): JSONObject = client.request(
        "GET", "/api/v2/sync/pull?dataset_id=${encode(dataset)}&cursor=$cursor&limit=500"
    )
    fun push(dataset: String, rows: List<Pair<SyncV2Row, SyncStateStore.Row>>): JSONObject = client.request(
        "POST", "/api/v2/sync/push", JSONObject().put("client_id", clientId).put("dataset_id", dataset).put(
            "rows", JSONArray().apply { rows.forEach { (row, state) ->
                put(JSONObject().put("kind", row.kind).put("base_revision", state.revision)
                    .put("operation_id", com.personal.financemanager.util.Hashing.sha256("$dataset|$operationScope|${row.key}|${state.revision}|${row.fingerprint}"))
                    .put("client_fingerprint", row.fingerprint).put("payload", row.payload))
            } }
        )
    )
    fun conflicts(afterId: String = ""): JSONObject = client.request(
        "GET", "/api/v2/sync/conflicts?client_id=${encode(clientId)}&after_id=${encode(afterId)}"
    )
    fun conflict(id: String): JSONObject = client.request(
        "GET", "/api/v2/sync/conflicts/${encode(id)}?client_id=${encode(clientId)}"
    )
    fun resolve(dataset: String, conflict: JSONObject, choice: String, local: SyncV2Row): JSONObject = client.request(
        "POST", "/api/v2/sync/conflicts/${encode(conflict.getString("id"))}/resolve",
        JSONObject().put("client_id", clientId).put("dataset_id", dataset).put("choice", choice)
            .put("expected_revision", conflict.getLong("server_revision"))
            .put("client_fingerprint", local.fingerprint)
            .put("operation_id", com.personal.financemanager.util.Hashing.sha256("${conflict.getString("id")}|$choice|${conflict.getLong("server_revision")}|${local.fingerprint}"))
            .put("payload", local.payload)
    )
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
