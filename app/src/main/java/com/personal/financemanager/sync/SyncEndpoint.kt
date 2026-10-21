package com.personal.financemanager.sync

import java.net.URI

/** Reject incomplete URLs and credentials/query fragments before saving or sending a key. */
internal fun isValidSyncEndpoint(value: String): Boolean = runCatching {
    val uri = URI(value.trim())
    uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() &&
        uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
        (uri.port == -1 || uri.port in 1..65535)
}.getOrDefault(false)
