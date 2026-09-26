package com.personal.financemanager.ui

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {
    // DecimalFormat is mutable and not thread-safe. Analytics now runs away from
    // the UI thread, so every worker thread gets its own formatter instance.
    private val formatter = ThreadLocal.withInitial {
        DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))
    }

    // Persian typography groups thousands with U+066C (٬), not the Latin comma.
    private fun grouped(value: Long): String =
        checkNotNull(formatter.get()).format(value).replace(',', '\u066C')

    fun display(amount: Long, unit: String): String = when (unit) {
        "RIAL" -> "${toPersianDigits(grouped(amount / 10L))} تومان"
        "TOMAN" -> "${toPersianDigits(grouped(amount))} تومان"
        else -> "${toPersianDigits(grouped(amount))} · واحد نامشخص"
    }

    fun fullToman(amountToman: Long): String =
        "${toPersianDigits(grouped(amountToman))} تومان"

    fun maskedToman(): String = "•••••• تومان"

    fun compactToman(amountToman: Long): String {
        val negative = amountToman < 0L
        val absolute = if (amountToman == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(amountToman)
        val value = when {
            absolute >= 1_000_000_000L -> "${oneDecimal(absolute / 1_000_000_000.0)} میلیارد"
            absolute >= 1_000_000L -> "${oneDecimal(absolute / 1_000_000.0)} میلیون"
            absolute >= 1_000L -> "${oneDecimal(absolute / 1_000.0)} هزار"
            else -> toPersianDigits(absolute.toString())
        }
        return if (negative) signed(SIGN_MINUS, value) else value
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

    const val SIGN_PLUS = "+"
    const val SIGN_MINUS = "−"

    /**
     * Prefixes [sign] so it always renders at the start (right side) of the number in RTL
     * text. Persian digits are bidi-weak, so without the RIGHT-TO-LEFT MARK the sign can
     * jump to the other side depending on surrounding words.
     */
    fun signed(sign: String, value: String): String = "\u200F$sign$value"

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
