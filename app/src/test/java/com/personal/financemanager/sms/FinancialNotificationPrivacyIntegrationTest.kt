package com.personal.financemanager.sms

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.personal.financemanager.R
import com.personal.financemanager.data.TransactionEntity
import com.personal.financemanager.security.PrivacyPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import com.personal.financemanager.MainActivity
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class FinancialNotificationPrivacyIntegrationTest {
    private lateinit var context: Context
    private lateinit var manager: NotificationManager
    private lateinit var privacy: PrivacyPreferences

    @Before
    fun setUp() {
        // Each Robolectric test has a different Application; discard the previous
        // process singleton so preference cancellation uses this test's service.
        PrivacyPreferences::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(NotificationManager::class.java)
        manager.cancelAll()
        privacy = PrivacyPreferences.get(context)
        privacy.appLockEnabled = false
        privacy.hideAmounts = false
        NotificationHelper.createChannel(context)
        InstallmentReminderWorker.createChannel(context)
    }

    private fun tx() = TransactionEntity(
        id = "privacy-test", dedupeKey = "k1", type = "EXPENSE", amount = 8_500_000L, amountUnit = "RIAL",
        balanceAfter = null, balanceUnit = null, bankName = "ملت", accountHint = null,
        sender = "s", rawSms = "", transactionAt = 1L, receivedAt = 1L, category = null,
        subcategory = null, note = null, status = "PENDING", source = "SMS", confidence = 1.0,
        syncStatus = "PENDING", merchantName = "رستوران برگ", counterpartyHint = null, contextKind = null,
        contextAmount = null, contextAmountUnit = null, feeAmount = null, suggestedCategory = "خوراک",
        suggestedReason = null, suggestionConfidence = 0.92, createdAt = 1L, updatedAt = 1L, deletedAt = null
    )

    @Test
    fun appLockProducesPublicContentAndOnlyAnOpenAppAction() {
        privacy.appLockEnabled = true
        NotificationHelper.showReviewNotification(context, tx())
        val notice = manager.activeNotifications.single().notification
        assertEquals("تراکنش جدید", notice.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString())
        assertEquals("برای بررسی تراکنش، برنامه را باز کنید", notice.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString())
        assertEquals(1, notice.actions.size)
        assertEquals("بررسی تراکنش", notice.actions.single().title.toString())
        assertEquals(MainActivity::class.java.name, shadowOf(notice.actions.single().actionIntent).savedIntent.component?.className)
    }

    @Test
    fun hideAmountsAlsoRemovesCategoryAndCounterpartyFromNewNotices() {
        privacy.hideAmounts = true
        NotificationHelper.showReviewNotification(context, tx())
        val notice = manager.activeNotifications.single().notification
        assertEquals("تراکنش جدید", notice.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString())
        assertTrue(notice.actions.all { shadowOf(it.actionIntent).savedIntent.component?.className == MainActivity::class.java.name })
    }

    @Test
    fun tighteningPrivacyCancelsOldFinancialNoticesButKeepsUnrelatedNotices() {
        NotificationHelper.showReviewNotification(context, tx())
        manager.notify(200, NotificationCompat.Builder(context, InstallmentReminderWorker.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_finance).setContentTitle("قسط ۸۰۰ تومان").build())
        manager.createNotificationChannel(NotificationChannel("unrelated", "Other", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(300, NotificationCompat.Builder(context, "unrelated")
            .setSmallIcon(R.drawable.ic_stat_finance).setContentTitle("Other").build())
        assertEquals(3, manager.activeNotifications.size)
        privacy.hideAmounts = true
        assertEquals(listOf(300), manager.activeNotifications.map { it.id })
    }
}
