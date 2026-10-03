package com.personal.financemanager.ui

import org.junit.Assert.*
import org.junit.Test

class FinanceDisplaySettingsTest {
    @Test fun defaultsShowEverySectionAndDetailedTransactions() {
        val settings = FinanceDisplaySettings()
        assertFalse(settings.compactTransactions)
        assertTrue(HomeSection.entries.all(settings::expanded))
    }
    @Test fun eachSectionCanBeCollapsedAndExpandedIndependently() {
        val before = FinanceDisplaySettings()
        HomeSection.entries.forEach { section ->
            val collapsed = before.toggle(section)
            assertFalse(collapsed.expanded(section))
            assertTrue(HomeSection.entries.filter { it != section }.all(collapsed::expanded))
            assertEquals(before, collapsed.toggle(section))
        }
    }
    @Test fun unknownStoredSectionsAreIgnored() {
        assertEquals(setOf(HomeSection.ACCOUNTS), FinanceDisplaySettings.decode(false,
            setOf("ACCOUNTS", "untrusted", "ALERTS", "REVIEW")).collapsedSections)
    }
    @Test fun densityChoiceDoesNotChangeSectionChoices() {
        val value = FinanceDisplaySettings().toggle(HomeSection.BUDGETS)
        assertEquals(value.collapsedSections, value.copy(compactTransactions = true).collapsedSections)
    }
    @Test fun storedChoicesRoundTripWithoutFinancialData() {
        val value = FinanceDisplaySettings(true, setOf(HomeSection.RECENT, HomeSection.GOALS))
        assertEquals(value, FinanceDisplaySettings.decode(value.compactTransactions, value.collapsedSections.map { it.name }.toSet()))
    }
    @Test fun safetySectionsHaveNoCollapseIdentifier() {
        assertEquals(setOf("ACCOUNTS", "BUDGETS", "UPCOMING", "INSTALLMENTS", "GOALS", "RECENT"), HomeSection.entries.map { it.name }.toSet())
    }
}
