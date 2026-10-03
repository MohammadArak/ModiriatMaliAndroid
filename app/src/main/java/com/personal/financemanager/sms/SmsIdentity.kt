package com.personal.financemanager.sms

import com.personal.financemanager.util.Hashing

/** The broadcast carries the sent timestamp; inbox DATE is the received timestamp. */
object SmsIdentity {
    fun sentTimestamp(receivedTimestamp: Long, sentTimestamp: Long?): Long =
        sentTimestamp?.takeIf { it > 0L } ?: receivedTimestamp

    /** Keep the original key format and look up pre-fix inbox records without rewriting IDs. */
    fun transactionKeys(sender: String, body: String, timestamp: Long, legacyTimestamp: Long? = null): List<String> =
        timestamps(timestamp, legacyTimestamp).map { Hashing.sha256("$sender|$body|$it") }

    fun contextKeys(sender: String, body: String, timestamp: Long, legacyTimestamp: Long? = null): List<String> =
        timestamps(timestamp, legacyTimestamp).map { Hashing.sha256("CTX|$sender|$body|$it") }

    private fun timestamps(timestamp: Long, legacyTimestamp: Long?) =
        listOfNotNull(timestamp, legacyTimestamp).distinct()
}
