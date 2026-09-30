package com.personal.financemanager.sync

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SyncWireIdentityTest {
    @Test fun fingerprintIgnoresJsonFieldOrderAndNumericFormatting() {
        val a = SyncV2Row("budgets", JSONObject("{\"category\":\"خوراک\",\"amount\":100,\"enabled\":true}"))
        val b = SyncV2Row("budgets", JSONObject("{\"enabled\":true,\"amount\":100.0,\"category\":\"خوراک\"}"))
        assertEquals(a.fingerprint, b.fingerprint)
    }
    @Test fun contentChangesWithinOneMillisecondRemainDirty() {
        val before = SyncV2Row("budgets", JSONObject().put("category", "خوراک").put("updated_at", 1).put("note", "قبل"))
        val after = SyncV2Row("budgets", JSONObject(before.payload.toString()).put("note", "بعد"))
        assertTrue(SyncRevisionPolicy.isDirty(after.fingerprint, before.fingerprint))
        assertFalse(SyncRevisionPolicy.mayApplyAcknowledgement(after.fingerprint, before.fingerprint))
    }
    @Test fun transactionAliasKeepsTheSameNaturalKey() {
        val a = SyncV2Row("transactions", JSONObject().put("id", "a").put("dedupe_key", "sms"))
        val b = SyncV2Row("transactions", JSONObject().put("id", "b").put("dedupe_key", "sms"))
        assertEquals(a.key, b.key)
        assertNotEquals(a.fingerprint, b.fingerprint)
    }
    @Test fun ruleIdentityCannotCollideAtADelimiterBoundary() {
        val a = SyncV2Row("learning_rules", JSONObject().put("id", "a").put("match_type", "a|b").put("match_value", "c"))
        val b = SyncV2Row("learning_rules", JSONObject().put("id", "b").put("match_type", "a").put("match_value", "b|c"))
        assertNotEquals(a.key, b.key)
    }
    @Test fun differentRecordKindsCannotShareAnOperationalKey() {
        val payload = JSONObject().put("id", "same")
        assertNotEquals(SyncV2Row("financial_goals", payload).key, SyncV2Row("wealth_items", payload).key)
    }
}
