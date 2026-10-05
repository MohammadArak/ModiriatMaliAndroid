package com.personal.financemanager.ui

import android.content.Context

/** Local display choices only; financial records, raw SMS and report scope never enter this file. */
internal class FinanceDisplayPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("finance_display", Context.MODE_PRIVATE)
    fun read(): FinanceDisplaySettings {
        val compact = try { prefs.getBoolean("compact_transactions", false) } catch (_: ClassCastException) { false }
        val sections = try { prefs.getStringSet("collapsed_home_sections", emptySet()).orEmpty() }
            catch (_: ClassCastException) { emptySet() }
        return FinanceDisplaySettings.decode(compact, sections)
    }
    fun save(value: FinanceDisplaySettings) {
        prefs.edit().putBoolean("compact_transactions", value.compactTransactions)
            .putStringSet("collapsed_home_sections", value.collapsedSections.map { it.name }.toSet()).apply()
    }
}
