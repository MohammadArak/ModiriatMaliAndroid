# مرحلهٔ۱۹ — بازیابی انتظار نتیجهٔ ثبت درخواست

مبنای تأییدشده: مرحله۱۸، head `cd1db8c98dbd3c707f6d5553cda141bd1a778b7f` و tree `339af46d0e8ad7af4831761f99b630b5cf352c9f`؛۳۸۲ فایل و mode با GitHub زنده تطبیق داده شدند. ساخت APK و آزمون‌های میزبان این مرحله روی GitHub self-hosted linux/x64 تأیید شدند؛ پذیرش دستگاه هنوز باز است.

پس از دریافت Future و ثبت listener، یک موعد نسبی۶۰ثانیه‌ای برای مشاهدهٔ نتیجهٔ enqueue تعیین می‌شود. اگر نتیجه تا اجرای موعد نیاید، مشاهدهٔ همان ticket پایان می‌یابد، busy آزاد و retryNeeded فعال می‌شود. این نتیجه «نامشخص» است، نه اثبات شکست ثبت درخواست یا شبکه. عملیات اصلی و worker لغو نمی‌شوند؛ تغییرات دادهٔ مالی دوباره اجرا نمی‌شوند؛ فقط retry صریح کاربر از مسیر مشترک مجاز می‌شود. درخواست جدیدی به‌صورت خودکار ایجاد نمی‌شود.

موعد توسط یک ScheduledThreadPoolExecutor تنبل، تک‌نخی و daemon اجرا می‌شود؛ removeOnCancelPolicy مانع باقی‌ماندن موعد لغوشده در صف است. اجرای موعد تضمین زمان حقیقی ندارد و هنگام توقف process ممکن است به تأخیر بیفتد. محدودیت مربوط به Future بازگشتی است؛ callback همگام که پیش از بازگرداندن Future گیر کند، پوشش ندارد. ثبت listener استاندارد WorkManager باید بازگردد. warning همچنان RAM/process-only است؛ طراحی ماندگار آن مستقل باقی است.

آخرین ticket تعیین‌کنندهٔ هشدار است. پاسخ دیرهنگام ticket منقضی‌شده و callback قدیمی تایمر نمی‌توانند موفقیت تازه یا busy درخواست تازه را تغییر دهند. تکمیل عادی، failure و expiry برای یک ticket فقط یک بار پذیرفته می‌شوند؛ handle تایمر خارج قفل پذیرش لغو می‌شود. race تکمیل/ثبت تایمر و موعد فوری هم handle باقی نمی‌گذارند. هیچ future.get منتظر، future.cancel، شبکه یا دیتابیس داخل deadline نیست.

۱۸ آزمون جدید میزبان با Future عمومی AndroidX و تایمر دستی، timeout/retry، callback دیرهنگام، استقلال دو کانال، pending guard، حذف handle، race ثبت و۱۶ race تکمیل/expiry، registrationException/cancellation/Error را می‌سنجند. تمام۱۸ آزمون میزبان و۲ آزمون رابط جدید موفق‌اند؛ زیرمجموعهٔ شمارش‌های زیر هستند. دو آزمون رابط جدید نیز ظهور هشدار نامشخص، retry صریح، پاسخ دیرهنگام، font2/320dp و حداقل48dp را با موعد دستی می‌سنجند و دو PNG جدید می‌سازند. متن هشدار از «انجام نشد» به «تأیید نشد» اصلاح شد تا timeout را شکست قطعی ننامد. هیچ native جدید یا schema/migration تغییر ندارد؛۸۵native/۱۲کلاس موجود باید حفظ شوند.

قراردادهای سابق حفظ می‌شوند: retry مشترک و اتمی مرحله۱۸، producerهای مستقل مالی، dispatch پس از commit، هویت پیامک ملت و tombstone، unknown encrypted/purge، آخرین deletionundo ماندگار و editundo همان‌نشست، هر دو نسخهٔ conflict با انتخاب کاربر، اقساط و transferfee. SMS/XML واقعی وارد Git/CI/fixture/تحویل نمی‌شود. PR45draft و main/release/deploy/runneradmin تغییر نمی‌کنند.

باقی‌مانده: هشدار ماندگار، قرارداد caller داخل transaction خارجی، blocking synchronous submit، آزمون native/SQLCipher/migration روی دستگاه، نصب/ارتقا/اعلان/WorkManager واقعی، TalkBack/navigation و همگام‌سازی دو دستگاه و پذیرش انتشار.

مرجع API: [Operation](https://developer.android.com/reference/androidx/work/Operation) و [ScheduledThreadPoolExecutor](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/ScheduledThreadPoolExecutor.html).


## شواهد نهایی

ساخت `0e7637990afe03f2c8c3c1cc63caa567d17075d4`، tree `8bbaeaf6a4f4a1e3d34835d56b775495aefed4cb` و [اجرای خودمیزبان](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37202776446) روی linux/x64: ۳۴۶ آزمون میزبان در۶۱کلاس،۴۸ سرور،۹ ابزار CI و۶۶ آزمون رابط در۱۰کلاس با failure/error/skip صفر. تمام۱۸ نام method جدید با source و XML واقعی موفق تطبیق شدند. دو آزمون رابط جدید در AsyncSyncTransactionsScreenshotTest با موعد دستی، هشدار نامشخص، retry صریح، پاسخ دیرهنگام و دکمهٔ قابل دسترس در font2/320dp را بررسی کردند. تایمر و Future مصنوعی‌اند؛ اجرای واقعی WorkManager یا زمان‌بندی دقیق۶۰ثانیه روی گوشی ادعا نمی‌شود.

Debug/release Kotlin،Room/KSP،lintRelease،schema10 و هر دو APK موفق‌اند. هویت package،debug signature،BUILD_ID،digest گیت‌هاب و CRC/checksum همهٔ artifactmembers کنترل شد. schema و امضا با مرحله۱۸ برابرند. APK مستقل com.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37 است. SHA256APK `f0b3517549bdad1fa6d58a7a9370bd6b46e4178c90b594cd54e175efdba3c650`؛ instrumentation `33e1c690073f598ec944e065694638da3310e57525b2d0bc1ae8886128f80c95`. نصب و ارتقای گوشی تأیید نشده است.

۴۸ تصویر: 41 با مرحله۱۸ بایت‌به‌بایت برابر و7 تغییرکرده/جدید مشاهده شد. متن هشدار اکنون «تأیید نشد» است؛ دو تصویر جدید timeout بررسی شدند. این شواهد component/semantics هستند؛ TalkBack/navigation واقعی نیستند. شش benchmark تازهٔ۲۰هزار رکورد مصنوعی فقط الگوریتم میزبان را می‌سنجند؛ عملکرد SQLCipher/import/UI گوشی تأیید نیست.

کل workflow فقط در gate اجباری KVM با permission_denied/errno13 شکست خورد.۸۵ native در۱۲کلاس کامپایل‌اند و نام تمام class/method در instrumentationDEX تأیید شد؛ صفر اجرا و deviceAcceptance=False. gate ضعیف یا مجوز میزبان دست‌کاری نشد.۹ CI محلی و۹ runner جمع نشده‌اند.

پس از ساخت فقط سه سند جاری تکمیل می‌شوند؛ سایر۳۸۲ فایل از۳۸۵ با source آزموده‌شده برابرند. head/tree نهایی و بازخوانی شاخه در git-push-verification.json است. CURRENT کنار APK مرجع تازه‌تر از snapshot اسناد artifact است. بسته با patch واقعی روی کپی مرحله۱۸ و تطبیق۳۸۵ فایل/mode ساخته می‌شود. SMS/XML واقعی و private report وارد Git/CI/fixture/تحویل نشده‌اند. PR45 باز/draft و main/release/deploy/runneradmin بدون تغییرند.
