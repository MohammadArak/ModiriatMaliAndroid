package com.personal.financemanager.export

/** Quote RFC 4180 cells and neutralize formulas when opening exported data in Excel. */
internal fun csvCell(value: String): String {
    val formula = value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') ||
        value.firstOrNull() in listOf('\t', '\r', '\n')
    val text = if (formula) "'$value" else value
    return "\"${text.replace("\"", "\"\"")}\""
}
