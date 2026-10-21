# فایل تحویل پروژه — ModiriatMali v2.6.1

آخرین به‌روزرسانی: ۲۱ اکتبر ۲۰۲۶

آخرین اصلاحات: برنامه `2.6.1` با `versionCode=28` و سرور `1.5.2`. اصلاح اسکرول، حفظ وضعیت ویرایش، بازیابی امن دیتابیس، CSV و همگام‌سازی در [گزارش بررسی و تصاویر](QA_REVIEW_2026-10-21_FA.md) مستند شده است. پیش از نسخه‌دهی، ۱۵۷ تست برنامه و ۸ تست سرور پاس شدند؛ ساخت APK و lint موفق بود. تست گوشی و انتشار APK/AAB امضاشده هنوز جداگانه لازم است. وضعیت‌های تاریخ‌دار نسخه‌های قدیمی در ادامه، سابقهٔ کار هستند.

این فایل برای ادامه کار توسط توسعه‌دهنده یا یک AI دیگر نوشته شده است. شامل کارهای انجام‌شده، کارهای باقی‌مانده، خطاهای شناخته‌شده و تصمیم‌هایی است که مالک باید بگیرد.

Graphify ابزار اختیاری بررسی وابستگی‌هاست؛ [راهنمای نصب و نتیجهٔ ارزیابی](GRAPHIFY_FA.md) را ببینید. استفاده قبل از جست‌وجو یا ویرایش اجباری نیست؛ خروجی‌ها و کش‌ها وارد گیت نمی‌شوند و hook خودکار نصب نمی‌شود.

---

## ۰. تصمیم‌ها و وضعیت آن‌ها ✋

| # | موضوع | وضعیت |
|---|---|---|
| 1 | ادغام در `main` | ✅ مالک خواست؛ با PR از `claude/eloquent-bardeen-s4mcli` ادغام شد (لینک PR در پیام نهایی جلسه). |
| 2 | اجرا نشدن GitHub Actions روی runnerهای GitHub | ✅ دیگر مهم نیست: Workflow روی GitHub-hosted حذف شد و همه چیز دستی روی `server` اجرا می‌شود. (کارهای خود Dependabot سمت GitHub اجرا می‌شوند.) |
| 3 | Secretهای امضای Release | ✅ مالک هر چهار Secret را تنظیم کرد: `ANDROID_KEYSTORE_BASE64`، `ANDROID_KEYSTORE_PASSWORD`، `ANDROID_KEY_ALIAS`، `ANDROID_KEY_PASSWORD`. |
| 4 | نسخه 2.0.0 / versionCode 21 | ✅ پیش‌فرض ماند. |
| 5 | استقرار سرور 1.4.0 | ⏳ با مالک. پشت reverse proxy باید `X-Forwarded-For` تنظیم شود. |
| 6 | بازنویسی صفحات امنیت با Compose | ✅ انجام شد. **تست روی گوشی واقعی لازم است** (بیومتریک و قفل دستگاه). |
| 7 | رنگ پویا (Material You) | ✅ پیش‌فرض: خاموش، برای حفظ هویت برند. |
| 8 | امکانات جدید | ✅ هر چهار مورد انجام شد: تقویم هزینه، هشدار ناهمخوانی مانده، ویجت، رمزنگاری SQLCipher. |
| 9 | تست روی گوشی واقعی | ⏳ با مالک. فهرست موارد در بخش ۳. |

**Workflow:** به خواست مالک، فقط یک Workflow دستی وجود دارد: `Android Build & Release (server)` در فایل `.github/workflows/android-self-hosted.yml`. روی push اجرا نمی‌شود.
- Workflow قبلی `android-apk.yml` («Android CI & Release») حذف شد. روی runnerهای GitHub اجرا می‌شد و به‌خاطر مشکل billing روی هر push در ~۳ ثانیه شکست می‌خورد و کنار commitها ✗ قرمز می‌گذاشت.

**Runner `server`:** لینوکس x64 با برچسب‌های `self-hosted, linux, x64`.
- روی این سرور JDK، Python و Android SDK نصب نبود. Workflow حالا هر سه را خودش نصب می‌کند و sudo لازم ندارد:
  - JDK 17 و Python 3.12 در tool cache runner.
  - SDK در `~/Android/Sdk` و در اجراهای بعدی دوباره استفاده می‌شود.
  - `unzip` لازم نیست؛ استخراج با Python انجام می‌شود.
- **پراکسی:** Google دامنه‌های `dl.google.com` و `maven.google.com` را برای بعضی کشورها می‌بندد و روی این سرور HTTP 404 برمی‌گرداند.
  - مالک پراکسی `127.0.0.1:40000` را روی خود runner معرفی کرد. این آدرس پیش‌فرض ورودی `proxy` در Workflow است.
  - اولویت: ورودی `proxy`، بعد متغیر مخزن `CI_HTTPS_PROXY`. اگر ورودی خالی بماند، اتصال مستقیم است.
  - `scripts/ci-net.py probe` نوع پراکسی را تشخیص می‌دهد (HTTP CONNECT یا SOCKS5؛ پورت 40000 معمولاً پراکسی محلی Cloudflare WARP است).
  - پراکسی به این‌ها داده می‌شود:
    - sdkmanager با `--proxy=http|socks`
    - همه JVMها (Gradle) از طریق `JAVA_TOOL_OPTIONS`
    - دانلود cmdline-tools با `scripts/ci-net.py fetch` (فقط کتابخانه استاندارد Python، با بررسی SHA-256)
  - هر دو حالت در محیط Claude تست شد.
- **پل HTTP به SOCKS5:** پراکسی سرور (`127.0.0.1:40000`) فقط SOCKS5 است، ولی Actionهای Node (مثل `upload-artifact`) و `urllib` پایتون فقط پراکسی HTTP می‌فهمند.
  - بدون پراکسی، آپلود Artifact به blob storage گیت‌هاب از سرور `ECONNREFUSED` می‌گیرد.
  - برای همین، در حالت socks دستور `scripts/ci-net.py bridge 40080` در پس‌زمینه اجرا می‌شود و `HTTPS_PROXY=http://127.0.0.1:40080` برای کل Job تنظیم می‌شود.
  - در انتهای Job، پل kill می‌شود.
  - مراحل آپلود Artifact `continue-on-error` دارند تا خطای آن مانع انتشار Release نشود.
- **Release `v2.0.0` منتشر شد** (run 7، ۲۶ سپتامبر ۲۰۲۶): https://github.com/MohammadArak/ModiriatMaliAndroid/releases/tag/v2.0.0
- **انتشار Release:** Workflow self-hosted در حالت `release` روی `main` (با ورودی `publish_release=true`، پیش‌فرض) یک GitHub Release با تگ `v<versionName>` می‌سازد.
  - فایل‌ها: APK، AAB و `SHA256SUMS.txt`؛ متن Release از `RELEASE_NOTES.md` می‌آید.
  - با `scripts/ci-github-release.py` (فقط کتابخانه استاندارد Python) انجام می‌شود، چون `gh` روی سرور نصب نیست.
  - اگر آن تگ از قبل وجود داشته باشد، خطا می‌دهد. برای نسخه بعدی، versionName و versionCode را بالا ببرید.
  - Releaseهای قدیمی تگ `v29` تا `v31` دارند (شماره‌گذاری قبلی).
- **تست امولاتور** به `/dev/kvm` با دسترسی خواندن و نوشتن برای کاربر runner نیاز دارد. اگر نباشد، با warning رد می‌شود و build شکست نمی‌خورد. برای فعال کردن: `sudo usermod -aG kvm github-runner` و بعد سرویس runner را restart کنید.
- **وضعیت:** ✅ run 5 (۲۶ سپتامبر ۲۰۲۶) موفق بود: تست‌ها، lint، APK و AAB امضاشده. حدود ۲۲ دقیقه طول کشید (اولین build، دانلود وابستگی‌ها از پراکسی SOCKS5).
  - Artifact: `ModiriatMali-v2.0.0-release-self-hosted`، حدود ۲۰ مگابایت.
  - تست امولاتور رد شد، چون `/dev/kvm` روی سرور در دسترس نیست.
  - تاریخچه شکست‌ها:
    - run 1: JDK نبود.
    - run 2: `unzip` نبود.
    - run 3: 404 از Google.
    - run 4: خروجی `Picked up JAVA_TOOL_OPTIONS` پارس نسخه javac را خراب کرد. در preflight رفع شد.

---

## ۱. خلاصه پروژه

- اپ اندروید شخصی مدیریت مالی فارسی (RTL). پیامک‌های بانکی را می‌خواند، تراکنش می‌سازد و بودجه، گزارش، دارایی و اهداف دارد.
- Kotlin + Jetpack Compose (Material 3) + Room (نسخه DB = 9) + WorkManager. بدون DI.
- ابزارها: AGP 9.3.2، Gradle 9.7.1، Kotlin 2.4.10، KSP 2.3.11، compileSdk 37 و targetSdk 36، minSdk 26، JDK 17+.
- سرور سینک اختیاری: `server/` با FastAPI + SQLite (نسخه 1.5.2) و یک `X-API-Key` مشترک.
- پکیج `com.personal.financemanager`: `data/`، `parser/`، `sms/`، `sync/`، `security/`، `export/`، `ui/`، `ui/theme/`.

## ۲. کارهای انجام‌شده (به ترتیب زمان)

### بررسی اولیه
- مشکلات پیدا شد و مستند شد. اصلاح هر کدام در بخش‌های بعد آمده است.

### سیستم طراحی (پالت «سرمه‌ای و طلایی»، انتخاب مالک)
مالک دو پالت قبلی (سبز-آبی و آبی سلطنتی) را رد کرد.
- `ui/theme/Theme.kt`:
  - ColorScheme کامل Light و Dark، ساخته‌شده با `@material/material-color-utilities` از رنگ پایه `#1F2A5C` و طلایی `#C9A227`.
  - رنگ‌های معنایی در `FinanceSemanticColors`.
- مقادیر اصلی رنگ‌ها:

| نقش | Light | Dark |
|---|---|---|
| primary | `#394377` | `#B9C3FF` |
| hero | `#162153` | `#222C5F` |
| accent طلایی روی hero | `#ECC246` | `#ECC246` |
| gold (نوار اهداف) | `#927300` | `#CEA72C` |
| درآمد / هزینه | `#006C50` / `#B7164F` | `#70DAB1` / `#FFB2BF` |
| هشدار | `#FFEEE1` / `#6B3B00` | `#4A2A0C` / `#FFDCBF` |
| background / کارت | `#FBF8FD` / `#FFFFFF` | `#131316` / `#1F1F23` |

- فونت Vazirmatn (مجوز OFL) در ۵ وزن در `res/font/`؛ متن مجوز در `assets/licenses/`.
- جداکننده هزارگان فارسی `٬` و تابع `MoneyFormatter.signed()` که با RLM جای علامت ± را در متن راست‌به‌چپ ثابت نگه می‌دارد.

### آیکن‌ها
- **آیکن برنامه** (انتخاب مالک، گزینه «ب»): کیف پول طلایی تخت روی سرمه‌ای. فایل‌ها: `ic_launcher_foreground/background/monochrome.xml` و آیکن اعلان `ic_stat_finance.xml`.
  - سابقه رد شده‌ها: سکه + نمودار گرادیانی، حرف «م» (چند نسخه).
  - اصل تصمیم: تخت، یک عنصر (کیف پول یا نمودار)، بدون گرادیان.
- **منوی پایین:** Material Symbols Rounded در `res/drawable/nav_*_{filled,outline}.xml`.

### صفحه‌ها
- **خانه** (`FinanceHomeUi.kt`):
  - کارت سرمه‌ای با «قابل خرج روزانه تا آخر ماه» (`homeSpendingPace` در `FinanceHomeLogic.kt`)
  - بنر بررسی، هشدارها، حساب‌ها، دسترسی سریع، بودجه‌ها، پرداخت‌های پیش رو، هدف بعدی و آخرین تراکنش‌ها
- **تراکنش‌ها:** کل صفحه در یک `LazyColumn` اسکرول می‌شود؛ خلاصه فشرده؛ چیپ پیشنهاد و دکمه «تأیید».
- **Review sheet:** مبلغ علامت‌دار با رنگ نوع تراکنش.
- **اهداف:** نوار پیشرفت طلایی.
- **تنظیمات:** ترتیب و استایل کارت‌ها اصلاح شد.
- **padding نوار وضعیت** در خانه اضافه شد.

### امکانات
- **دکمه‌های اعلان:**
  - «تأیید: دسته» (`NotificationActionReceiver` → `TransactionRepository.confirmSuggestion`) و «دسته دیگر».
  - نسخه عمومی روی صفحه قفل بدون مبلغ.

- **تقویم هزینه ماهانه:** `ui/FinanceCalendar.kt` (منطق: سطح‌بندی چارکی ۰ تا ۴) و `ui/FinanceCalendarUi.kt` (کارت در گزارش‌ها بعد از روند شش‌ماهه).
- **هشدار ناهمخوانی مانده:** `ui/BalanceMismatch.kt`.
  - برای هر حساب (بانک + accountHint) در ۶۰ روز اخیر، هر مانده اعلام‌شده با «مانده قبلی ± تراکنش‌های بین آن‌ها» مقایسه می‌شود.
  - کارمزد جدا (`feeAmount`) هم امتحان می‌شود. اگر بین دو مانده تراکنش TRANSFER (جهت نامعلوم) باشد، آن فاصله قضاوت نمی‌شود.
  - تلورانس: بیشترینِ ۱٬۰۰۰ تومان و ۰٫۵٪ مانده.
  - هشدار در `HomeAlerts` نمایش داده می‌شود و با لمس آن، خواندن صندوق پیامک اجرا می‌شود.
- **ویجت:** `widget/FinanceWidgetProvider.kt` (RemoteViews، بدون Glance) و `widget/FinanceWidgetContent.kt` (متن‌ها، با تست).
  - layout: `res/layout/widget_finance.xml`؛ info: `res/xml/finance_widget_info.xml`.
  - اگر قفل برنامه یا «پنهان کردن مبلغ» روشن باشد، مبلغ ماسک می‌شود.
  - به‌روزرسانی: در `MainActivity.onStop`، بعد از دریافت پیامک، بعد از تأیید از اعلان، در `PrivacySettingsActivity.onPause` و هر یک ساعت.
  - محاسبه «قابل خرج روزانه» در `homeSafeToSpend()` مشترک بین خانه و ویجت است.
- **رمزنگاری دیتابیس (SQLCipher 4.17.0):**
  - `data/DatabaseKeyStore.kt`: کلید تصادفی ۳۲ بایتی، wrap‌شده با کلید AES/GCM در Android Keystore، در SharedPreferences `finance_db_key`.
  - `data/DatabaseEncryption.kt`: وضعیت فایل را از روی هدر تشخیص می‌دهد (MISSING/PLAINTEXT/ENCRYPTED).
    - فایل plaintext با `sqlcipher_export` کپی می‌شود. تعداد ردیف همه جدول‌ها و `user_version` بررسی می‌شود، بعد جابه‌جا می‌شود.
    - هر خطا یعنی ماندن روی plaintext و تلاش دوباره در اجرای بعد.
    - اگر فایل رمزشده باشد ولی کلید در دسترس نباشد، فایل با پسوند `.unreadable-<ts>` کنار گذاشته می‌شود (حذف نمی‌شود) و اپ خالی شروع می‌کند.
  - کلید با قالب raw (`x'HEX'`) داده می‌شود، پس KDF اجرا نمی‌شود.
  - `System.loadLibrary("sqlcipher")` لازم است. در Robolectric و تست‌های JVM این کتابخانه لود نمی‌شود، پس دیتابیس plaintext می‌ماند؛ این عمدی است.
  - `RawSmsDatabaseCleaner` حالا از اتصال Room (`openHelper.writableDatabase`) استفاده می‌کند، چون SQLite فریم‌ورک فایل رمزشده را باز نمی‌کند. پشتیبان‌گیری (`FinanceDataPortability`) از قبل از `openHelper` استفاده می‌کرد و تغییری نخواست.
  - تست ابزاری: `androidTest/.../DatabaseEncryptionTest.kt`. در Workflowها همراه تست migration اجرا می‌شود (`run_migration_test=true`).

### نسخه 2.1.0: شناسایی پیامک و دسته‌بندی خودکار (۲۷ سپتامبر)
مالک یک خروجی واقعی از ۴۳۹ پیامک داد (فایل XML «SMS Backup & Restore»).
- ⚠️ **این فایل هرگز نباید وارد repo شود.** فقط به‌صورت محلی استفاده شد.
- تست‌ها و نمونه‌های داخل repo فقط شکل پیامک‌ها را دارند و همه اعداد و نام‌ها عوض شده‌اند.
- `.gitignore` الگوی `sms-*.xml` و `/private/` را نادیده می‌گیرد.

**اندازه‌گیری:** `SmsCorpusReportTest` یک تست Robolectric است که فقط با `-PsmsCorpus=<path>` اجرا می‌شود.
- همه پیامک‌ها را از مسیر واقعی `TransactionRepository.ingestSmsDetailed` (Room، جفت‌سازی context، پیشنهاد دسته) عبور می‌دهد.
- گزارش ماسک‌شده را در `app/build/reports/sms-corpus.txt` می‌نویسد.
- دستور: `./gradlew :app:testDebugUnitTest --tests '*SmsCorpusReportTest*' -PsmsCorpus=/path/sms.xml`

| معیار روی پیامک‌های واقعی | قبل | بعد |
|---|---|---|
| تراکنش ثبت‌شده | 190 | 238 |
| مهر ایران | 0 | 50 |
| جفت‌شده با پذیرنده | 74 | 106 |
| تراکنش تکراری (اعلان وام) | 2 | 0 |

**باگ‌ها و تغییرات:**
- **مهر ایران:**
  - بانک شماره حساب را بین `U+202A…U+202C` می‌گذارد و `GenericBankSmsParser.normalizeText` این‌ها را حذف نمی‌کرد، پس همه برداشت‌ها و واریزهای مهر ایران گم می‌شدند.
  - حالا همه کاراکترهای کنترل جهت (`U+202A–202E`، `U+2066–2069`، `U+061C`، `U+FEFF`) به فاصله تبدیل می‌شوند.
- **اعلان‌های وام (`BankSmsContextParser`):**
  - `LOAN_REPAYMENT` («پرداخت بدهی ش.ق»): حدود ۶ دقیقه **بعد از** پیامک برداشت می‌آید.
  - `LOAN_DISBURSEMENT` («تسهیلات … واریز شد»): تا ۱۲ ساعت **بعد از** پیامک واریز می‌آید؛ پنجره جفت‌سازی ۳۶ ساعت است و با INCOME جفت می‌شود.
  - هر دو context هستند و به تراکنش موجود برچسب می‌زنند. قبلاً تراکنش دوم می‌ساختند.
  - پیام‌های «تصویب شد» و «ثبت قرارداد شد» نادیده گرفته می‌شوند.
- **وام درآمد نیست:** `countsAsIncome()` و `isLoanDisbursement()` در `FinanceTransactionsLogic.kt`. تحلیل‌ها و حساب‌ها از این استفاده می‌کنند.
- **پرداخت خدمات ملت:** «پرداخت ⏎ <پذیرنده> ⏎ مبلغ … ⏎ رمز پویا» حالا context از نوع PURCHASE است.
- **`SmartTransactionClassifier`** (لایه عمومی) بازنویسی شد:
  - جدول قانون‌ها با تطبیق کلمه‌ای؛ اولین قانونِ منطبق برنده است.
  - اسنپ پی ← اقساط (0.90). دیجی‌پی و ترب‌پی ← اقساط (0.60).
  - پذیرنده ناشناخته ← `null`، نه «خرید».
  - `classifyBody()` برای متن خود پیامک (یارانه، حقوق، سود، قسط).
- **دسته‌ها:** دسته جدید «اقساط و بدهی» (با آیکن Payments). درآمدهای جدید: «یارانه» و «دریافت وام». `CategorySuggester` که استفاده نمی‌شد حذف شد.
- **`PersonalCategoryModel`** (لایه شخصی، در `data/`):
  - هر تراکنشِ تأییدشده‌ی مشابه به دسته خودش رأی می‌دهد. وزن رأی: پذیرنده یا طرف انتقال (۱٫۰)، یا فقط همان حساب با مبلغ تقریباً یکسان (۰٫۳۵).
  - ضریب مبلغ با کمینه ۰٫۱۵ (شباهت گاوسی روی ln نسبت مبلغ‌ها)، تکرار ماهانه در همان روز ماه ±۳ روز (×۱٫۵)، و قدیمی‌تر از ۱۸۰ روز (×۰٫۵).
  - اگر وزن برنده کمتر از ۰٫۳ یا سهمش کمتر از ۵۵٪ باشد، `null` برمی‌گرداند.
  - با فقط یک نمونه، اطمینان حداکثر ۰٫۷۸ است، یعنی زیر آستانه تأیید یک‌لمسی (۰٫۸۰).
- **اولویت پیشنهاد** (`TransactionRepository.bestSuggestion`):
  - مدل شخصی، سپس `LearningRule`، سپس قانون عمومی، سپس `classifyBody`.
  - پیشنهاد شخصی می‌بازد فقط وقتی اطمینانش کمتر از ۰٫۶ است **و** با قانون عمومی اختلاف دارد.
- **به‌روزرسانی پیشنهادها:**
  - بعد از هر تأیید یا اصلاح (`learnFromConfirmedEdit`)، و یک بار در هر اجرای اپ (`FinanceViewModel.init`)، پیشنهاد همه تراکنش‌های PENDING در ۱۲۰ روز اخیر دوباره محاسبه می‌شود (`refreshPendingSuggestions`).
  - برداشتِ بدون پذیرنده بعد از درج با `suggestFromHistoryIfUnpaired` بررسی می‌شود.
- **تست‌ها:** `RealWorldSmsShapesTest`، `SmartTransactionClassifierTest` و `PersonalCategoryModelTest` (سناریوی اسنپ مالک). مجموعاً ۱۱۲ تست.

### نسخه 2.2.0: اقساط، قانون دستی و پیشنهاد چندگزینه‌ای (۲۷ سپتامبر)
- **ردیاب اقساط:** `ui/InstallmentTracker.kt` (منطق خالص، با تست) و `ui/FinanceInstallmentsUi.kt` (رابط کاربری).
  - **ورودی:** هزینه‌هایی که دسته «اقساط و بدهی» دارند، یا `contextKind=LOAN_REPAYMENT` دارند، یا منتظر تأییدند با پیشنهاد اقساط و اطمینان حداقل ۰٫۸۵.
  - **گروه‌بندی:** بر اساس پذیرنده، طرف انتقال یا شماره قرارداد (اگر نباشد، حساب) و سپس خوشه‌بندی مبلغ با تلورانس ±۳٪.
  - **فاصله اقساط:** میانه پایینِ فاصله‌ها (فاصله‌های کمتر از ۷ روز حذف می‌شوند). پیش‌فرض ۳۰ روز است.
  - **شناسه برنامه:** پذیرنده به‌اضافه مبلغ گرد‌شده به هزار تومان.
  - **تعداد کل اقساط:** در `data/InstallmentPlanStore.kt` (SharedPreferences `installment_plans`) ذخیره می‌شود. **سینک نمی‌شود.** اگر لازم شد، به یک جدول Room منتقل شود (migration به v9).
  - **محل نمایش:** بخش «اقساط» در `FinanceWealthUi` (`WealthScreenSection.INSTALLMENTS`) و کارت در خانه. دکمه «همه اقساط» در خانه، بخش اقساط را با `requestedSection` باز می‌کند.
- **قانون دستی:** `data/UserCategoryRule.kt`.
  - به‌صورت `LearningRuleEntity` با `matchType=USER_RULE` و `matchValue="contains=…;min=…;max=…"` (مبلغ‌ها به تومان) ذخیره می‌شود.
  - مثل بقیه قانون‌ها سینک می‌شود؛ سرور هر `match_type` را قبول می‌کند.
  - اولویت در `bestSuggestion`: قانون دستی، سپس مدل شخصی، سپس LearningRule، سپس قانون عمومی. بین چند قانون منطبق، دقیق‌ترین برنده است: قانونی که بازه مبلغ دارد، سپس قانونی با متن طولانی‌تر.
  - رابط کاربری: `ui/FinanceUserRuleUi.kt`، در تب «یادگیری» مرکز پیامک.
- **پیشنهاد چندگزینه‌ای:** `PersonalCategoryModel.rank()` همه دسته‌ها را با سهمشان برمی‌گرداند.
  - در `FinanceReviewSheet` پارامتر `alternatives` اضافه شد و برای تراکنش‌های PENDING دو یا سه دسته محتمل را به‌صورت چیپ نشان می‌دهد.
  - محاسبه در `FinanceManagerAppUi` با `remember` انجام می‌شود و تغییری در دیتابیس لازم نیست.
- **تست‌ها:** `InstallmentTrackerTest` و `UserCategoryRuleTest`، و به‌روزرسانی `PersonalCategoryModelTest`. مجموعاً ۱۲۲ تست.
- **اسکرین‌شات:** `AppScreenshotTest` حالا نمونه اقساط دارد و فایل `light-8-installments.png` را هم ذخیره می‌کند.

### نسخه 2.3.0: یادآور و بدهی اقساط، میان‌بر قانون (۲۷ سپتامبر)
- **بدهی اقساط در ارزش خالص:**
  - `WealthAnalytics.build(…, installmentDebtToman)` و فیلد جدید `WealthSummary.installmentDebtToman`.
  - `FinanceAnalytics.build(…, installmentTotals)` مانده برنامه‌هایی را که تعداد کلشان وارد شده حساب می‌کند.
  - snapshot در `FinanceViewModel` حالا از `installmentTotals` هم استفاده می‌کند.
  - کارت خلاصه اقساط هشدار می‌دهد که همان وام را دوباره به‌صورت دستی ثبت نکنید.
- **یادآور اقساط:**
  - منطق خالص در `ui/InstallmentReminders.kt` با تست. مراحل:
    - DUE_SOON: کمتر از ۲ روز مانده
    - DUE_TODAY: از لحظه سررسید تا ۲۴ ساعت بعد
    - OVERDUE: بعد از ۳ روز مهلت
  - `sms/InstallmentReminderWorker.kt`: یک PeriodicWork روزانه (`installment-reminders-daily`، با سیاست KEEP)، روی کانال `installment_reminders`.
  - کلیدهای ارسال‌شده به شکل `seriesId@nextDueAt#STAGE` در SharedPreferences `installment_reminders` نگه داشته می‌شوند (حداکثر ۲۰۰ کلید)، تا هر یادآور فقط یک بار ارسال شود.
  - زمان‌بندی و ساخت کانال در `FinanceManagerApp.onCreate` انجام می‌شود.
  - ⚠️ lint خطای `MissingPermission` می‌دهد، مگر اینکه درست قبل از `notify` مجوز چک شود و `SecurityException` هم گرفته شود.
- **قانون دستی:**
  - `UserRuleDialog` مقدار اولیه می‌گیرد.
  - در `FinanceReviewSheet` پارامتر `onCreateRule` اضافه شد؛ دکمه آن فقط برای هزینه‌هایی که نام پذیرنده دارند نمایش داده می‌شود.
  - ویرایش با `saveUserRule(…, replacingRuleId)` انجام می‌شود: اگر شرط قانون عوض شود، قانون قبلی حذف می‌شود.
- **نکته اعتبارسنجی:** برای خطاهای lint به شکست تسک Gradle تکیه کنید. در فایل SARIF، فیلد `level` برای همه خطاها وجود ندارد و ممکن است خطا از قلم بیفتد.

### نسخه 2.4.0: تقسیم تراکنش، برچسب و پوشش قفل (۲۷ سپتامبر)
- **دیتابیس v9:** `MIGRATION_8_9` دو ستون `tags` و `splits` را به `transactions` اضافه می‌کند (هر دو TEXT و nullable). فایل `app/schemas/.../9.json` commit شده و Workflow این فایل را بررسی می‌کند.
  - **قاعده:** هر تغییر Entity یعنی بالا بردن نسخه DB، نوشتن Migration، commit کردن `N.json`، به‌روزرسانی مسیرهای Workflow و به‌روزرسانی `FinanceDatabaseMigrationTest`.
- **فرمت ذخیره** (`data/TransactionTags.kt`):
  - برچسب‌ها: `"الف,ب"`؛ حداکثر ۸ برچسب، هر کدام حداکثر ۲۴ کاراکتر.
  - تقسیم‌ها: `"دسته|تومان;…"`؛ حداکثر ۸ ردیف.
- **`TransactionSplits.allocate`:** مانده مبلغ به دسته اصلی تراکنش می‌رسد. اگر جمع تقسیم‌ها از کل مبلغ بیشتر باشد، به نسبت کوچک می‌شوند تا جمع همیشه درست باشد.
  - تحلیل‌ها با `categoryParts()` و `expenseByCategory()` در `FinanceAnalytics` از این استفاده می‌کنند؛ بودجه‌ها هم مقدارشان را از `categories` می‌گیرند.
- **رابط کاربری:** `ui/FinanceReviewExtrasUi.kt` شامل `TagEditor` و `SplitEditor` است.
  - در `FinanceReviewSheet`، کال‌بک `onSave` حالا یک `ReviewExtras` هم می‌گیرد.
  - تقسیم فقط برای هزینه‌های غیرانتقالی مجاز است.
  - جست‌وجو برچسب‌ها و دسته‌های تقسیم را هم پیدا می‌کند.
- **سینک:** سرور 1.5.0 با `_ensure_column` و فیلدهای `tags` و `splits` در `TransactionIn` این دو را ذخیره می‌کند.
  - `mergeRemoteTransaction` مقدار محلی را نگه می‌دارد، اگر ردیف سرور این فیلدها را نداشته باشد و `updatedAt` آن جدیدتر از نسخه محلی نباشد (یعنی ردیف از سرور قدیمی برگشته است).
- **پشتیبان:** `RESTORABLE_DATABASE_VERSIONS = 8..9`. ستون‌هایی که در فایل قدیمی نیستند null می‌شوند.
  - ⚠️ در هر ارتقای بعدی نسخه DB، این بازه را هم گسترش دهید تا پشتیبان‌های قدیمی قابل بازیابی بمانند.
- **پوشش قفل:** `MainActivity.locked` در `onCreate`، `onStart` و `onResume` از `AppSecurityCoordinator.shouldAuthenticate` محاسبه می‌شود. `LockCover` روی UI کشیده می‌شود، نه به‌جای آن، تا وضعیت صفحه از دست نرود.

### نسخه 2.5.0: گزارش برچسب، همگام‌سازی تعداد اقساط، اصلاح تکراری‌ها و Android 37 (۲۷ سپتامبر)
- **گزارش برچسب:**
  - منطق در `ui/TagReport.kt` و کارت در `ui/FinanceTagReportUi.kt`.
  - مبلغ‌ها بعد از تقسیم (split) حساب می‌شوند و انتقال‌ها حذف می‌شوند.
  - با زدن روی برچسب، `FinanceTransactionListScreen(requestedQuery = "#tag")` باز می‌شود.
- **همگام‌سازی تعداد کل اقساط:**
  - در `data/InstallmentPlanRule.kt` ذخیره می‌شود: `LearningRuleEntity` با `matchType=INSTALLMENT_PLAN`، `matchValue` = شناسه برنامه و `confirmations` = تعداد کل.
  - این ردیف‌ها از فهرست قانون‌ها در رابط کاربری فیلتر می‌شوند و `UserCategoryRule.from` برایشان null برمی‌گرداند.
  - مقادیر قدیمی `installment_plans` در SharedPreferences یک بار در `FinanceViewModel.init` منتقل می‌شوند.
- **سرور 1.5.1:** در `_upsert_transaction`، ردیف تکراریِ قدیمی دیگر `DELETE` نمی‌شود؛ tombstone می‌شود:
  - `deleted_at` و `updated_at` برابر بیشترینِ این سه قرار می‌گیرند: زمان فعلی، `MAX(updated_at)+1` و `updated_at` خود ردیف + ۱.
  - `dedupe_key` به `tombstone:<id>` تغییر می‌کند.
  - تست smoke این را بررسی می‌کند. بخش صفحه‌بندی تست حالا فقط ردیف‌های با timestamp مشترک را می‌شمارد.
- **پیام پیامک‌های تکراری:** `sms/ImportStatsStore.kt` (SharedPreferences `sms_import_stats`) نتیجه آخرین import را نگه می‌دارد و بنر `DuplicateMergeBanner` در صفحه تراکنش‌ها قابل بستن است.
- **Android 37:**
  - `compileSdk = 37`؛ پوشه پلتفرم `android-37.0` است.
  - `targetSdk` عمداً 36 ماند تا رفتار اجرایی برنامه عوض نشود.
  - SQLCipher 4.19.0.
  - Workflow و `ci-self-hosted-preflight.sh` و `setup-self-hosted-runner-ubuntu.sh` پلتفرم `platforms;android-37.0` را نصب و بررسی می‌کنند.
  - ignore مربوط به Dependabot حذف شد. build در runner `server` موفق بود (run 13).
- **شکستن فایل‌ها:** با اسکریپت خودکار و بدون تغییر رفتار؛ تست‌ها و اسکرین‌شات‌ها یکسان ماندند.
  - `FinanceWealthUi` → `FinanceWealthOverviewUi` و `FinanceWealthItemsUi` و `FinanceWealthEditorUi`
  - `FinanceGoalsUi` → `FinanceGoalSheetsUi`
  - `FinanceSmsLabUi` → `FinanceSmsLabCardsUi` و `FinancePatternEditorUi`
  - تعریف‌های top-level که جابه‌جا شدند `internal` شدند.
- **مرکز پیامک:** «Inbox» در متن‌های نمایشی به «صندوق پیامک» تغییر کرد. تست اسکرین‌شات `smsCentre` اضافه شد.

### نسخه 2.6.0: انتقال‌ها، نمودارهای گزارش، منوهای ساده‌تر (۲۸ سپتامبر)
درخواست مالک: «بعضی انتقال‌ها خرید است و بعضی به حساب خودم که نباید حساب شود»، «پیام ثبت شد تکرار می‌شود»، «نمودار بهتر»، «منوها شلوغ است»، «دیالوگ تأیید تمام‌صفحه نمی‌شود».
- **انتقال‌ها (`data/TransferCategories.kt`):**
  - `LEGACY = "انتقال"`، `OWN_OUT = "انتقال به حساب خودم"`، `OWN_IN = "انتقال از حساب خودم"`.
  - `isTransferSource(tx)`: پیامک خودش انتقال بوده (`type == TRANSFER` یا `contextKind == TRANSFER`).
  - `isTransfer(tx)` (همان `isTransferTransaction` در UI): حرکت بین حساب‌های خود کاربر، یا انتقالی که هنوز دسته واقعی نگرفته (دسته خالی یا `LEGACY`). انتقالی که کاربر «خرید» زده یک هزینه عادی است.
  - `FinanceAnalytics`: ردیف‌های `OWN_OUT`/`OWN_IN` از درآمد و هزینه حذف می‌شوند (کنار تطبیق خودکار `internalTransferTransactionIds`). ردیف‌های `LEGACY` مثل قبل هزینه حساب می‌شوند.
  - `TransactionRepository.updateTransaction` دیگر دسته را به «انتقال» اجبار نمی‌کند. تقسیم (split) فقط برای `OWN_*` غیرفعال است.
  - `SmartTransactionClassifier.classify("TRANSFER")` حالا `null` برمی‌گرداند (حدس عمومی ممکن نیست). پیشنهاد از مدل شخصی می‌آید که با `counterpartyHint` مقصد را می‌شناسد. `refreshPendingSuggestions`، `learnFromConfirmedEdit` و `UserCategoryRule` دیگر انتقال‌ها را رد نمی‌کنند. فقط `LEGACY` یاد گرفته نمی‌شود.
  - صفحه بررسی: برای انتقال، عنوان «این انتقال بابت چه بود؟»، گزینه اول `OWN_OUT` و بعد همه دسته‌های هزینه. پیشنهاد قدیمی «انتقال» در ردیف‌های PENDING نادیده گرفته می‌شود.
  - ⚠️ fixtureهای تست: ردیف انتقالِ تأییدشده دسته `"انتقال"` دارد (مثل داده واقعی قبل از 2.6.0). اگر دسته دیگری بدهید، دیگر انتقال حساب نمی‌شود.
- **پیام ذخیره:** `showSingleSnackbar` در `FinanceManagerAppUi.kt` پیام قبلی را می‌بندد و `SnackbarDuration.Short` دارد (قبلاً پیام‌های Long پشت هم صف می‌شدند و بعد از بسته شدن صفحه هم «ثبت شد» می‌آمد).
- **Bottom sheetها:** همه `ModalBottomSheet`ها `rememberModalBottomSheetState(skipPartiallyExpanded = true)` دارند. برای sheet جدید هم همین را بگذارید.
- **تنظیمات:** `SettingsSection { SMS, SYNC, BACKUP }` در `FinanceSettingsUi.kt`. صفحه اصلی تنظیمات فقط فهرست است (`SettingsNavRow`). `importRequested` خودکار بخش SMS را باز می‌کند. BackHandler هر زیرصفحه را می‌بندد.
- **خانه:** ردیف دکمه‌های سریع (`HomeQuickActions`) حذف شد؛ همه مقصدهایش در تب‌ها یا کارت‌ها بود.
- **گزارش‌ها (`ui/FinanceReportChartsUi.kt`):**
  - داده در `FinanceSnapshot.pace: SpendingPace` (جمع تجمعی روزانه، ایندکس ۰ = روز اول ماه) و `topPayees: List<PayeeTotal>`.
  - `FinanceSpendingPaceChart`: خط این ماه (رنگ primary) کنار ماه قبل (خاکستری)، با لمس/کشیدن عدد هر روز در readout بالا نمایش داده می‌شود.
  - `FinanceCategoryShareBar`: پنج دسته بزرگ با پالت ثابت (`SeriesLight`/`SeriesDark`، با اسکریپت validate_palette مهارت dataviz بررسی شد، هر دو حالت PASS؛ در حالت روشن سه رنگ کنتراست زیر 3:1 دارند و به همین دلیل legend با نام و درصد اجباری است) + «بقیه دسته‌ها» خاکستری.
  - `FinanceTopPayeesChart`: میله تک‌رنگ.
  - **باگ:** نمودار شش‌ماهه ستون‌ها را چپ‌به‌راست می‌کشید ولی برچسب ماه‌ها راست‌به‌چپ بود، پس ستون‌ها زیر ماه اشتباه بودند. حالا در RTL آینه می‌شود. Canvas خودش در RTL آینه نمی‌شود؛ در هر نمودار جدید `layoutDirection` را دستی لحاظ کنید.
  - نمودار «هفت روز اخیر» حذف شد.
- **سؤال‌های مالک:**
  - چند دسته برای یک تراکنش: از 2.4.0 با «تقسیم بین چند دسته» در صفحه بررسی ممکن است.
  - ارسال همه پیامک‌ها: لازم نیست. فقط اگر بانک یا فرستنده جدیدی باشد که الگویش شناخته نمی‌شود مفید است. در آن صورت فقط محلی و بدون commit استفاده شود.

### باگ‌های رفع‌شده
- **قفل برنامه:** `PrivacySettingsActivity` پشت گیت رفت (میان‌بر لانچر دیگر قفل را دور نمی‌زند). خاموش کردن قفل تأیید هویت می‌خواهد. دکمه برگشت در تأیید تغییر قفل فقط لغو می‌کند.
- **سینک متن پیامک:** `sync/SyncMerge.kt` هنگام pull، متن خام پیامک و sender محلی را نگه می‌دارد و سیاست «ذخیره محلی متن خام» را رعایت می‌کند.
- **سینک پروفایل:** `sync/ProfilePushPlan.kt` پروفایل را افزایشی می‌فرستد (watermark در `ServerPreferences.profilePushedThrough`)، در دسته‌های ۴۰۰تایی و به ترتیب وابستگی.
- **سرور 1.4.0:**
  - سقف لیست‌ها ۵۰۰
  - rate limit فقط برای کلید معتبر bucket جدا دارد (قبلاً کلیدهای حدسی محدودیت را دور می‌زدند)
  - `lifespan` به‌جای `on_event`

### زیرساخت
- **CI:**
  - جاب امولاتور فقط در اجرای دستی، با KVM و timeout (قبلاً روی هر push ۲۴ دقیقه گیر می‌کرد).
  - timeout برای همه جاب‌ها.
  - گروه‌بندی Dependabot برای Kotlin، KSP و AndroidX.
- **تست اسکرین‌شات** (Robolectric 4.16 + Roborazzi 1.75): `AppScreenshotTest`، فقط با `-Pscreenshots=true` اجرا می‌شود.
- **پاک‌سازی ریشه:** فایل `e v1.9.0` و دو فایل `.patch` حذف شدند؛ مستندات قدیمی به `docs/archive/` رفتند.
- **فایل‌های مرده حذف شد:** `FinanceHomeV09Ui.kt`، `finance_app_icon.xml`، `values/colors.xml`، فونت‌های Vazir قدیمی.

### اعتبارسنجی آخرین وضعیت
- `testDebugUnitTest`: همه تست‌ها موفق (۱۳۵ تست در 2.6.0؛ شامل تقویم، ناهمخوانی مانده، ویجت و تشخیص وضعیت فایل دیتابیس)
- `compileDebugAndroidTestKotlin` و `assembleRelease` (R8) موفق؛ APK ریلیز حدود ۱۰٫۶ مگابایت (SQLCipher برای ۴ ABI)
- تست ابزاری رمزنگاری در این محیط اجرا نشد (KVM ندارد)؛ باید روی runner `server` یا گوشی اجرا شود (۲ تست اسکرین‌شات در اجرای عادی حذف می‌شوند)
- `lintRelease`: ۰ خطا
- `assembleDebug`: موفق
- سرور: `smoke_test.py` موفق و `pytest` ۴ تست موفق
- YAML همه Workflowها معتبر است
- اسکرین‌شات Light و Dark همه صفحه‌ها در `docs/screenshots/` بررسی شد

## ۳. کارهای باقی‌مانده
**نیاز به مالک:**
- [ ] دانلود APK امضاشده از Release `v2.6.0` و نصب روی گوشی (قبلش از داخل اپ پشتیبان رمزدار بگیرید). بعد از نصب یک بار «خواندن صندوق پیامک» اجرا شود تا تراکنش‌های مهر ایرانِ جاافتاده اضافه شوند.
- [ ] (اختیاری) فعال کردن KVM روی سرور برای تست‌های migration و رمزنگاری
- [ ] تست روی گوشی واقعی:
  - قفل و بیومتریک (صفحه‌های جدید Compose)
  - مهاجرت خودکار دیتابیس به نسخه رمزشده روی گوشی‌ای که نسخه قبلی نصب است (**قبلش از داخل برنامه پشتیبان رمزدار بگیرید**)
  - ویجت (افزودن به صفحه اصلی، ماسک شدن با قفل)
  - دکمه‌های اعلان، دسترسی پیامک، TalkBack و فونت بزرگ
- [ ] استقرار سرور 1.5.1 (برای سینک برچسب، تقسیم و حذف تکراری‌ها روی دستگاه‌های دیگر)

**دسته‌بندی، قدم‌های بعدی (پیشنهادشده به مالک):**
- [x] ردیاب اقساط (2.2.0)، بدهی در ارزش خالص و یادآور سررسید (2.3.0)، همگام‌سازی تعداد کل اقساط (2.5.0)
- [x] قانون دستی (2.2.0)، ویرایش قانون و ساخت قانون از صفحه بررسی (2.3.0)
- [x] پیشنهاد چندگزینه‌ای (2.2.0)
- [x] تقسیم یک تراکنش بین چند دسته و برچسب (2.4.0)، گزارش برچسب (2.5.0)
- [x] انتقال به حساب خود در مقابل پرداخت با دسته واقعی (2.6.0)
- [x] نمودارهای گزارش: سرعت خرج، سهم دسته‌ها، بیشترین پرداخت‌ها (2.6.0)
- [x] ساده‌سازی تنظیمات و خانه (2.6.0)
- [ ] (پیشنهاد) پیشنهاد خودکار «انتقال به حساب خودم» وقتی واریزِ هم‌مبلغ در حساب دیگر کاربر پیدا شد (الان فقط از گزارش حذف می‌شود، دسته پیشنهاد نمی‌شود)
- [ ] (پیشنهاد) صفحه تراکنش‌ها هنوز شلوغ است: بنر بررسی + چیپ‌ها + کارت جمع؛ می‌شود کارت جمع را جمع‌شدنی کرد
- [ ] برداشت‌های کارتیِ بدون پیامک پذیرنده (حدود ۱۴۴ مورد در پیامک‌های مالک) فقط با تأییدهای کاربر دسته می‌گیرند

**فنی (اختیاری):**
- [x] ارتقای compileSdk به 37 و SQLCipher به 4.19 (2.5.0)
- [x] مرکز پیامک: متن فارسی و آمار خواناتر (2.5.0)
- [x] شکستن فایل‌های بزرگ UI: دارایی، اهداف و مرکز پیامک (2.5.0). `FinanceTransactionsUi` (حدود ۱۱۰۰ خط) هنوز یک فایل است
- [x] بنر «ادغام پیامک‌های تکراری» (2.5.0)
- [x] باگ حذف سخت تراکنش تکراری روی سرور (سرور 1.5.1)
- [ ] **Navigation Compose و ViewModel جدا برای هر صفحه:** عمداً انجام نشد.
  - یک بازنویسی معماری بزرگ است و برای کاربر فایده مستقیمی ندارد.
  - بدون تست روی گوشی ریسک دارد: حالت تب‌ها، بازگشت و undo باید دوباره پیاده شوند.
  - اگر برنامه صفحه‌های بیشتری پیدا کند، ارزش انجامش را پیدا می‌کند.
- [ ] **targetSdk 37:** نیاز به بررسی تغییرات رفتاری اندروید ۳۷ و تست روی گوشی دارد.
- [ ] **اسکرین‌شات ویجت:** Robolectric نمی‌تواند RemoteViews را رندر کند؛ باید روی گوشی گرفته شود.

## ۴. راه‌اندازی محیط (برای AI یا توسعه‌دهنده)

### Android SDK در محیط ابری Claude Code
دسترسی شبکه محیط روی Full است.
```bash
SDK=$HOME/android-sdk; mkdir -p $SDK/cmdline-tools && cd /tmp
curl -sSo clt.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
unzip -qo clt.zip -d $SDK/cmdline-tools && mv $SDK/cmdline-tools/cmdline-tools $SDK/cmdline-tools/latest
yes | $SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK --licenses
$SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK "platform-tools" "platforms;android-36" "build-tools;36.0.0"
cd <repo> && echo "sdk.dir=$SDK" > local.properties     # local.properties در .gitignore است
./gradlew --no-daemon :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

### اسکرین‌شات واقعی از اپ (امولاتور در این محیط ممکن نیست، چون `/dev/kvm` ندارد)
```bash
./gradlew :app:testDebugUnitTest -Pscreenshots=true --tests '*AppScreenshotTest*'
# خروجی: app/build/screenshots/*.png
```

### سرور
```bash
python3 -m venv .venv && .venv/bin/pip install -r server/requirements-dev.txt
FINANCE_DATA_DIR=/tmp/d FINANCE_BACKUP_DIR=/tmp/b .venv/bin/python server/smoke_test.py
.venv/bin/python -m pytest -q server/tests
```

## ۵. خطاها و نکاتی که AI بعدی باید بداند
- **دانلود Robolectric:** دانلودکننده داخلی Robolectric از پراکسی محیط عبور نمی‌کند (`Failed to fetch maven artifact org.robolectric:android-all-instrumented:15-robolectric-13954326-i7`).
  - راه‌حل: jar و pom را با curl از `https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented/<ver>/` در `~/.m2/repository/org/robolectric/android-all-instrumented/<ver>/` بگذارید.
- **timeout در capture:** `captureToImage()` در Robolectric timeout می‌دهد؛ از `captureRoboImage` (Roborazzi) استفاده شود.
- **پراکسی مالک:** پیشنهاد استفاده از پراکسی `127.0.0.1:10808` مربوط به VPN روی کامپیوتر مالک بود و در کانتینر ابری وجود ندارد. سیاست شبکه نباید دور زده شود.
- **شکل جداکننده:** `٬` (U+066C) در Vazirmatn شبیه ویرگول دیده می‌شود. این رفتار درست است.
- **علامت مبلغ:** هر رشته مبلغ علامت‌دار باید با `MoneyFormatter.signed()` ساخته شود، نه با `"−" + ...`.
- **تغییر Entity:** یعنی افزایش نسخه DB، نوشتن Migration، commit اسکیمای جدید در `app/schemas/...`، و به‌روزرسانی مسیر `8.json` در هر دو Workflow.
- **SQLCipher و compileSdk:** نسخه 4.18 و بالاتر `minCompileSdk=37` دارد. از 2.5.0 `compileSdk = 37` است، پس 4.19 مشکلی ندارد؛ compileSdk را پایین نیاورید.
- **Maven Central و 429:** `repo.maven.apache.org` گاهی 429 می‌دهد. اجرای دوباره کافی است.
- **دسترسی مستقیم به فایل دیتابیس ممنوع:** هیچ کدی نباید `finance_manager.db` را با `android.database.sqlite.SQLiteDatabase` باز کند. همیشه از `FinanceDatabase.get(context).openHelper` استفاده شود.
- **SHA-256 wrapper:** هش `gradle-wrapper.jar` در هر دو Workflow چک می‌شود.
- **منبع طراحی:** mockup بوم در `docs/design-mockup/*.dc.html` (فرمت ابزار طراحی claude.ai). مقایسه لوگوها در `docs/screenshots/logo-options*.png`.
- **ابزارک‌های رنگ و آیکن** در این جلسه با اسکریپت‌های موقت ساخته شدند (در repo نیستند):
  - رنگ‌ها با `@material/material-color-utilities@0.3.0`: `TonalPalette.fromInt(seed)` و `Blend.harmonize`.
  - آیکن‌ها: ابتدا SVG ساخته شد و بعد با اسکریپت پایتون به VectorDrawable تبدیل شد. کد مسیرها در XMLها خواناست.
