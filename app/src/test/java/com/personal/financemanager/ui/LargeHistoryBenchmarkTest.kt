package com.personal.financemanager.ui

import com.personal.financemanager.data.DuplicateTransactions
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.data.financialRow
import com.personal.financemanager.sms.InboxSms
import com.personal.financemanager.sms.SmsIdentity
import com.personal.financemanager.sms.SmsImportPreview
import com.personal.financemanager.util.Hashing
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Reproducible synthetic JVM workload, not a device/Room/import-throughput benchmark. */
class LargeHistoryBenchmarkTest {
    @Test fun measuresTwentyThousandMessagesAndMultiYearReports() {
        val records = JSONArray()
        fun measure(name: String, block: () -> String) {
            val expected = block() // warm-up, with correctness checks inside each workload
            val times = ArrayList<Double>()
            repeat(3) {
                val start = System.nanoTime()
                val actual = block()
                times += (System.nanoTime() - start) / 1_000_000.0
                assertEquals("Deterministic output: $name", expected, actual)
            }
            records.put(JSONObject().put("case", name).put("rows", 20_000)
                .put("samplesMs", JSONArray(times)).put("medianMs", times.sorted()[1])
                .put("outputSha256", expected))
        }
        val messages = SyntheticLargeHistory.inbox()
        val known = messages.take(1_000).map {
            SmsIdentity.transactionKeys(it.sender, it.body, it.timestamp, it.receivedAt).first()
        }.toSet()
        measure("sms_preview_20000") {
            val report = runBlocking { SmsImportPreview.report(messages, emptyList(), known, 365, false) }
            assertEquals(20_000, report.scanned)
            assertEquals(10_000, report.recognizedTransactions)
            assertEquals(6_000, report.duplicateTransactions)
            assertEquals(4_000, report.newTransactions)
            assertTrue(report.samples.size <= 160)
            assertEquals(1_000, known.size)
            Hashing.sha256(report.toString())
        }
        val years = SyntheticLargeHistory.expenses(1_460)
        for (scope in FinanceReportScope.entries) {
            measure("reports_multiyear_20000_${scope.name.lowercase()}") {
                val result = FinanceAnalytics.build(years, nowMillis = SyntheticLargeHistory.now, reportScope = scope)
                assertEquals(scope, result.reportScope)
                assertEquals(6, result.monthlyTrend.size)
                assertTrue(result.expenseToman > 0L)
                Hashing.sha256(result.toString())
            }
        }
        val dense = SyntheticLargeHistory.expenses(120)
        measure("reports_dense_20000") {
            val result = FinanceAnalytics.build(dense, nowMillis = SyntheticLargeHistory.now)
            assertTrue(result.expenseToman > 0L)
            Hashing.sha256(result.toString())
        }
        val transfers = SyntheticLargeHistory.transfers()
        measure("transfer_pairs_10000") {
            val result = AccountAnalytics.build(transfers, SyntheticLargeHistory.now)
            assertEquals(10_000, result.internalTransfers.size)
            assertEquals(20_000, result.internalTransferTransactionIds.size)
            assertTrue(result.internalTransfers.all { it.feeToman == 500L })
            Hashing.sha256(result.toString())
        }
        measure("duplicate_review_20000") {
            val result = DuplicateTransactions.review(dense)
            assertTrue(result.candidates.size <= 200)
            Hashing.sha256(result.toString())
        }
        val output = File(System.getProperty("largeHistoryReport", "build/reports/large-history/phase9.json"))
        output.parentFile.mkdirs()
        output.writeText(JSONObject().put("syntheticOnly", true).put("deviceAcceptance", false)
            .put("warmups", 1).put("measuredIterations", 3)
            .put("javaVersion", System.getProperty("java.version"))
            .put("os", System.getProperty("os.name")).put("zone", ZoneId.systemDefault().id)
            .put("cases", records).toString(2))
    }
}

internal object SyntheticLargeHistory {
    val now: Long = LocalDate.of(2026, 10, 3).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private const val DAY = 86_400_000L

    fun inbox(): List<InboxSms> {
        val unique = (0 until 5_000).map { index ->
            val sent = now - index * 60_000L
            InboxSms(index.toLong(), "Bank Mellat",
                "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14", sent + 1_000, sent)
        }
        return unique + unique.map { it.copy(id = it.id + 5_000) } +
            (0 until 5_000).map { InboxSms(10_000L + it, "FRIEND", "سلام پیام آزمایشی", now - it * 60_000L, null) } +
            (0 until 5_000).map { InboxSms(15_000L + it, "SERVICE",
                "رسید خرید سرویس\nدرگاه بانک ملت\nمبلغ 850,000 ریال", now - it * 60_000L, null) }
    }

    fun expenses(days: Int): List<TransactionEntity> = (0 until 20_000).map { index ->
        val at = now - index.toLong() * days * DAY / 20_000
        financialRow("synthetic-$index", if (index % 97 == 0) 2_500_000L else 300_000L + index % 11 * 10_000L, at)
            .copy(category = "دسته ${index % 12}", merchantName = "پذیرنده ${index % 80}",
                status = if (index % 4 == 0) "PENDING" else "CONFIRMED", rawSms = "synthetic-$index")
    }

    fun transfers(): List<TransactionEntity> = (0 until 10_000).flatMap { index ->
        val at = now - index * 7_200_000L
        val amount = 500_000L + index % 29 * 10_000L
        listOf(financialRow("out-$index", amount + 500, at).copy(category = "انتقال", contextKind = "TRANSFER",
            contextAmount = amount, contextAmountUnit = "TOMAN", feeAmount = 500),
            financialRow("in-$index", amount, at + 120_000).copy(type = "INCOME", bankName = "مهر ایران", accountHint = "5678"))
    }
}
