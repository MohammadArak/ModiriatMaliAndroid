package com.personal.financemanager.data

import com.personal.financemanager.parser.SmsProcessingInspection

sealed interface SmsIngestResult {
    val inspection: SmsProcessingInspection

    data class Inserted(
        val transaction: TransactionEntity,
        override val inspection: SmsProcessingInspection
    ) : SmsIngestResult

    data class Duplicate(
        val transaction: TransactionEntity,
        override val inspection: SmsProcessingInspection
    ) : SmsIngestResult

    data class ContextHandled(
        val inserted: Boolean,
        override val inspection: SmsProcessingInspection
    ) : SmsIngestResult

    data class Skipped(
        override val inspection: SmsProcessingInspection
    ) : SmsIngestResult
}
