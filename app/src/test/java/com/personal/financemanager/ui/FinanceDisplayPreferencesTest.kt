package com.personal.financemanager.ui

import android.app.Application
import android.content.Context
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FinanceDisplayPreferencesTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    @Before fun clearBefore() { context.getSharedPreferences("finance_display", Context.MODE_PRIVATE).edit().clear().commit() }
    @After fun clearAfter() = clearBefore()
    @Test fun recreatedPreferencesRestoreBothIndependentDisplayChoices() {
        val value = FinanceDisplaySettings(true, setOf(HomeSection.ACCOUNTS, HomeSection.RECENT))
        FinanceDisplayPreferences(context).save(value)
        assertEquals(value, FinanceDisplayPreferences(context).read())
        val stored = context.getSharedPreferences("finance_display", Context.MODE_PRIVATE).all
        assertEquals(setOf("compact_transactions", "collapsed_home_sections"), stored.keys)
    }
    @Test fun incorrectTypesFallBackToSafeExpandedDefaults() {
        context.getSharedPreferences("finance_display", Context.MODE_PRIVATE).edit()
            .putString("compact_transactions", "invalid").putLong("collapsed_home_sections", 3L).commit()
        assertEquals(FinanceDisplaySettings(), FinanceDisplayPreferences(context).read())
    }
    @Test fun unknownNamesCannotHideReviewOrAlertsAndSavingCopiesTheSet() {
        context.getSharedPreferences("finance_display", Context.MODE_PRIVATE).edit()
            .putStringSet("collapsed_home_sections", setOf("ALERTS", "REVIEW", "GOALS")).commit()
        assertEquals(setOf(HomeSection.GOALS), FinanceDisplayPreferences(context).read().collapsedSections)
        val mutable = mutableSetOf(HomeSection.BUDGETS)
        FinanceDisplayPreferences(context).save(FinanceDisplaySettings(false, mutable))
        mutable.clear()
        assertEquals(setOf(HomeSection.BUDGETS), FinanceDisplayPreferences(context).read().collapsedSections)
    }
}
