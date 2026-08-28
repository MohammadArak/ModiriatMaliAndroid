package com.personal.financemanager.ui

import com.personal.financemanager.parser.GenericBankSmsParser
import com.personal.financemanager.parser.PatternTestReason
import com.personal.financemanager.parser.SmsProcessingOutcome
import com.personal.financemanager.parser.SmsProcessingReason

private val smsSecurityMarkers = listOf(
    "رمز", "کد تایید", "کد تأیید", "کد فعالسازی", "کد فعال سازی", "کد ورود", "otp"
)

internal enum class SmsLabSampleFilter {
    UNRECOGNIZED,
    RECOGNIZED,
    IGNORED,
    ALL
}

internal fun smsOutcomeLabel(outcome: SmsProcessingOutcome): String = when (outcome) {
    SmsProcessingOutcome.TRANSACTION -> "تراکنش"
    SmsProcessingOutcome.CONTEXT -> "پیام تکمیلی"
    SmsProcessingOutcome.IGNORED -> "نادیده‌گرفته‌شده"
    SmsProcessingOutcome.UNRECOGNIZED -> "نیازمند الگو"
    SmsProcessingOutcome.NOT_FINANCIAL -> "غیرمالی"
}

internal fun smsReasonTitle(reason: SmsProcessingReason): String = when (reason) {
    SmsProcessingReason.BUILT_IN_PATTERN -> "با الگوی داخلی شناسایی شد"
    SmsProcessingReason.CUSTOM_PATTERN -> "با الگوی شخصی شناسایی شد"
    SmsProcessingReason.CONTEXT_MESSAGE -> "پیام تکمیلی خرید یا انتقال است"
    SmsProcessingReason.CUSTOM_IGNORE -> "طبق الگوی شخصی نادیده گرفته شد"
    SmsProcessingReason.SECURITY_CODE -> "پیام امنیتی یا رمز یک‌بارمصرف است"
    SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE -> "پیام بانکی غیرتراکنشی است"
    SmsProcessingReason.EMPTY_MESSAGE -> "متن پیام خالی است"
    SmsProcessingReason.BANK_NOT_FOUND -> "بانک فرستنده تشخیص داده نشد"
    SmsProcessingReason.TYPE_NOT_FOUND -> "برداشت یا واریز بودن پیام مشخص نیست"
    SmsProcessingReason.AMOUNT_NOT_FOUND -> "مبلغ قابل استخراج پیدا نشد"
    SmsProcessingReason.AMOUNT_INVALID -> "مبلغ پیام معتبر نیست"
    SmsProcessingReason.AMOUNT_TOO_SMALL -> "مبلغ پیدا‌شده کمتر از حد امن است"
    SmsProcessingReason.NO_MATCH -> "پیام با الگوهای مالی فعلی تطبیق ندارد"
}

internal fun smsReasonGuidance(reason: SmsProcessingReason): String = when (reason) {
    SmsProcessingReason.BANK_NOT_FOUND -> "در الگوی جدید نام بانک و فرستنده را مشخص کن."
    SmsProcessingReason.TYPE_NOT_FOUND -> "یک عبارت ثابت مثل برداشت، خرید یا واریز را به شرط‌های الگو اضافه کن."
    SmsProcessingReason.AMOUNT_NOT_FOUND -> "کلمه‌ای که دقیقاً قبل از مبلغ می‌آید، مثل «مبلغ» یا «برداشت»، لازم است."
    SmsProcessingReason.AMOUNT_INVALID -> "جای مبلغ و جداکننده‌های عدد را در نمونه بررسی کن."
    SmsProcessingReason.AMOUNT_TOO_SMALL -> "این محدودیت از ثبت کدهای کوتاه و رمزها به‌عنوان تراکنش جلوگیری می‌کند."
    SmsProcessingReason.SECURITY_CODE -> "برای این نوع پیام می‌توان الگوی نادیده‌گرفتن ساخت."
    SmsProcessingReason.NON_FINANCIAL_BANK_MESSAGE -> "این پیام عمداً وارد گزارش مالی نمی‌شود."
    SmsProcessingReason.CUSTOM_IGNORE -> "این رفتار از الگوی شخصی فعال می‌آید."
    SmsProcessingReason.CONTEXT_MESSAGE -> "این پیام برای تشخیص پذیرنده یا مقصد کنار تراکنش اصلی استفاده می‌شود."
    SmsProcessingReason.CUSTOM_PATTERN,
    SmsProcessingReason.BUILT_IN_PATTERN -> "پیام آماده ثبت یا قبلاً ثبت شده است."
    SmsProcessingReason.EMPTY_MESSAGE,
    SmsProcessingReason.NO_MATCH -> "از روی یک نمونه واقعی الگو بساز و نتیجه را پیش از ذخیره آزمایش کن."
}

internal fun smsPatternActionLabel(action: String): String = when (action) {
    "EXPENSE" -> "برداشت"
    "INCOME" -> "واریز"
    "IGNORE" -> "نادیده‌گرفتن"
    else -> action
}

internal fun patternTestReasonTitle(reason: PatternTestReason): String = when (reason) {
    PatternTestReason.MATCHED -> "الگو با نمونه تطبیق دارد"
    PatternTestReason.INVALID_PATTERN -> "اطلاعات الگو کامل نیست"
    PatternTestReason.SENDER_MISMATCH -> "فرستنده تطبیق ندارد"
    PatternTestReason.REQUIRED_TERM_MISSING -> "یکی از عبارت‌های ضروری پیدا نشد"
    PatternTestReason.AMOUNT_MARKER_MISSING -> "کلمه قبل مبلغ مشخص نشده است"
    PatternTestReason.AMOUNT_NOT_FOUND -> "بعد از نشانگر مبلغ، عددی پیدا نشد"
    PatternTestReason.AMOUNT_TOO_SMALL -> "عدد پیدا‌شده برای تراکنش خیلی کوچک است"
}

internal fun maskSensitiveSms(value: String): String {
    val normalized = value.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
    val maskedNumbers = normalized
        .replace(Regex("(?<![\\p{L}\\p{N}])(?:[0-9۰-۹٠-٩][\\s\\-]*){11,18}[0-9۰-۹٠-٩](?![\\p{L}\\p{N}])")) { match ->
            val digits = match.value.filter { it.isDigit() || it in '۰'..'۹' || it in '٠'..'٩' }
            val tail = digits.takeLast(4)
            "•••• •••• •••• $tail"
        }
        .replace(Regex("(?<![\\p{L}\\p{N}])(?:[0-9۰-۹٠-٩][,٬.\\s]?){4,}[0-9۰-۹٠-٩](?![\\p{L}\\p{N}])")) { match ->
            val digits = match.value.filter { it.isDigit() || it in '۰'..'۹' || it in '٠'..'٩' }
            "••••${digits.takeLast(2)}"
        }
    val normalizedForDetection = GenericBankSmsParser.normalizeText(normalized).lowercase()
    return if (smsSecurityMarkers.any(normalizedForDetection::contains)) {
        maskedNumbers.replace(
            Regex("(?<![\\p{L}\\p{N}])[0-9۰-۹٠-٩]{4,8}(?![\\p{L}\\p{N}])"),
            "••••"
        )
    } else {
        maskedNumbers
    }
}

internal fun sampleMatchesFilter(outcome: SmsProcessingOutcome, filter: SmsLabSampleFilter): Boolean = when (filter) {
    SmsLabSampleFilter.UNRECOGNIZED -> outcome == SmsProcessingOutcome.UNRECOGNIZED
    SmsLabSampleFilter.RECOGNIZED -> outcome == SmsProcessingOutcome.TRANSACTION || outcome == SmsProcessingOutcome.CONTEXT
    SmsLabSampleFilter.IGNORED -> outcome == SmsProcessingOutcome.IGNORED
    SmsLabSampleFilter.ALL -> outcome != SmsProcessingOutcome.NOT_FINANCIAL
}
