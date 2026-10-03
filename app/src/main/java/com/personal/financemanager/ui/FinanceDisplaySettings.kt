package com.personal.financemanager.ui

internal enum class HomeSection { ACCOUNTS, BUDGETS, UPCOMING, INSTALLMENTS, GOALS, RECENT }

internal data class FinanceDisplaySettings(
    val compactTransactions: Boolean = false,
    val collapsedSections: Set<HomeSection> = emptySet()
) {
    fun expanded(section: HomeSection) = section !in collapsedSections
    fun toggle(section: HomeSection) = copy(collapsedSections =
        if (expanded(section)) collapsedSections + section else collapsedSections - section)

    companion object {
        fun decode(compact: Boolean, sections: Set<String>) = FinanceDisplaySettings(compact,
            HomeSection.entries.filter { it.name in sections }.toSet())
    }
}
