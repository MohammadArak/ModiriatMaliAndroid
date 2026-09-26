package com.personal.financemanager.ui

import kotlin.math.abs

internal fun privateFullToman(amountToman: Long, amountsVisible: Boolean): String =
    if (amountsVisible) MoneyFormatter.fullToman(amountToman) else MoneyFormatter.maskedToman()

internal fun privateCompactToman(amountToman: Long, amountsVisible: Boolean): String =
    if (amountsVisible) "${MoneyFormatter.compactToman(amountToman)} تومان" else MoneyFormatter.maskedToman()

internal fun privateSignedToman(amountToman: Long, amountsVisible: Boolean): String = when {
    !amountsVisible -> MoneyFormatter.maskedToman()
    amountToman < 0L -> MoneyFormatter.signed(MoneyFormatter.SIGN_MINUS, MoneyFormatter.fullToman(abs(amountToman)))
    else -> MoneyFormatter.fullToman(amountToman)
}
