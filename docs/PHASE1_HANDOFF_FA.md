# تحویل ادامهٔ کار — اصلاحات مرحلهٔ اول ModiriatMaliAndroid

تاریخ: 2026-09-30، Asia/Tehran. این سند کنار خروجی مرحله قرار دارد و عین آن در docs/PHASE1_HANDOFF_FA.md سورس نیز هست. گزارش مبنای بررسی در پوشهٔ ModiriatMaliAndroid-review-2026-09-30 باقی است؛ این سند وضعیت جدید را توضیح می‌دهد.

## خواستهٔ کاربر و وضعیت فعلی

کاربر پس از دریافت بررسی کامل گفت «ادامه بده». بر مبنای اولویت اعلام‌شده، پیاده‌سازی R01 (حفظ دیتابیس در خطای رمزگذاری) و R03 (حریم خصوصی اعلان) انجام شد. نیاز کاربر به فایل ادامهٔ کار رعایت شده است. این تغییرات محلی‌اند؛ هیچ commit، branch، PR، اجرای workflow جدید یا release در GitHub انجام نشده است. نسخهٔ اصلاح‌شده هنوز تأیید build/Android واقعی ندارد.

همچنان از افزونهٔ GitHub برای کنترل head استفاده شد. مخزن خصوصی: https://github.com/MohammadArak/ModiriatMaliAndroid/ . مبنا و head کنترل‌شدهٔ پایان مرحله:
`c45f1de10418d5e906d49f99e9a2562f3a86a6a7`.

v2.6.0 / versionCode27 / schema9 / min26 / compile37 / target36. Gradle9.7.1، AGP9.3.2، Kotlin2.4.10، KSP2.3.11، Room2.8.4، SQLCipher4.19.0 و JDK17. هیچ version bump یا schema migration جدید در این مرحله انجام نشده است.

## مسیرها

- مبنای دقیق بدون تغییر: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid`
- بررسی قبلی و ۲۶۶ blob اصلی: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-review-2026-09-30`
- سورس اصلاح‌شده: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase1`
- خروجی این مرحله: `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase1-2026-09-30`

پوشهٔ Farkha میزبان است و پروژهٔ مستقلی دارد؛ backend/frontend/DB آن را تغییر ندهید. هر دو پوشهٔ سورس Android snapshot هستند و .git ندارند. برای کار Git، checkout تازه و احرازشده تهیه کنید و ابتدا head و تفاوت با مبنا را بررسی کنید. clone قبلی با credential manager ویندوز شکست خورده بود؛ سورس از GitHub plugin دریافت شده است.

## انجام‌شده

1. از ۲۶۶ فایل tracked مبنا، کپی مستقل ساختیم؛ snapshot بررسی دست‌نخورده ماند.
2. key preparation به فایل pure Kotlin مستقل منتقل شد؛ engine/key/migration failure به DatabaseAccessException مشخص تبدیل می‌شوند. key clear و unreadable rename/fallback حذف شدند.
3. FinanceDatabase.get قبل از انتشار singleton، اتصال واقعی را باز می‌کند؛ خطا اتصال را می‌بندد و singleton ناموفق نگه نمی‌دارد. LinkageError مربوط به engine نیز متوقف می‌شود.
4. MainActivity روی IO آماده‌سازی می‌کند؛ تا موفقیت، ViewModel مالی ساخته نمی‌شود. صفحهٔ فارسی خطا/تلاش مجدد بدون reset اضافه شد. log فقط reason خطا دارد.
5. مسیرهای SMS، action، reminder و widget با توقف دیتابیس هماهنگ شدند. SMS مستقل صف نشده؛ بعد از recovery باید پیامک‌های موجود دوباره import شوند.
6. FinancialNotificationPolicy مشترک شد. هر یک از appLock/hideAmounts، متن عمومی و حذف action تأیید مستقیم را ایجاد می‌کند. receiver تنظیم را دوباره بررسی می‌کند.
7. تنظیمات امنیتی اعلان‌های مالی قبلی را پاک می‌کنند؛ posting و تغییر setting با lock مشترک انجام می‌شود. reminder هنگام ارسال وضعیت را دوباره می‌خواند؛ widget از سیاست مشترک استفاده می‌کند.
8. تست‌های JUnit برای failure/retry و محتوای اعلان، Robolectric برای posting/cancellation، و instrumentation حفظ encrypted Room/WAL اضافه شدند.
9. ۱۶ سناریوی standaloneِ کد اصلی pure Kotlin موفق شدند؛ syntax parser تمام ۱۶۵ فایل Kotlin را بدون خطا بررسی کرد.
10. سورس/patch/گزارش/اسکریپت‌ها با manifest و checksum بسته‌بندی شدند. patch-check و archive validation در فایل DELIVERY_VERIFICATION.json ثبت می‌شوند.

## نکات طراحی که نباید عقب‌گرد کنند

- openHelperFactory مقدار nullable ندارد؛ یا encrypted factory یا exception. مسیر null/SQLite ساده را برنگردانید.
- خطای موقت Keystore/engine مجوز پاک کردن wrapped key، دیتابیس یا sidecar نیست.
- نبود کلید برای encrypted file نباید به ساخت key جدید منتهی شود.
- primary مفقود/خالی با backup plaintext، وضعیت recovery است؛ خودکار تازه شروع نکنید.
- حل دائمی key loss یا auto-restore فایل backup هنوز پیاده نشده. کد به‌صورت محافظه‌کارانه دسترسی را متوقف می‌کند.
- الگوریتم اصلی encryptInPlace و swap فایل در این مرحله بازنویسی نشده؛ با native instrumentation بررسی شود.
- MainActivity باید قبل از ساخت ViewModel دیتابیس را آماده کند. برای get اولیه، IO لازم است؛ از فراخوانی آن روی main در مسیر جدید خودداری کنید.
- در حالت قفل برنامه، حتی داخل grace period، اعلان عمومی است و direct confirmation مجاز نیست.
- PendingIntent قدیمی نیز در receiver اجازهٔ دور زدن privacy ندارد. این مسیر برای تأیید در حالت خصوصی باید کاربر را از action فعالیت به برنامه ببرد؛ broadcast نباید از background gate/activity باز کند.
- فعال کردن privacy اعلان مالی قبلی را cancel می‌کند؛ transaction/pending queue دست‌نخورده‌اند. اعلان cancel شده هنگام خاموش کردن privacy خودکار برنمی‌گردد.
- notification lock مشترک متعلق به FinancialNotificationPolicy است؛ قبل از notify تنظیم خوانده شود و هم‌زمان با preference setter هماهنگ بماند.
- policy اعلان جای auth gate خود برنامه را نمی‌گیرد. gate موجود در MainActivity/lifecycle حفظ شده است.
- schema9، sync و backend تغییر نکرده‌اند؛ یافته‌های دیگر گزارش قبلی همچنان بازند.

## اعتبارسنجی و خطاهای باقی‌مانده

**اجراشده:** run-regressions.ps1 → `16 scenarios passed`. این harness فایل‌های production DatabaseKeyPreparation، FinancialNotificationPolicy، ReviewNotificationContent، TransactionEntity و MoneyFormatter را کامپایل می‌کند. stub فقط برای annotationهای Room است. native loader/Keystore/migration dependency با failure callback شبیه‌سازی شده، ولی تصمیم‌گیریِ واقعی production اجرا شده است. compiler2.4.0 Gradle/JDK17 استفاده شده؛ compiler2.4.10 محصول و build Android را ثابت نمی‌کند.

**اجراشده:** run-syntax-check.ps1 → 165 Kotlin files / zero syntax errors. این PSI parser فقط syntax را بررسی می‌کند، بدون resolve Android/Compose/Room. ابزار parser به OptIn برای K1Deprecation و CompilerConfiguration.Internals نیاز داشت؛ فایل نهایی این annotationها را دارد و موفق اجرا شده است.

**ناموفق از نظر محیط:** `gradlew --offline :app:testDebugUnitTest :app:lintRelease :app:assembleDebug` در plugin resolution خط۷ build.gradle.kts برای AGP9.3.2 متوقف شد؛ artifact در cache نبود. دسترسی وابستگی در بررسی قبلی نیز آماده نبود. Java پیش‌فرض دستگاه24 است؛ JAVA_HOME17 را صریح تنظیم کنید. لاگ android-build.log همراه خروجی است. این خطا دلیلی بر خرابی کد نیست، اما build جدید هنوز تأیید نشده است.

تست‌های JUnit رسمی، Robolectric جدید، instrumentation/Keystore/Room/WAL و اجرای APK روی گوشی **اجرا نشده‌اند**. CI موفق قبلی https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/36409118804 متعلق به سورس مبناست؛ برای سورس اصلاح‌شده CI انجام نشده است. در همان CI مبنا هم emulator migration/encryption skipped بود.

Gradle daemon مربوط به cache جداگانهٔ بررسی با gradlew --stop متوقف شد. runtime/venv/cache داخل بسته نیستند. Python3.12.13 بررسی قبلی برای packaging استفاده شده است؛ دریافت pinned FastAPI dependencies قبلاً DNS/timeout داده بود، backend در این مرحله تغییر نکرد.

## تست‌هایی که باید در محیط آماده اجرا شوند

در checkout اصلاح‌شده با JDK17، platform android-37، ابزارهای موردنیاز و دسترسی dependency:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Robolectric test جدید FinancialNotificationPrivacyIntegrationTest در اجرای unit عادی excluded نیست؛ به Android jar موردنیاز Robolectric دسترسی بدهید. این تست Application ساده و manifest=NONE دارد؛ singleton prefs را برای context هر تست reset می‌کند. برای تشخیص PendingIntent از savedIntent در ShadowPendingIntent نسخه4.16 استفاده شده، نه API جدید دستگاه.

روی emulator/گوشی تأیید کنید:
- نصب تازه با SQLCipher سالم، ورود عادی و migration plaintext موفق.
- دیتابیس encrypted موجود با WAL؛ native-load/key-unwrap failure موقت، عدم تغییر فایل/کلید، retry و بازگشت داده.
- key واقعاً مفقود/خراب، اتصال با کلید غلط و migration failure: صفحهٔ قابل استفاده و بدون empty reset.
- نصب با backup تنها: مسدود و حفظ backup، بدون ساخت DB تازه.
- قفل برنامه، hideAmounts و هر دو؛ اعلان جدید بدون مبلغ/merchant/category/confirm action.
- تغییر privacy بعد از اعلان: حذف review/reminder قدیمی و بقای اعلان غیرمالی.
- action قدیمی بعد از قفل: transaction تأیید نشود؛ باز کردن برنامه از action فعالیت وارد gate شود.
- reminder و widget هنگام توقف دیتابیس؛ عدم کرش و عدم نمایش دادهٔ مالی تازه.
- import پیامک‌های دریافت‌شده هنگام مسدود بودن پس از recovery.

## بسته و استفاده

`ModiriatMaliAndroid-phase1-source.zip` سورس کامل تغییرکرده را دارد؛ executable mode wrapper حفظ شده و runtime/cache/local DB افزوده نشده است. pycهای از قبل tracked برای وفاداری به مبنا حفظ شده‌اند.

`ModiriatMaliAndroid-phase1-handoff.zip` علاوه بر source ZIP، phase1.patch، گزارش، handoff، manifest، harness و نتایج را دارد. پس از extract، سورس را در پوشهٔ ModiriatMaliAndroid-fixes-phase1 هم‌سطح پوشهٔ خروجی مرحله بگذارید.

برای harness، JDK17 و Kotlin compiler2.4.0 از cache Gradle9.7.1 لازم است:
```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\run-regressions.ps1 -GradleCache <path-to-gradle-cache>
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\run-syntax-check.ps1 -GradleCache <path-to-gradle-cache>
```

پارامتر JavaExecutable هم قابل تنظیم است. فایل‌های موقت harness داخل پوشهٔ خروجی ایجاد و پس از کنترل مسیر پاک می‌شوند. package-phase1.py فقط stdlib Python می‌خواهد، اما برای بسته‌بندی دوباره به manifest و سورس مبنا در پوشهٔ بررسی قبلی نیاز دارد.

patch در ریشهٔ checkout سالم مبنا:
```powershell
git apply --check <absolute-path-to-phase1.patch>
git apply <absolute-path-to-phase1.patch>
```

پیش از اعمال، uncommitted changes و head را بررسی کنید. اگر head جلو رفته، patch را با کد جدید تطبیق دهید؛ فایل کامل قدیمی را روی تغییرات کاربر overwrite نکنید. checksum خروجی در SHA256SUMS.txt و manifest تغییرات در DELIVERY_VERIFICATION.json است.

## ادامهٔ پروژه

1. gateهای Android این مرحله را تکمیل و خطای compile/test احتمالی را رفع کنید؛ سپس در صورت درخواست کاربر commit/PR/release.
2. R02/P1: قرارداد sync مستقل از wall clock، revision/change sequence سمت سرور، dirty محلی و نتیجهٔ اعمال/رد/تعارض رکورد. تست دو دستگاه، backdated/future/tie timestamp، ورود آفلاین، حذف و restore. سیاست تعارض/سازگاری کلاینت قدیمی تصمیم طراحی بعدی است.
3. R04/P2: شناسهٔ پایدار برنامهٔ اقساط و migration نگاشت تعداد کل.
4. R05/P2: کارمزد انتقال داخلی دقیقاً یک بار در گزارش/بودجه/پیش‌بینی.
5. R06/P2: matching یک‌به‌یک با guard، اتصال atomic و خودداری در ابهام.
6. R07/P2: سقف عدد/timestamp پیش از SQLite و تست route/model واقعی سرور.
7. R08/P2 و R09/P3: gate اجباری migration/encryption، CI قرارداد sync و مستندات نسخهٔ جاری.
8. سپس UX/accessibility و benchmark، بدون بازنویسی کامل یا merge دسته‌جمعی Dependabotها.

متن برای AI بعدی: «PHASE1_REPORT_FA.md و این handoff را بخوان. تغییرات R01/R03 محلی‌اند و build Android جدید تأیید نشده؛ 16 probe pure و 165 syntax parse موفق‌اند. ابتدا head، checkout و gateهای واقعی این مرحله را تکمیل کن، سپس sync R02 را اصلاح کن. snapshot قبلی و پروژهٔ Farkha را حفظ کن؛ هیچ reset خودکار دیتابیس از خطای موقت مجاز نیست. همراه هر خروجی handoff جدید بده.»
