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
        account: String = "1234",
        note: String? = null
    ) = TransactionEntity(
        id = "t${seq++}", dedupeKey = "k$seq", type = type, amount = amountToman, amountUnit = "TOMAN",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = account, sender = "S", rawSms = "",
        transactionAt = at(date), receivedAt = at(date), category = category, subcategory = null, note = note,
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
        tx(500_000, "2026-06-05", "اسنپ", "اقساط و بدهی", note = "قسط خرداد"),
        tx(500_000, "2026-07-05", "اسنپ", "اقساط و بدهی", note = "قسط تیر")
    )

    @Test
    fun sameMerchantSplitsByAmountAndRecurrence() {
        val instalment = PersonalCategoryModel.suggest(tx(500_000, "2026-08-05", "اسنپ"), snappHistory, zone)!!
        assertEquals("اقساط و بدهی", instalment.category)
        assertEquals("قسط تیر", instalment.reason)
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
    @Test fun copiesActualPreviousNoteExactlyIncludingWhitespaceAndNewlines() {
        val note = "  قسط ماشین\nشمارهٔ ۲  "
        val old = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = note)
        val next = PersonalCategoryModel.suggest(tx(100_000, "2026-07-10", "نمونه"), listOf(old), zone)!!
        assertEquals(note, next.reason)
        assertTrue(next.confidence < 0.8)
    }
    @Test fun strongestRelevantEvidenceWinsOverWeakerNewerDescription() {
        val strong = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "دقیق")
        val weak = tx(130_000, "2026-07-02", "نمونه", "خوراک", note = "مبلغ متفاوت")
        val target = tx(100_000, "2026-07-10", "نمونه")
        assertEquals("دقیق", PersonalCategoryModel.suggest(target, listOf(weak, strong), zone)!!.reason)
    }
    @Test fun tiedEvidencePrefersMostRecentThenRevisionThenIdRegardlessOfInputOrder() {
        val first = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "قدیمی")
        val later = tx(100_000, "2026-07-02", "نمونه", "خوراک", note = "تازه").copy(id = "z", updatedAt = 5)
        val revision = later.copy(id = "b", note = "اصلاح", updatedAt = 6)
        val stable = revision.copy(id = "a", note = "انتخاب پایدار")
        val target = tx(100_000, "2026-07-10", "نمونه")
        val history = listOf(first, later, revision, stable)
        assertEquals("انتخاب پایدار", PersonalCategoryModel.suggest(target, history, zone)!!.reason)
        assertEquals("انتخاب پایدار", PersonalCategoryModel.suggest(target, history.reversed(), zone)!!.reason)
        assertEquals("اصلاح", PersonalCategoryModel.suggest(target, listOf(first, later, revision), zone)!!.reason)
        assertEquals("تازه", PersonalCategoryModel.suggest(target, listOf(first, later), zone)!!.reason)
    }
    @Test fun noPreviousDescriptionKeepsCategoryButDoesNotInventExplanation() {
        val target = tx(100_000, "2026-07-10", "نمونه")
        val history = listOf(tx(100_000, "2026-07-01", "نمونه", "خوراک"),
            tx(100_000, "2026-07-02", "نمونه", "خوراک", note = " \n "))
        val next = PersonalCategoryModel.suggest(target, history, zone)!!
        assertEquals("خوراک", next.category); assertEquals("", next.reason)
    }
    @Test fun skipsBlankNoteButCopiesNextSupportingNoteWithoutTrimming() {
        val blank = tx(100_000, "2026-07-02", "نمونه", "خوراک", note = " ")
        val valid = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "  خرید خانه  ")
        assertEquals(valid.note, PersonalCategoryModel.suggest(tx(100_000, "2026-07-10", "نمونه"), listOf(blank, valid), zone)!!.reason)
    }
    @Test fun neverCopiesDescriptionFromAnotherCategoryOrUnrelatedTransaction() {
        val history = listOf(
            tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "خرید خانه"),
            tx(100_000, "2026-07-02", "نمونه", "خوراک", note = "خرید خانه"),
            tx(100_000, "2026-07-03", "نمونه", "خرید", note = "دستهٔ دیگر"),
            tx(100_000, "2026-07-04", "بی‌ارتباط", "خوراک", note = "فروشگاه دیگر"))
        val next = PersonalCategoryModel.suggest(tx(100_000, "2026-07-10", "نمونه"), history, zone)!!
        assertEquals("خوراک", next.category); assertEquals("خرید خانه", next.reason)
    }
    @Test fun futureAndUnconfirmedAndDeletedDescriptionsAreNotCopied() {
        val target = tx(100_000, "2026-07-10", "نمونه")
        val valid = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "قبلی")
        val future = tx(100_000, "2026-07-11", "نمونه", "خوراک", note = "آینده")
        val pending = valid.copy(id = "pending", status = "PENDING", note = "بررسی‌نشده")
        val deleted = valid.copy(id = "deleted", deletedAt = 1, note = "حذف‌شده")
        assertEquals("قبلی", PersonalCategoryModel.suggest(target, listOf(future, pending, deleted, valid), zone)!!.reason)
        assertEquals("", PersonalCategoryModel.suggest(target, listOf(future), zone)!!.reason)
    }
    @Test fun sourceSuggestionIsNotSubstitutedForTheUsersActualDescription() {
        val old = tx(100_000, "2026-07-01", "نمونه", "خوراک", note = "متن کاربر")
            .copy(suggestedReason = "متن خودکار")
        assertEquals("متن کاربر", PersonalCategoryModel.suggest(tx(100_000, "2026-07-10", "نمونه"), listOf(old), zone)!!.reason)
    }
}
