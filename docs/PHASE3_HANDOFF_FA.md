# تحویل برای ادامه با AI دیگر — پایان مرحلهٔ سوم

تاریخ 2026-09-30. کاربر خواست پروژهٔ خصوصی `https://github.com/MohammadArak/ModiriatMaliAndroid/` با افزونهٔ GitHub بررسی و مرحله‌به‌مرحله بهبود داده شود. تصمیم صریح کاربر برای ویرایش هم‌زمان: **حفظ هر دو نسخه و انتخاب کاربر**. این سیاست را به last-write-wins برنگردانید. کاربر برای هر خروجی پروژه، فایل شامل مراحل انجام‌شده، باقی‌مانده و خطاها می‌خواهد.

## مکان‌ها و هویت

- سورس اصلی دست‌نخورده: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid`، ۲۶۶ فایل GitHub؛ commit مبنا `c45f1de10418d5e906d49f99e9a2562f3a86a6a7`.
- گزارش اولیه و manifest مبنا: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-review-2026-09-30`؛ PROJECT_REVIEW_FA.md یافته‌های R01..R09 را دارد.
- مراحل قبلی: `ModiriatMaliAndroid-fixes-phase1` و `ModiriatMaliAndroid-fixes-phase2` در همین workspace؛ خروجی‌های متناظر `ModiriatMaliAndroid-phase1-2026-09-30` و `ModiriatMaliAndroid-phase2-2026-09-30`.
- **سورس فعال جدید:** `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase3`.
- **خروجی فعال جدید:** `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase3-2026-09-30`.

Farkha و Raviel پروژه‌های مستقل‌اند؛ محصول و دیتابیس آن‌ها را تغییر ندهید. پوشه‌های Android snapshot و بدون .git هستند. clone احرازشدهٔ Windows در مراحل قبل شکست خورد؛ فایل‌ها با GitHub plugin دریافت و hash تأیید شدند. هیچ remote write/commit/PR/CI/deploy این مراحل انجام نشده است. head تازه و زمان کنترل در remote-head.json است. پیش از کار Git، checkout احرازشده و head تازه بگیرید و در صورت تغییر remote، patch را کورکورانه اعمال نکنید.

phase3.patch روی سورس مرحلهٔ دوم و cumulative-phase3.patch روی مبنای اصلی اعمال می‌شوند؛ git apply --check بدون نوشتن اجرا شده است. هویت همهٔ فایل‌ها و بسته‌ها در DELIVERY_VERIFICATION.json و SHA256SUMS.txt ثبت است. فایل‌های handoff مرحلهٔ اول/دوم داخل سورس تاریخچه‌اند؛ این فایل جدید مرجع جاری است.

## آنچه انجام شده

1. بررسی کامل اولیه: ۹ یافته. مرحلهٔ اول R01 حفاظت fail-closed کلید/SQLCipher و R03 حفاظت جزئیات اعلان در app lock/hideAmounts؛ هیچ plaintext fallback یا حذف DB در failure نباید برگردد.
2. مرحلهٔ دوم R02/R07: sync v2 با revision/sequence واقعی SQLite، receipt retry، acknowledgement هر رکورد، fingerprint محتوا و حفاظت pull از local dirty؛ ساعت دستگاه معیار پذیرش نیست. شش نوع رکورد و tombstone پوشش داده شده‌اند.
3. هر دو نسخهٔ تعارض و نسخه‌های واقعاً بررسی‌شده در resolution حفظ می‌شوند؛ stale choice رد می‌شود. هدف مفقود برای movement به deferred تبدیل می‌شود و pending می‌ماند. هدف با Upsert نوشته می‌شود تا cascade حذف child رخ ندهد.
4. metadata عملیاتی داخل همان SQLCipher است و در backup مالی نیست؛ restore یا تغییر URL/API key نسل پاسخ‌ها را در تراکنش مالی بی‌اعتبار می‌کند. v1 sync/profile به‌طور پیش‌فرض HTTP426 دارد؛ ALLOW_LEGACY_SYNC=true تضمین انتخاب تعارض برای نوشتن‌های v1 ندارد.
5. مرحلهٔ سوم R04: InstallmentTracker شناسهٔ PLAN مستقل دارد؛ InstallmentPlanRule عضویت INSTALLMENT_PAYMENT را با dedupeKey و reason=planId استخراج می‌کند. LearningRuleRepository داخل Room transaction عضویت‌های پیشنهادی و مهاجرت تعداد قدیمی را ذخیره می‌کند. UUID اولیه از هویت SMS ساخته می‌شود و پس از ذخیره، تغییر مبلغ/تاریخچه/شناسهٔ server آن را عوض نمی‌کند.
6. تعداد قدیمی payee#amount فقط اگر در هر دو جهت یکتا باشد مهاجرت می‌کند. موارد نامطمئن حفظ و با INSTALLMENT_MIGRATION_REVIEW علامت می‌خورند و دیگر به‌صورت خودکار به وام باقیمانده تخصیص نمی‌یابند. کاربر در پنجرهٔ تعداد اقساط می‌تواند مورد قدیمی را انتخاب کند؛ ذخیره و retirement آن atomic هستند.
7. تفکیک پرداخت‌های یک برنامه به برنامهٔ جدید و انتقال به برنامهٔ موجود افزوده شده‌اند. عضویت صریح بر خوشه‌بندی مبلغ مقدم است. دو وام هم‌مبلغ ادغام نمی‌شوند؛ پرداخت جدیدِ مبهم مستقل می‌ماند تا کاربر انتقال دهد. تعداد برنامهٔ مبدا بعد از تفکیک خودکار تغییر نمی‌کند؛ کاربر اصلاح می‌کند. ذخیرهٔ stale ID/پرداخت رد می‌شود.
8. عضویت، عنوان خوانای برنامه و شروع آن را برای بررسی تعارض نگه می‌دارد. صفحهٔ تعارض نوع اقساط و تعداد کل را با عنوان مناسب نشان می‌دهد؛ شناسه‌های داخلی عضویت را به‌عنوان دلیل محصول نمایش نمی‌دهد.
9. reconcile خودکار از Mutex SyncV2Coordinator استفاده می‌کند تا بین صفحات pull اجرا نشود. Session.pull پرچم profile_pull_complete را تا آخرین صفحه false نگه می‌دارد. failure/crash پرچم را false باقی می‌گذارد؛ reconcile فقط preview می‌دهد و نوشتن تعداد/عضویت تا تکمیل pull رد می‌شود. restore/configure/clear مثل قبل metadata را reset می‌کنند. Room schema مالی همچنان نسخهٔ ۹ است.
10. R05: TransferReporting نمایش مالی داخل حافظه می‌سازد؛ اصل انتقال داخلی کنار گذاشته، کارمزد برداشت یک‌بار در «کارمزد بانکی» محاسبه می‌شود. FinanceAnalytics و AccountAnalytics از آن استفاده می‌کنند؛ budget/forecast/comparison/trend همسو هستند. fee در تاریخ برداشت است، split اصل انتقال در fee استفاده نمی‌شود و هیچ projection مالی persist نمی‌شود.
11. R06: SmsContextMatching فقط زوج یکتا در هر دو جهت را می‌پذیرد. TransactionDao.findNear و attachContext ردیف contextدار، دارای اطلاعات دستی، حذف‌شده یا linked را نمی‌پذیرند. attach و conditional markMatched در یک Room transaction هستند؛ شکست claim rollback می‌کند. واحد ناشناخته و overflow تبدیل مبلغ رد می‌شوند. کاندیدای مبهم unmatched می‌ماند؛ این مرحله صفحهٔ انتخاب دستی context ایجاد نکرده است.
12. فایل `docs/PHASE3_FINANCIAL_BEHAVIOR_FA.md` قرارداد و محدودیت‌های رفتار جدید را توضیح می‌دهد.

## آزمون‌ها، محیط و خطاها

- ۶۷ JUnit واقعی با کد اصلی domain/parser/sync، ۷ اجرای query اصلی روی SQLite/schema9، و ۴۸ pytest واقعی server موفق‌اند؛ مجموع ۱۲۲ سناریوی اجراشده. ۲۶ JUnit و دو HTTP این مرحله جدیدند.
- domain-tests از compiler Kotlin2.4.0 همراه Gradle9.7.1، JDK17، JUnit4.13.2 و JSON واقعی استفاده کرده است؛ تنها annotationهای Room در این اجرا جایگزین‌اند. compiler پروژه Kotlin2.4.10 است، پس این اجرا build پروژه را اثبات نمی‌کند.
- type probe، ۲۷ فایل اصلی repository/sync/DAO را با domain واقعی، coroutines1.10.2 و JSON کامپایل می‌کند؛ Android/Room/SQLiteOpenHelper امضای جایگزین‌اند. رابط Compose و native runtime را تأیید نمی‌کند.
- syntax: ۱۸۲ Kotlin، صفر خطا. چهار سناریوی FinancialIntegrityDatabaseTest و آزمون‌های native مرحلهٔ اول/دوم **اجرا نشده‌اند**.
- build کامل در مرحلهٔ دوم قبل از compilation به‌دلیل resolve نشدن AGP9.3.2 در حالت online/offline متوقف شد. این مرحله tools pin را عوض نکرده؛ log قبلی در خروجی مرحلهٔ دوم است. APK، lint/KSP/Compose یا emulator/device جدید تأیید نشده‌اند.
- یک تست قدیمی هزینه را بدون ۴۵ تومان fee انتظار داشت؛ انتظار به ۲۵۰٬۰۴۵ اصلاح شد. خطای parent مفقود basetemp pytest و جدا شدن friend-paths در PowerShell اصلاح و اجراها تکرار شدند؛ این‌ها خطای محصول نبودند.
- pytest default temp روی C: قبلاً WinError5 داشت. run-server-tests.py پوشهٔ UUID تازه زیر خروجی می‌سازد و containment را قبل از pytest کنترل می‌کند؛ pytest ممکن است basetemp را پاک کند. sqlite context manager اتصال را نمی‌بندد؛ در fixtureها اتصال را واقعاً close کنید.
- PowerShell `*>` معمولاً UTF16 تولید می‌کند؛ package-phase3.py شواهد متنی را UTF8 می‌کند. stderr پایتون در WindowsPowerShell ممکن است NativeCommandError نمایشی بسازد؛ runner SQL خروجی unittest را stdout می‌نویسد.
- Java17: `C:\Program Files\Java\jdk-17\bin\java.exe`؛ Java پیش‌فرض سیستم نسخهٔ دیگری است. Python: `ModiriatMaliAndroid-review-2026-09-30\.venv\Scripts\python.exe`، 3.12.13. server dependencies در همان venv هستند.
- JARهای آزمون در `ModiriatMaliAndroid-phase2-2026-09-30\runtime` و compiler در review/gradle-cache هستند؛ runners پارامتر مسیر دارند. wheelهای مرحلهٔ دوم از mirror گرفته و با SHA256 رسمی PyPI کنترل شده‌اند؛ test-dependencies.json همان مرحله provenance دارد. هیچ cache، venv، DB موقت، کلید واقعی یا build output داخل سورس تحویل نیست؛ دو pyc واقعاً tracked مبنا عمداً حفظ شده‌اند.

## کار باقی‌مانده، به ترتیب

1. R08: build/test/lint واقعی در checkout و محیط Android قابل استفاده؛ تبدیل آزمون‌های حفظ داده به شرط انتشار CI. dependencyها را صرفاً برای رفع موقت خطای شبکه downgrade نکنید.
2. Room/KSP و SQLCipher واقعی: migration8→9، خرابی/نبود کلید، reopen، حفظ sidecar، goal Upsert child، rollback اتصال context، membership restore و چهار native test مرحلهٔ سوم.
3. دو دستگاه واقعی: تغییر هم‌زمان transaction/plan/membership، زمان برابر/عقب، lost ACK، restore و تغییر تنظیمات حین درخواست، pull چندصفحه‌ای موفق و قطع‌شده و ادامهٔ آن. تعارض وام‌های هم‌مبلغ باید امکان تصمیم خوانا بدهد.
4. UI/RTL/device: تاریخ/انتخاب پرداخت در اقساط، تنظیم قدیمی مبهم، جابه‌جایی، حفظ hideAmounts، اعلان و ویجت در قفل، لینک stale و recovery screen. تست syntax جایگزین این پذیرش نیست.
5. فایل financial entity/schema9 عوض نشده؛ از خروجی KSP schema هم کنترل کنید. پروفایل جدید از تعداد بیشتری learning_rule استفاده می‌کند؛ روی تاریخچهٔ بزرگ، زمان reconcile و sync را اندازه بگیرید.
6. کارمزد inferred فقط بر پایهٔ جفت سختگیرانه یا مقدار معلوم محاسبه می‌شود؛ اندازهٔ fee برای واحد نامعلوم حدس زده نمی‌شود. parser context فعلی account/ref مستقل ندارد؛ برای پیام‌های مبهم، اطلاعات دستی حفظ و auto-match متوقف می‌شود. UI انتخاب دستی context یک بهبود جداگانهٔ آینده است.
7. R09: نسخه، README و release notes را با خروجی واقعاً پذیرفته‌شده هماهنگ کنید. اپ هنوز2.6.0/code27 و سرور1.6.0 است. کلاینت‌های قدیمی/مرحلهٔ دوم هویت اقساط جدید را نمی‌خوانند؛ ارتقای همهٔ دستگاه‌ها همراه استقرار سرور لازم است. multitenant auth، archive UI تعارض و pruning تاریخچه هنوز طراحی نشده‌اند.
8. پس از پذیرش، release هماهنگ و backup واقعیِ غیرمخرب. در صورت ایجاد PR، آن را به همین chat attach کنید و handoff تازه کنار خروجی بدهید.

تا قبل از این پذیرش‌ها، این بسته سورس آمادهٔ بازبینی است؛ نسخهٔ منتشرشده یا APK قابل نصب محسوب نمی‌شود.
