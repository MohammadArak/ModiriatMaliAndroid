package com.personal.financemanager.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {
    private val formatter = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))

    fun display(amount: Long, unit: String): String = when (unit) {
        "RIAL" -> "${toPersianDigits(formatter.format(amount / 10L))} تومان"
        "TOMAN" -> "${toPersianDigits(formatter.format(amount))} تومان"
        else -> "${toPersianDigits(formatter.format(amount))} · واحد نامشخص"
    }

    fun fullToman(amountToman: Long): String =
        "${toPersianDigits(formatter.format(amountToman))} تومان"

    fun compactToman(amountToman: Long): String = when {
        amountToman >= 1_000_000_000L -> "${oneDecimal(amountToman / 1_000_000_000.0)} میلیارد"
        amountToman >= 1_000_000L -> "${oneDecimal(amountToman / 1_000_000.0)} میلیون"
        amountToman >= 1_000L -> "${oneDecimal(amountToman / 1_000.0)} هزار"
        else -> toPersianDigits(amountToman.toString())
    }

    fun toToman(amount: Long, unit: String): Long = when (unit) {
        "RIAL" -> amount / 10L
        "TOMAN" -> amount
        else -> 0L
    }

    fun percent(value: Double): String =
        "${toPersianDigits(String.format(Locale.US, "%.0f", value))}٪"

    fun oneDecimal(value: Double): String {
        val raw = if (value >= 10 || value % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.1f", value)
        }
        return toPersianDigits(raw)
    }

    fun toPersianDigits(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(if (ch in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[ch - '0'] else ch)
        }
    }

    fun toAsciiDigits(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(
                when (ch) {
                    in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                    in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                    else -> ch
                }
            )
        }
    }

    fun parseTomanInput(value: String): Long? = toAsciiDigits(value)
        .replace(",", "")
        .replace("٬", "")
        .replace(" ", "")
        .trim()
        .takeIf { it.isNotEmpty() }
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
}
