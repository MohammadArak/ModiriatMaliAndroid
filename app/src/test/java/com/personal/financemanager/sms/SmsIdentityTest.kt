package com.personal.financemanager.sms

import com.personal.financemanager.parser.MellatSmsParser
import org.junit.Assert.*
import org.junit.Test

class SmsIdentityTest {
    private val sent = 1_790_000_000_000L
    private val received = sent + 23_456L
    private val sender = "Bank Mellat"
    private val body = "بانک ملت\nحساب 1234567890 برداشت 850,000 مانده 23,410,000 05/07/06-09:14"

    @Test fun mellatBroadcastAndInboxPreviouslyHadDifferentIdentities() {
        assertNotNull(MellatSmsParser.parse(body))
        assertNotEquals(SmsIdentity.transactionKeys(sender, body, sent).single(),
            SmsIdentity.transactionKeys(sender, body, received).single())
        assertEquals(SmsIdentity.transactionKeys(sender, body, sent).single(),
            SmsIdentity.transactionKeys(sender, body, SmsIdentity.sentTimestamp(received, sent)).single())
    }

    @Test fun oldInboxIdentityRemainsRecognizableWithoutChangingItsKey() {
        val before = SmsIdentity.transactionKeys(sender, body, received).single()
        val keys = SmsIdentity.transactionKeys(sender, body, sent, received)
        assertEquals(2, keys.size)
        assertEquals(before, keys.last())
    }

    @Test fun absentZeroOrNegativeSentTimeFallsBackToReceivedTime() {
        listOf(null, 0L, -1L).forEach { assertEquals(received, SmsIdentity.sentTimestamp(received, it)) }
    }

    @Test fun sameAmountAndBodyAtDifferentSentTimesAreDistinct() {
        assertNotEquals(SmsIdentity.transactionKeys(sender, body, sent),
            SmsIdentity.transactionKeys(sender, body, sent + 1000L))
    }

    @Test fun contextUsesTheSameTimestampPolicyButSeparateNamespace() {
        assertEquals(SmsIdentity.contextKeys(sender, body, sent).single(),
            SmsIdentity.contextKeys(sender, body, SmsIdentity.sentTimestamp(received, sent), received).first())
        assertNotEquals(SmsIdentity.transactionKeys(sender, body, sent).first(),
            SmsIdentity.contextKeys(sender, body, sent).first())
    }

    @Test fun identicalTimestampsDoNotCreateAnExtraAlias() {
        assertEquals(1, SmsIdentity.transactionKeys(sender, body, sent, sent).size)
        assertEquals(1, SmsIdentity.contextKeys(sender, body, sent, sent).size)
    }
}
