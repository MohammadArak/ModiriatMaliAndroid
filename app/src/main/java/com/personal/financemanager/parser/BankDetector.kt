package com.personal.financemanager.parser

object BankDetector {
    private val aliases: List<Pair<String, List<String>>> = listOf(
        "ملت" to listOf("بانک ملت", "bank mellat", "bankmellat", "mellat"),
        "ملی" to listOf("بانک ملی", "bank melli", "bankmelli", "melli"),
        "صادرات" to listOf("بانک صادرات", "bsi", "saderat"),
        "تجارت" to listOf("بانک تجارت", "tejarat"),
        "سپه" to listOf("بانک سپه", "sepah"),
        "کشاورزی" to listOf("بانک کشاورزی", "keshavarzi"),
        "مسکن" to listOf("بانک مسکن", "maskan"),
        "رفاه" to listOf("بانک رفاه", "refah"),
        "شهر" to listOf("بانک شهر", "shahr bank", "shahrbank"),
        "پاسارگاد" to listOf("بانک پاسارگاد", "pasargad"),
        "پارسیان" to listOf("بانک پارسیان", "parsian"),
        "سامان" to listOf("بانک سامان", "saman"),
        "اقتصاد نوین" to listOf("اقتصاد نوین", "en bank", "enbank"),
        "آینده" to listOf("بانک آینده", "ayandeh"),
        "دی" to listOf("بانک دی", "day bank", "daybank"),
        "گردشگری" to listOf("بانک گردشگری", "tourism bank"),
        "خاورمیانه" to listOf("بانک خاورمیانه", "middle east bank"),
        "رسالت" to listOf("رسالت", "resalat"),
        "مهر ایران" to listOf("مهر ایران", "mehr iran"),
        "کارآفرین" to listOf("بانک کارآفرین", "karafarin"),
        "سینا" to listOf("بانک سینا", "sina bank"),
        "سرمایه" to listOf("بانک سرمایه", "sarmayeh"),
        "ایران زمین" to listOf("ایران زمین", "iranzamin")
    )

    fun detect(sender: String, body: String): String? {
        val haystack = "${sender.lowercase()} ${body.lowercase()}"
        return aliases.firstOrNull { (_, values) -> values.any { alias -> haystack.contains(alias.lowercase()) } }?.first
    }

    /** A merchant receipt can mention the payment bank without being that bank's ledger SMS. */
    fun detectTransactionBank(sender: String, body: String): String? {
        detect(sender, "")?.let { return it }
        val header = body.trimStart { it.isWhitespace() || it in "*:：-" }.lowercase()
        return aliases.firstOrNull { (_, values) ->
            values.any { value ->
                val alias = value.lowercase()
                header.startsWith(alias) &&
                    (header.length == alias.length || !header[alias.length].isLetterOrDigit())
            }
        }?.first
    }
}
