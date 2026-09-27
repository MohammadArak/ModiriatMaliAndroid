package com.personal.financemanager.parser

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.personal.financemanager.data.FinanceDatabase
import com.personal.financemanager.data.TransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Local-only accuracy report over a real SMS export ("SMS Backup & Restore" XML).
 * The export never enters the repository; pass its path explicitly:
 *   ./gradlew :app:testDebugUnitTest --tests '*SmsCorpusReportTest*' -PsmsCorpus=/path/sms.xml
 * The masked report is written to app/build/reports/sms-corpus.txt.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SmsCorpusReportTest {
    private data class Sms(val sender: String, val date: Long, val body: String)

    @Test
    fun report() {
        val path = System.getProperty("smsCorpus").orEmpty()
        assumeTrue(path.isNotBlank() && File(path).exists())
        val messages = load(File(path))
        val out = StringBuilder()
        val outcomes = mutableMapOf<String, Int>()
        val merchants = linkedMapOf<String, MutableList<Long>>()
        messages.forEach { sms ->
            val inspection = SmsProcessingInspector.inspect(sms.sender, sms.body, emptyList())
            val key = "${inspection.outcome}/${inspection.reason}"
            outcomes[key] = (outcomes[key] ?: 0) + 1
            val context = inspection.parsedContext
            val tx = inspection.parsedTransaction
            val detail = when {
                context != null -> {
                    val suggestion = SmartTransactionClassifier.classify(
                        if (context.kind == "TRANSFER") "TRANSFER" else "PURCHASE",
                        context.merchantName,
                        context.counterpartyHint
                    )
                    context.merchantName?.let { merchants.getOrPut(it) { mutableListOf() } += context.amount }
                    "context ${context.kind} merchant=${context.merchantName ?: "-"} amount=${context.amount} ${context.amountUnit} " +
                        "→ ${suggestion?.category ?: "?"} (${suggestion?.confidence ?: "-"})"
                }
                tx != null -> "tx ${tx.type} ${tx.amount} ${tx.amountUnit} bank=${tx.bankName} balance=${tx.balanceAfter != null}"
                else -> ""
            }
            out.appendLine("[${sms.sender}] $key $detail")
            if (inspection.outcome == SmsProcessingOutcome.UNRECOGNIZED) {
                out.appendLine("    body: ${mask(sms.body).replace("\n", " ⏎ ").take(160)}")
            }
        }
        val summary = StringBuilder()
        summary.appendLine("messages=${messages.size}")
        outcomes.entries.sortedByDescending { it.value }.forEach { summary.appendLine("  ${it.key}: ${it.value}") }
        summary.appendLine("merchants (count, amounts in rial):")
        merchants.forEach { (name, amounts) ->
            val s = SmartTransactionClassifier.classify("PURCHASE", name, null)
            summary.appendLine("  $name ×${amounts.size} ${amounts.sorted()} → ${s?.category} ${s?.confidence}")
        }
        summary.append(ingestThroughRepository(messages))
        val report = File("build/reports/sms-corpus.txt")
        report.parentFile.mkdirs()
        report.writeText(summary.toString() + "\n" + out)
        println(summary)
    }

    /** Runs every message through the real ingest path (Room, context pairing, suggestions). */
    private fun ingestThroughRepository(messages: List<Sms>): String = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        // Pairing a context schedules a sync; give WorkManager a synchronous no-op setup.
        runCatching {
            androidx.work.WorkManager.initialize(
                context,
                androidx.work.Configuration.Builder().setExecutor { it.run() }.build()
            )
        }
        val repository = TransactionRepository(context)
        messages.forEach { repository.ingestSmsDetailed(it.sender, it.body, it.date, it.date, scheduleSync = false) }
        val transactions = FinanceDatabase.get(context).transactionDao().observeAll().first()
            .sortedBy { it.transactionAt }
        val out = StringBuilder()
        out.appendLine()
        out.appendLine("transactions=${transactions.size} " +
            "(income=${transactions.count { it.type == "INCOME" }}, expense=${transactions.count { it.type == "EXPENSE" }})")
        out.appendLine("  by bank: " + transactions.groupingBy { it.bankName }.eachCount())
        out.appendLine("  with context: ${transactions.count { it.contextKind != null }}")
        out.appendLine("  with suggestion: ${transactions.count { it.suggestedCategory != null }}")
        out.appendLine("  suggestions: " + transactions.groupingBy { it.suggestedCategory ?: "—" }.eachCount())
        out.appendLine("transaction list (rial):")
        transactions.forEach { tx ->
            out.appendLine("  ${tx.bankName} ${tx.type} ${tx.amount} ctx=${tx.contextKind ?: "-"} " +
                "merchant=${tx.merchantName ?: tx.counterpartyHint ?: "-"} → ${tx.suggestedCategory ?: "?"} " +
                "(${tx.suggestionConfidence ?: "-"}) ${tx.suggestedReason.orEmpty()}")
        }
        out.toString()
    }

    private fun load(file: File): List<Sms> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("sms")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("type") == "1" }
            .map { Sms(it.getAttribute("address"), it.getAttribute("date").toLong(), it.getAttribute("body")) }
            .sortedBy { it.date }
    }

    private fun mask(text: String) = text.replace(Regex("\\d{5,}")) { m ->
        m.value.take(2) + "*".repeat(m.value.length - 4) + m.value.takeLast(2)
    }
}
