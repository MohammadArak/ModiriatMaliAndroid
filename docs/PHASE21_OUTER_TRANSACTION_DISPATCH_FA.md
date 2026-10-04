# مرحلهٔ ۲۱ — تراکنش بیرونی و ارسال پس از ذخیرهٔ موفق

در API قبلی، خروج از تراکنش داخلی repository ممکن بود هنوز در تراکنش caller باشد. enqueue پیش از commit بیرونی می‌توانست درخواست برای اطلاعاتی بسازد که بعداً rollback می‌شوند.

مسیر جدید عمومی `FinanceDatabase.withFinancialTransaction { ... }` مالک تراکنش بیرونی است. repositoryهای TransactionRepository و nesting همین مسیر، درخواست‌های scheduling را در context همان database نگه می‌دارند؛ پس از بازگشت موفق Room و بیرون از قفل/context، هر درخواست مستقل ارسال می‌شود. coalescing یا تغییر سیاست WorkManager اضافه نشده است. ordinary scheduling exception همچنان نتیجهٔ مالی commit‌شده را تغییر نمی‌دهد؛ cancellation و Error پنهان نمی‌شوند. بعد از commit، توقف process یا cancellation پیش از dispatch ممکن است درخواست را از دست بدهد؛ رکوردهای PENDING جداگانه پایدارند. این hook outbox پایدار نیست.

مثال:
```kotlin
database.withFinancialTransaction {
    repository.ingestSmsDetailed(sender, body, time)
    database.withFinancialTransaction {
        repository.ingestSmsDetailed(otherSender, otherBody, otherTime)
    }
}
```

در هر سطح از همین مالک استفاده شود. raw Room.withTransaction، beginTransaction، DAO مستقیم و raw nesting داخل مالک، قرارداد hook را ندارند. ورود از raw transaction به عملیات حفاظت‌شده روی thread اصلی تراکنش پیش از write رد می‌شود؛ برای dispatcher جابه‌جاشده probe عمومی SELECT 1 روی IO، guard داخلی Room را از طریق API عمومی فعال می‌کند. از API restricted، reflection یا thread-local داخلی Room استفاده نمی‌شود. probe دادهٔ مالی/کاربر نمی‌خواند ولی یک query سبک به شروع مالک مستقل اضافه می‌کند. schema10، SQLCipher configuration و API server تغییر نکرده‌اند.

مالک context یک‌بارمصرف و مخصوص همان FinanceDatabase instance است. owner بسته‌شده یا database متفاوت، پیش از نوشتن رد می‌شود. failure/cancellation/Error مالک nested، حتی اگر caller آن را catch کند، outer را rollback-only می‌کند. صف درخواست‌ها در failure پاک می‌شود؛ lock فقط وضعیت کوچک RAM را می‌گیرد، scheduling بیرون آن است. context در coroutine ساختاریافته به فرزندان منتقل می‌شود؛ caller نباید job/context را از محدودهٔ مالک فراری دهد یا تراکنش raw را با این مسیر مخلوط کند.

ingestion/context enrichment/unknown retry، edit، deletion/reviewed deletion و durable deletion undo این مسیر را دارند. scheduleSync=false، duplicate/unmatched و LOCAL_ONLY درخواست تولید نمی‌کنند. عملیات standalone و callbacks موجود به کار ادامه می‌دهند.

محدودیت عمدی: undoTransactionEdit، learnFromConfirmedEdit و confirmSuggestion، به علت مصرف receipt RAM و یادگیری پس از تأیید، داخل caller transaction رد می‌شوند؛ باید بعد از commit بیرونی اجرا شوند. installment reconciliation نیز پیش از گرفتن profile lock داخل caller transaction رد می‌شود تا ترتیب lock/Room وارونه نشود. این ردشدن پیش از mutation است؛ پشتیبانی rollback رسید RAM یا جابه‌جایی profile lock ادعا نمی‌شود. retrySyncScheduling هم API synchronous و مخصوص بیرون تراکنش است؛ آن را با عملیات ترکیبی استفاده نکنید.

۲۲ آزمون تازهٔ host روی Room/SQLite واقعی Robolectric و ۲۲ معادل native روی database مصنوعی SQLCipher آماده‌اند: commit visibility، independent producers، rollback identity/context/unknown/journal، لغو/fatal، nested failure caught، dispatcher switch، رد raw outer، suppression/dedupe، scheduling failure پس از commit، receipt/profile boundaries، owner بسته‌شده/database دیگر. native gate همهٔ ۱۱۵ روش در ۱۴ کلاس را لازم می‌داند. فعلاً ساخت و اجرای این مرحله تأیید نشده است؛ آمار نهایی باید از artifact واقعی استخراج شود.

منابع رفتار Room: [withTransaction](https://developer.android.com/reference/kotlin/androidx/room/RoomDatabase) و [پیاده‌سازی رسمی context/guard](https://android.googlesource.com/platform/frameworks/support/+/d61daf26f130a5a5d64f79737e674fb051ecf580/room/room-runtime/src/androidMain/kotlin/androidx/room/RoomDatabase.android.kt). probe و رفتار dispatcher با dependency واقعی پروژه 2.8.4 باید در آزمون همین build تأیید شود.

ادامه و محدودیت‌های پیشین: checkpoint مرحلهٔ ۲۰ فقط پس از IO تکمیل‌شده پایدار است؛ بستن ناگهانی پیش از IO، blocking synchronous submit/listener، device/KVM، coldstart، installation/upgrade، notifications/WorkManager، TalkBack/navigation و sync دو دستگاه هنوز gateهای جدا هستند. raw SMS/XML خصوصی وارد Git/CI/fixture/تحویل نشود. main، release/deploy و runner permission تغییر نکنند؛ PR45 تا پذیرش واقعی draft بماند.
