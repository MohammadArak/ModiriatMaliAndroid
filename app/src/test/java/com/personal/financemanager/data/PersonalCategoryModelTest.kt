package com.personal.financemanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PersonalCategoryModelTest {
    private val zone = ZoneId.of("Asia/Tehran")
    private var seq = 0

    private fun at(date: String): Long = LocalDate.parse(date).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun tx(
        amountToman: Long,
        date: String,
        merchant: String? = null,
        category: String? = null,
        status: String = if (category != null) "CONFIRMED" else "PENDING",
        type: String = "EXPENSE",
        account: String = "1234"
    ) = TransactionEntity(
        id = "t${seq++}", dedupeKey = "k$seq", type = type, amount = amountToman, amountUnit = "TOMAN",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = account, sender = "S", rawSms = "",
        transactionAt = at(date), receivedAt = at(date), category = category, subcategory = null, note = null,
        status = status, source = "SMS", confidence = 1.0, syncStatus = "LOCAL_ONLY", merchantName = merchant,
        counterpartyHint = null, contextKind = merchant?.let { "PURCHASE" }, contextAmount = null, contextAmountUnit = null,
        feeAmount = null, suggestedCategory = null, suggestedReason = null, suggestionConfidence = null,
        createdAt = 0, updatedAt = 0, deletedAt = null
    )

    /** The owner's example: same merchant, a 500k monthly instalment versus short rides. */
    private val snappHistory = listOf(
        tx(85_000, "2026-06-03", "اسنپ", "حمل‌ونقل"),
        tx(120_000, "2026-06-11", "اسنپ", "حمل‌ونقل"),
        tx(70_000, "2026-07-02", "اسنپ", "حمل‌ونقل"),
        tx(95_000, "2026-07-19", "اسنپ", "حمل‌ونقل"),
        tx(500_000, "2026-06-05", "اسنپ", "اقساط و بدهی"),
        tx(500_000, "2026-07-05", "اسنپ", "اقساط و بدهی")
    )

    @Test
    fun sameMerchantSplitsByAmountAndRecurrence() {
        val instalment = PersonalCategoryModel.suggest(tx(500_000, "2026-08-05", "اسنپ"), snappHistory, zone)!!
        assertEquals("اقساط و بدهی", instalment.category)
        assertTrue(instalment.reason, instalment.reason.contains("ماهانه"))
        assertTrue(instalment.confidence >= 0.8)

        val ride = PersonalCategoryModel.suggest(tx(90_000, "2026-08-09", "اسنپ"), snappHistory, zone)!!
        assertEquals("حمل‌ونقل", ride.category)
    }

    @Test
    fun oneConfirmationIsEnoughToStartButNotToQuickConfirm() {
        val history = listOf(tx(500_000, "2026-06-05", "اسنپ پی", "اقساط و بدهی"))
        val next = PersonalCategoryModel.suggest(tx(500_000, "2026-07-05", "اسنپ پی"), history, zone)!!
        assertEquals("اقساط و بدهی", next.category)
        assertTrue(next.confidence < 0.8)
    }

    @Test
    fun withdrawalWithoutMerchantMatchesAFixedMonthlyAmountOnTheSameAccount() {
        val history = listOf(
            tx(524_100, "2026-06-27", category = "اقساط و بدهی"),
            tx(524_100, "2026-07-26", category = "اقساط و بدهی"),
            tx(530_000, "2026-07-10", category = "خرید", account = "9999")
        )
        val next = PersonalCategoryModel.suggest(tx(524_100, "2026-08-26"), history, zone)!!
        assertEquals("اقساط و بدهی", next.category)
        // A different amount on the same account says nothing.
        assertNull(PersonalCategoryModel.suggest(tx(210_000, "2026-08-26"), history, zone))
    }

    @Test
    fun ambiguousHistoryAsksInsteadOfGuessing() {
        val history = listOf(
            tx(100_000, "2026-06-01", "فروشگاه نمونه", "خوراک"),
            tx(100_000, "2026-06-10", "فروشگاه نمونه", "خرید")
        )
        assertNull(PersonalCategoryModel.suggest(tx(100_000, "2026-06-20", "فروشگاه نمونه"), history, zone))
    }

    @Test
    fun ignoresPendingOtherTypesAndUnrelatedMerchants() {
        val history = listOf(
            tx(500_000, "2026-06-05", "اسنپ", status = "PENDING"),
            tx(500_000, "2026-06-05", "اسنپ", "حقوق", type = "INCOME"),
            tx(500_000, "2026-06-05", "دیجی کالا", "خرید")
        )
        assertNull(PersonalCategoryModel.suggest(tx(500_000, "2026-07-05", "اسنپ"), history, zone))
    }

    @Test
    fun rankListsBothMeaningsOfASplitMerchant() {
        val history = listOf(
            tx(100_000, "2026-06-01", "فروشگاه نمونه", "خوراک"),
            tx(100_000, "2026-06-10", "فروشگاه نمونه", "خرید")
        )
        val ranked = PersonalCategoryModel.rank(tx(100_000, "2026-06-20", "فروشگاه نمونه"), history, zone)
        assertEquals(setOf("خوراک", "خرید"), ranked.map { it.first }.toSet())
        assertEquals(1.0, ranked.sumOf { it.second }, 1e-9)
    }
}
