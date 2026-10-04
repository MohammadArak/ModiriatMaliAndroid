# مرحلهٔ۱۹ — بازیابی انتظار نتیجهٔ ثبت درخواست

مبنای تأییدشده: مرحله۱۸، head `cd1db8c98dbd3c707f6d5553cda141bd1a778b7f` و tree `339af46d0e8ad7af4831761f99b630b5cf352c9f`؛۳۸۲ فایل و mode با GitHub زنده تطبیق داده شدند. این مرحله هنوز ساخت و APK تأییدشده ندارد؛ Android build فقط GitHub self-hosted linux/x64 انجام می‌شود.

پس از دریافت Future و ثبت listener، یک موعد نسبی۶۰ثانیه‌ای برای مشاهدهٔ نتیجهٔ enqueue تعیین می‌شود. اگر نتیجه تا اجرای موعد نیاید، مشاهدهٔ همان ticket پایان می‌یابد، busy آزاد و retryNeeded فعال می‌شود. این نتیجه «نامشخص» است، نه اثبات شکست ثبت درخواست یا شبکه. عملیات اصلی، worker، صف مالی و داده‌ها لغو یا تکرار نمی‌شوند؛ فقط retry صریح کاربر از مسیر مشترک مجاز می‌شود. درخواست جدیدی به‌صورت خودکار ایجاد نمی‌شود.

موعد توسط یک ScheduledThreadPoolExecutor تنبل، تک‌نخی و daemon اجرا می‌شود؛ removeOnCancelPolicy مانع باقی‌ماندن موعد لغوشده در صف است. اجرای موعد تضمین زمان حقیقی ندارد و هنگام توقف process ممکن است به تأخیر بیفتد. محدودیت مربوط به Future بازگشتی است؛ callback همگام که پیش از بازگرداندن Future گیر کند، پوشش ندارد. ثبت listener استاندارد WorkManager باید بازگردد. warning همچنان RAM/process-only است؛ طراحی ماندگار آن مستقل باقی است.

آخرین ticket تعیین‌کنندهٔ هشدار است. پاسخ دیرهنگام ticket منقضی‌شده و callback قدیمی تایمر نمی‌توانند موفقیت تازه یا busy درخواست تازه را تغییر دهند. تکمیل عادی، failure و expiry برای یک ticket فقط یک بار پذیرفته می‌شوند؛ handle تایمر خارج قفل پذیرش لغو می‌شود. race تکمیل/ثبت تایمر و موعد فوری هم handle باقی نمی‌گذارند. هیچ future.get منتظر، future.cancel، شبکه یا دیتابیس داخل deadline نیست.

۱۸ آزمون جدید میزبان با Future عمومی AndroidX و تایمر دستی، timeout/retry، callback دیرهنگام، استقلال دو کانال، pending guard، حذف handle، race ثبت و۱۶ race تکمیل/expiry، registrationException/cancellation/Error را می‌سنجند. فعلاً موفقیت آن‌ها ادعا نمی‌شود. دو آزمون رابط جدید نیز ظهور هشدار نامشخص، retry صریح، پاسخ دیرهنگام، font2/320dp و حداقل48dp را با موعد دستی می‌سنجند و دو PNG جدید می‌سازند. متن هشدار از «انجام نشد» به «تأیید نشد» اصلاح شد تا timeout را شکست قطعی ننامد. هیچ native جدید یا schema/migration تغییر ندارد؛۸۵native/۱۲کلاس موجود باید حفظ شوند.

قراردادهای سابق حفظ می‌شوند: retry مشترک و اتمی مرحله۱۸، producerهای مستقل مالی، dispatch پس از commit، هویت پیامک ملت و tombstone، unknown encrypted/purge، آخرین deletionundo ماندگار و editundo همان‌نشست، هر دو نسخهٔ conflict با انتخاب کاربر، اقساط و transferfee. SMS/XML واقعی وارد Git/CI/fixture/تحویل نمی‌شود. PR45draft و main/release/deploy/runneradmin تغییر نمی‌کنند.

باقی‌مانده: هشدار ماندگار، قرارداد caller داخل transaction خارجی، blocking synchronous submit، آزمون native/SQLCipher/migration روی دستگاه، نصب/ارتقا/اعلان/WorkManager واقعی، TalkBack/navigation و همگام‌سازی دو دستگاه و پذیرش انتشار.

مرجع API: [Operation](https://developer.android.com/reference/androidx/work/Operation) و [ScheduledThreadPoolExecutor](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/ScheduledThreadPoolExecutor.html).
