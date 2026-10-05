package com.personal.financemanager.ui

import com.personal.financemanager.data.financialRow
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random

class LargeHistoryRegressionTest {
    private val now = SyntheticLargeHistory.now
    private val day = 86_400_000L

    @Test fun anomalyResultsMatchPreviousAlgorithmAcrossRandomHistoriesAndScopes() {
        val zone = ZoneId.systemDefault()
        val monthStart = PersianDateFormatter.monthRange(Instant.ofEpochMilli(now).atZone(zone).toLocalDate())
            .startInclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        repeat(12) { seed ->
            val random = Random(seed)
            val rows = (0 until 600).map { index ->
                val at = now - random.nextInt(280) * day - random.nextInt(5) * 1_000L
                financialRow("$seed-$index", random.nextLong(1, 5_000_000), at).copy(
                    merchantName = listOf(null, "پذیرنده ۱", "پذيرنده 1", "پذیرنده ۲", "Shop  A")[random.nextInt(5)],
                    counterpartyHint = if (index % 7 == 0) "مقصد ${index % 3}" else null,
                    note = if (index % 11 == 0) "یادداشت" else null,
                    category = if (index % 9 == 0) null else "دسته ${index % 5}",
                    suggestedCategory = if (index % 9 == 0) "پیشنهاد" else null,
                    status = if (index % 4 == 0) "PENDING" else "CONFIRMED",
                    amountUnit = if (index % 2 == 0) "RIAL" else "TOMAN",
                    source = if (index % 19 == 0) "DEMO" else "SMS",
                    deletedAt = if (index % 23 == 0) now else null)
            }.shuffled(random)
            for (scope in FinanceReportScope.entries) {
                val visible = rows.filter { !it.source.startsWith("DEMO") && scope.includes(it) }
                val reportRows = TransferReporting.rows(visible, AccountAnalytics.build(visible, now).internalTransfers)
                val expected = Phase8AnomalyReference.detectAnomalies(reportRows, monthStart, now).take(6)
                assertEquals("seed=$seed scope=$scope", expected,
                    FinanceAnalytics.build(rows, nowMillis = now, reportScope = scope).anomalies)
            }
        }
    }

    @Test fun equalTimestampExpensesNeverBecomeEachOthersHistory() {
        val rows = listOf(financialRow("a", 300_000, now - day), financialRow("b", 300_000, now - day),
            financialRow("c", 1_500_000, now), financialRow("d", 2_500_000, now))
            .map { it.copy(merchantName = "پذیرنده", category = "خوراک") }
        val result = FinanceAnalytics.build(rows, nowMillis = now).anomalies
        assertEquals(setOf("c", "d"), result.map { it.transactionId }.toSet())
        assertTrue(result.all { it.baselineToman == 300_000L })
    }

    @Test fun merchantAndCategoryHistoryKeepTheirIndependentTailLimits() {
        val rows = (0 until 30).map { index ->
            financialRow("old-$index", if (index < 18) 2_000_000 else 300_000, now - (31 - index) * day)
                .copy(merchantName = "پذیرنده", category = "خوراک")
        } + financialRow("big", 1_500_000, now).copy(merchantName = "پذیرنده", category = "خوراک")
        val result = FinanceAnalytics.build(rows, nowMillis = now).anomalies.single { it.transactionId == "big" }
        assertEquals(300_000L, result.baselineToman)
        val categoryOnly = rows.map { it.copy(merchantName = null) }
        assertTrue(FinanceAnalytics.build(categoryOnly, nowMillis = now).anomalies.none { it.transactionId == "big" })
    }

    @Test fun transferMatchesAndAccountTotalsMatchPreviousAlgorithmWithAmbiguityAndReuse() {
        repeat(10) { seed ->
            val random = Random(seed)
            val rows = (0 until 240).map { index ->
                val at = now - random.nextInt(4_000) * 60_000L
                val amount = 500_000L + random.nextInt(8) * 10_000
                financialRow("$seed-$index", amount + if (index % 2 == 0) 500 else 0, at).copy(
                    type = if (index % 2 == 0) "EXPENSE" else "INCOME",
                    bankName = "بانک ${index % 3}", accountHint = "${index % 5}",
                    category = if (index % 2 == 0) "انتقال" else "سایر",
                    contextKind = if (index % 2 == 0) "TRANSFER" else null,
                    contextAmount = if (index % 2 == 0) amount else null,
                    contextAmountUnit = "TOMAN", deletedAt = if (index % 31 == 0) now else null)
            }.shuffled(random)
            assertEquals("seed=$seed", Phase8AccountReference.build(rows, now), AccountAnalytics.build(rows, now))
        }
    }

    @Test fun transferWindowIsInclusiveAndAmbiguousEqualAmountsRemainUnmatched() {
        val out = financialRow("out", 500_500, now).copy(category = "انتقال", contextKind = "TRANSFER",
            contextAmount = 500_000, contextAmountUnit = "TOMAN")
        val incoming = financialRow("in", 500_000, now + 600_000).copy(type = "INCOME", bankName = "مقصد")
        assertEquals(1, AccountAnalytics.build(listOf(out, incoming), now).internalTransfers.size)
        assertTrue(AccountAnalytics.build(listOf(out, incoming.copy(transactionAt = now + 600_001)), now).internalTransfers.isEmpty())
        val other = incoming.copy(id = "other", dedupeKey = "other", bankName = "مقصد دوم")
        assertTrue(AccountAnalytics.build(listOf(out, incoming, other), now).internalTransfers.isEmpty())
    }

    @Test fun oldestAndFutureExpensesCannotPolluteAnomalyBaseline() {
        val rows = listOf(financialRow("too-old", 1, now - 241 * day),
            financialRow("future", 1, now + day), financialRow("a", 300_000, now - 2 * day),
            financialRow("b", 300_000, now - day), financialRow("big", 1_500_000, now))
            .map { it.copy(merchantName = "پذیرنده", category = "خوراک") }
        val result = FinanceAnalytics.build(rows, nowMillis = now).anomalies.single()
        assertEquals("big", result.transactionId)
        assertEquals(300_000L, result.baselineToman)
    }
}
