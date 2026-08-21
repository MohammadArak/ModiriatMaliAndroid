package com.personal.financemanager.sms

import android.content.Context
import android.net.Uri
import com.personal.financemanager.data.TransactionRepository
import com.personal.financemanager.sync.SyncScheduler

object SmsImporter {
    data class Result(val scanned: Int, val imported: Int, val ignored: Int)

    suspend fun importInbox(
        context: Context,
        daysBack: Int = 30,
        maxMessages: Int = 20_000
    ): Result {
        val repo = TransactionRepository(context)
        val uri = Uri.parse("content://sms/inbox")
        val projection = arrayOf("address", "body", "date")
        val since = System.currentTimeMillis() - daysBack.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        var scanned = 0
        var imported = 0

        context.contentResolver.query(
            uri,
            projection,
            "date >= ?",
            arrayOf(since.toString()),
            "date DESC"
        )?.use { cursor ->
            val addressIndex = cursor.getColumnIndexOrThrow("address")
            val bodyIndex = cursor.getColumnIndexOrThrow("body")
            val dateIndex = cursor.getColumnIndexOrThrow("date")
            while (cursor.moveToNext() && scanned < maxMessages) {
                scanned++
                val sender = cursor.getString(addressIndex).orEmpty()
                val body = cursor.getString(bodyIndex).orEmpty()
                val date = cursor.getLong(dateIndex)
                val saved = repo.ingestSms(
                    sender = sender,
                    body = body,
                    smsTimestamp = date,
                    source = "SMS_IMPORT",
                    scheduleSync = false
                )
                if (saved != null) imported++
            }
        }
        if (imported > 0) SyncScheduler.enqueueNow(context)
        return Result(scanned, imported, scanned - imported)
    }
}
