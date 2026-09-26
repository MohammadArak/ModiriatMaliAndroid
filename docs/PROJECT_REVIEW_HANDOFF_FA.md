# فایل تحویل پروژه — ModiriatMali v2.0.0

آخرین به‌روزرسانی: ۲۶ سپتامبر ۲۰۲۶ · Branch: `claude/eloquent-bardeen-s4mcli` (هنوز در `main` ادغام نشده)

این فایل برای ادامه کار توسط توسعه‌دهنده یا یک AI دیگر نوشته شده است. شامل کارهای انجام‌شده، کارهای باقی‌مانده، خطاهای شناخته‌شده و تصمیم‌هایی است که مالک باید بگیرد.

---

## ۰. تصمیم‌هایی که مالک باید بگیرد ✋

| # | موضوع | پیشنهاد |
|---|---|---|
| 1 | **ادغام در `main`:** همه تغییرات روی برنچ `claude/eloquent-bardeen-s4mcli` است. | یک PR به `main` باز شود تا CI کامل اجرا شود. به AI بگویید «PR بساز». |
| 2 | **اجرا نشدن GitHub Actions:** PRهای Dependabot (۲۴ و ۲۵) از ۱۱ سپتامبر در ~۲ ثانیه و بدون لاگ شکست می‌خورند. محتمل‌ترین علت، محدودیت billing یا دقیقه‌های Actions حساب است. | در GitHub: Settings → Billing and plans → Actions بررسی شود. بعد PRهای ۲۴ و ۲۵ بسته شوند؛ Dependabot حالا به‌روزرسانی‌های Kotlin را گروهی می‌سازد. |
| 3 | **Release امضاشده:** چهار Secret امضا (`ANDROID_KEYSTORE_BASE64`، `ANDROID_KEYSTORE_PASSWORD`، `ANDROID_KEY_ALIAS`، `ANDROID_KEY_PASSWORD`) لازم است. | طبق `docs/RELEASE_GUIDE_FA.md` تنظیم و Workflow `Android CI & Release` با `build_mode=release` از `main` اجرا شود. |
| 4 | **نسخه:** `versionName = 2.0.0`، `versionCode = 21`. عدد 21 انتخاب شد چون نسخه 1.10.0 (versionCode 20) ممکن است روی گوشی نصب باشد. | اگر نام دیگری می‌خواهید (مثلاً 1.11.0) بگویید. versionCode باید حداقل 21 بماند. |
| 5 | **سرور همگام‌سازی:** نسخه 1.4.0 سرور تغییر کرده (محدودیت‌ها و rate limit). اپ جدید با سرور قدیم هم کار می‌کند. | سرور را با کد جدید `server/` دوباره اجرا کنید. اگر سرور پشت reverse proxy است، rate limit برای درخواست‌های بدون کلید معتبر بر اساس IP پراکسی حساب می‌شود؛ در این حالت هدر `X-Forwarded-For` باید پیکربندی شود. |
| 6 | **صفحات امنیت** (`PrivacyGateActivity` و `PrivacySettingsActivity`) هنوز با View قدیمی ساخته شده‌اند، نه Compose؛ ظاهرشان با بقیه اپ یکدست نیست. | عمداً دست نخوردند: شامل بیومتریک هستند و بدون تست روی گوشی واقعی تغییرشان ریسک دارد. اگر بخواهید بازنویسی به Compose انجام می‌شود، ولی بعدش تست روی گوشی لازم است. |
| 7 | **رنگ پویا (Material You):** رنگ‌بندی ثابت سرمه‌ای و طلایی است و از والپیپر گوشی رنگ نمی‌گیرد. | پیشنهاد: ثابت بماند (هویت برند). اگر گزینه‌ای در تنظیمات می‌خواهید بگویید. |
| 8 | **امکانات پیشنهادی بعدی** (از بررسی رقبا): ویجت صفحه اصلی (قابل خرج امروز)، نمای تقویمی هزینه‌ها، تشخیص ناهمخوانی مانده حساب، رمزنگاری دیتابیس (SQLCipher). | کدام‌ها اولویت دارند؟ |
| 9 | **تست روی گوشی واقعی** لازم است: بیومتریک و قفل، دکمه‌های اعلان، دسترسی پیامک، TalkBack و فونت بزرگ. | بعد از نصب APK دیباگ از CI، این موارد را بررسی و ایرادها را گزارش کنید. |

---

## ۱. خلاصه پروژه

- اپ اندروید شخصی مدیریت مالی فارسی (RTL). پیامک‌های بانکی را می‌خواند، تراکنش می‌سازد و بودجه، گزارش، دارایی و اهداف دارد.
- Kotlin + Jetpack Compose (Material 3) + Room (نسخه DB = 8) + WorkManager. بدون DI.
- ابزارها: AGP 9.3.2، Gradle 9.7.1، Kotlin 2.4.10، KSP 2.3.11، compileSdk/targetSdk 36، minSdk 26، JDK 17+.
- سرور سینک اختیاری: `server/` با FastAPI + SQLite (نسخه 1.4.0) و یک `X-API-Key` مشترک.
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
- `testDebugUnitTest`: ۸۲ تست، بدون خطا (۲ تست اسکرین‌شات در اجرای عادی حذف می‌شوند)
- `lintRelease`: ۰ خطا
- `assembleDebug`: موفق
- سرور: `smoke_test.py` موفق و `pytest` ۴ تست موفق
- YAML همه Workflowها معتبر است
- اسکرین‌شات Light و Dark همه صفحه‌ها در `docs/screenshots/` بررسی شد

## ۳. کارهای باقی‌مانده (اختیاری یا منوط به تصمیم)
- [ ] تصمیم‌های بخش ۰
- [ ] بازنویسی صفحات امنیت با Compose (تصمیم ۶)
- [ ] مرکز پیامک (`FinanceSmsLabUi.kt`، ۱۲۰۰ خط) و گزارش‌ها رنگ جدید را گرفته‌اند ولی چیدمانشان بازطراحی نشده. ظاهرشان قابل قبول است.
- [ ] شکستن فایل‌های بزرگ UI (بیش از ۱۰۰۰ خط): `FinanceWealthUi`، `FinanceGoalsUi`، `FinanceSmsLabUi`، `FinanceTransactionsUi`
- [ ] Navigation Compose و ViewModel جدا برای هر صفحه (الان یک `FinanceViewModel` برای همه است)
- [ ] بنر «ادغام پیامک‌های تکراری» که در mockup هست؛ منطق dedupe در کد وجود دارد ولی آماری برای نمایش ثبت نمی‌شود
- [ ] امکانات بخش ۰ بند ۸
- [ ] در ادغام سینک، حذف تکراری روی سرور حذف سخت است و دستگاه‌های دیگر مطلع نمی‌شوند (باگ قدیمی و کم‌اهمیت)
- [ ] محتوای برنامه در لحظه باز شدن، قبل از نمایش گیت قفل، برای یک لحظه دیده می‌شود (گیت با `post` باز می‌شود؛ باگ قدیمی و کم‌اهمیت)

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
- **SHA-256 wrapper:** هش `gradle-wrapper.jar` در هر دو Workflow چک می‌شود.
- **منبع طراحی:** mockup بوم در `docs/design-mockup/*.dc.html` (فرمت ابزار طراحی claude.ai). مقایسه لوگوها در `docs/screenshots/logo-options*.png`.
- **ابزارک‌های رنگ و آیکن** در این جلسه با اسکریپت‌های موقت ساخته شدند (در repo نیستند):
  - رنگ‌ها با `@material/material-color-utilities@0.3.0`: `TonalPalette.fromInt(seed)` و `Blend.harmonize`.
  - آیکن‌ها: ابتدا SVG ساخته شد و بعد با اسکریپت پایتون به VectorDrawable تبدیل شد. کد مسیرها در XMLها خواناست.
