# بررسی ساختار پروژه و فایل تحویل — ModiriatMaliAndroid

تاریخ بررسی: ۲۶ سپتامبر ۲۰۲۶ — Branch: `claude/eloquent-bardeen-s4mcli` (هم‌سطح `main` در کامیت `0f681bf`)

این فایل برای ادامه کار توسط توسعه‌دهنده یا یک AI دیگر نوشته شده است. در این مرحله **هیچ کدی تغییر نکرده**؛ فقط بررسی انجام شد و همین فایل اضافه شد.

---

## ۱. خلاصه پروژه (برای AI جدید)

- اپ اندروید شخصی مدیریت مالی فارسی (RTL) که پیامک‌های بانکی را می‌خواند، تراکنش می‌سازد، دسته‌بندی/بودجه/دارایی/اهداف دارد.
- Kotlin + Jetpack Compose (Material 3) + Room (نسخه DB = 8) + WorkManager. بدون DI (ساخت دستی Repository/ViewModel).
- AGP 9.3.2، Gradle 9.7.1، Kotlin 2.4.10، KSP 2.3.11، compileSdk/targetSdk 36، minSdk 26، JDK 17.
- سرور سینک اختیاری: `server/` با FastAPI + SQLite، احراز هویت با یک `X-API-Key` مشترک.
- پکیج: `com.personal.financemanager` — ساختار: `data/`، `parser/`، `sms/`، `sync/`، `security/`، `export/`، `ui/`.
- CI: `.github/workflows/android-apk.yml` (GitHub-hosted) و `android-self-hosted.yml` (دستی، Ubuntu self-hosted).

## ۲. کارهای انجام‌شده در این بررسی

1. مرور کامل ساختار فایل‌ها، تاریخچه git و فایل‌های مستندات.
2. بررسی وضعیت GitHub Actions (از طریق API).
3. خواندن کد سینک (کلاینت و سرور)، امنیت/قفل برنامه، دیتابیس و Migrationها.
4. اجرای تست‌های سرور به‌صورت محلی: `smoke_test.py` موفق، `pytest` سه تست موفق.
5. بازتولید عملی دو باگ سرور/سینک با TestClient (بخش ۳).
6. بیلد اندروید محلی اجرا **نشد** (Android SDK در محیط نیست)؛ مرجع سلامت بیلد، آخرین اجرای CI روی `main` است که جاب `verify` آن موفق بوده.

---

## ۳. مشکلات پیدا شده (به ترتیب اولویت)

### 🔴 بحرانی

**A. ری‌دیزاین Material 3 (v1.10.0) عملاً برگشت خورده است.**
- کامیت `54701cf` ری‌دیزاین و نسخه `1.10.0 / versionCode 20` را اضافه کرد؛ کامیت آخر `0f681bf` («Fix build…») کد UI را به حالت قبل از آن (v1.9.0) برگرداند و `versionCode` را به 19 کاهش داد.
- `git diff 0b4af3b HEAD -- app/src` فقط ~۳۲ خط تفاوت دارد، یعنی UI فعلی همان نسخه قبل از Material 3 است.
- اما `ModiriatMaliAndroid_UIUX_Material3_v1.10.0.patch` و `docs/UI_UX_MATERIAL3_REDESIGN_FA.md` هنوز در ریپو هستند و گمراه‌کننده‌اند.
- اگر APK نسخه 1.10.0 (versionCode 20) روی گوشی نصب شده باشد، نسخه فعلی (19) **قابل نصب روی آن نیست** (downgrade).
- تصمیم لازم از مالک: یا پچ را دوباره اعمال و خطاهای کامپایلش را رفع کنیم، یا پچ و مستندات 1.10 را حذف و نسخه بعدی را حداقل versionCode 21 بگذاریم.

**B. دور زدن قفل برنامه (App Lock) بدون احراز هویت.**
- `security/SecurityBootstrapProvider.kt:50` برای `PrivacySettingsActivity` گیت را اجرا نمی‌کند.
- این Activity از طریق میان‌بر لانچر («حریم خصوصی») مستقیم باز می‌شود و در `security/PrivacySettingsActivity.kt:71` خاموش کردن قفل هیچ تأیید هویتی نمی‌خواهد.
- سناریو: گوشی باز → نگه‌داشتن آیکون → «حریم خصوصی» → خاموش کردن قفل → باز کردن اپ بدون اثر انگشت.
- راه‌حل: برای خاموش کردن قفل (و تغییر تنظیمات حساس) `PrivacyGateActivity` را با نتیجه اجرا کنید، یا گیت را برای این Activity هم فعال کنید.

**C. پاک شدن متن خام پیامک و sender محلی بعد از اولین سینک.**
- سرور به‌صورت پیش‌فرض (`ALLOW_RAW_SMS_SYNC=false`) `raw_sms` را خالی ذخیره می‌کند (بازتولید شد: pull مقدار `''` برمی‌گرداند).
- در `sync/SyncWorker.kt:73-74` بعد از push، ردیف خود کاربر دوباره pull می‌شود و چون `remote.updatedAt >= local.updatedAt` است، `upsertFromServer` (REPLACE) ردیف محلی را با `rawSms=""` و sender ماسک‌شده بازنویسی می‌کند.
- نتیجه: تنظیم «نگه‌داشتن پیامک خام به‌صورت محلی» بعد از سینک بی‌اثر می‌شود و بازآموزی/تشخیص الگو داده از دست می‌دهد.
- راه‌حل: در merge، اگر ردیف محلی وجود دارد `rawSms`/`sender` محلی را حفظ کنید (مثلاً `remote.copy(rawSms = local.rawSms, sender = local.sender)`)، یا برای ردیف تغییرنکرده (updatedAt برابر) اصلاً REPLACE نکنید.

### 🟠 مهم

**D. سینک پروفایل بعد از ۵۰۰ آیتم برای همیشه شکست می‌خورد.**
- `server/security_hardening.py:17` هر لیست را به ۵۰۰ آیتم محدود می‌کند (بازتولید شد: ۵۰۱ قانون یادگیری → HTTP 422).
- ولی `SyncWorker.kt:116` در **هر** سینک **همه** قوانین یادگیری، بودجه‌ها، دارایی‌ها، اهداف و حرکت‌های اهداف را یکجا می‌فرستد. Pydantic هم ۵۰۰۰/۲۰۰۰۰ را مجاز می‌داند (ناسازگاری).
- محدودیت ۱ مگابایت بدنه هم زودتر از این اعداد پر می‌شود.
- راه‌حل: پروفایل را هم مثل تراکنش‌ها افزایشی (فقط تغییرکرده‌ها، با `updated_at` یا وضعیت PENDING) و در دسته‌های ≤۵۰۰ ارسال کنید؛ Pull پروفایل را هم صفحه‌بندی کنید.

**E. جاب Migration در CI گیر می‌کند.**
- در `.github/workflows/android-apk.yml:172` دستور `adb wait-for-device` هیچ timeoutی ندارد؛ در آخرین اجرا روی `main` جاب ۲۴ دقیقه در «Boot emulator» ماند و run لغو شد، پس جاب Release هم اجرا نشد.
- این جاب روی هر push و PR هم اجرا می‌شود و هزینه/زمان زیادی دارد.
- راه‌حل: فعال‌سازی KVM با قانون udev (نه `chmod`)، `timeout` برای `wait-for-device`، `timeout-minutes` برای جاب، یا استفاده از `reactivecircus/android-emulator-runner`؛ اجرای آن فقط روی `workflow_dispatch`/Release یا تغییر در `data/`.

**F. PRهای Dependabot در ~۲ ثانیه شکست می‌خورند.**
- PRهای ۲۴ (compose plugin 2.4.20) و ۲۵ (uvicorn 0.53.0): همه جاب‌ها قبل از اجرای هر step شکست خورده‌اند و لاگ ندارند. محتمل‌ترین علت: محدودیت billing/دقیقه‌های Actions حساب (باید در Settings → Billing بررسی شود).
- جدا از این: ارتقای `org.jetbrains.kotlin.plugin.compose` به‌تنهایی با `kotlin-gradle-plugin` در `build.gradle.kts` (2.4.10) ناهمخوان می‌شود. در `dependabot.yml` باید گروه‌بندی (`groups`) برای Kotlin/KSP/Compose-compiler تعریف شود.

### 🟡 متوسط

**G. فایل‌های ناخواسته در ریشه ریپو**
- `e v1.9.0` (نام با یک کاراکتر نامرئی U+F022): خروجی رنگی `git show --stat` است که اشتباهاً commit شده → حذف شود.
- دو فایل `.patch` (≈۲۶۸KB): پچ Windows CI دیگر معتبر نیست (CI به Ubuntu رفته)؛ پچ Material 3 طبق تصمیم بند A.
- مستندات پراکنده و تکراری در ریشه: `HANDOFF_STATUS_FA.md`، `PROJECT_AUDIT_FA.md`، `RELEASE_AUDIT.md`، `RELEASE_NOTES.md`، `STEP06_SECURITY_PRIVACY_SYNC_FA.md` → بهتر است به `docs/` منتقل و یکی شوند.

**H. معماری UI**
- فایل‌های بسیار بزرگ: `FinanceWealthUi.kt` (۱۵۸۳ خط)، `FinanceGoalsUi.kt` (۱۴۳۷)، `FinanceSmsLabUi.kt` (۱۲۳۸)، `FinanceTransactionsUi.kt` (۱۰۴۸).
- کد مرده: `FinanceHomeScreenV09` (کل فایل `FinanceHomeV09Ui.kt`)، `FinanceCategoryChart` و `FinanceNetWorthMiniCard` جایی استفاده نمی‌شوند.
- یک `FinanceViewModel` برای همه صفحات؛ بدون Navigation Compose و DI.
- دو سیستم UI موازی: صفحات امنیت (`PrivacyGateActivity`، `PrivacySettingsActivity`) با View سنتی و `LinearLayout` دستی ساخته شده‌اند، باقی اپ Compose است.
- منطق امنیت داخل یک `ContentProvider` (`SecurityBootstrapProvider`) پیاده شده، به‌جای `FinanceManagerApp`؛ این روش غیرمعمول و سخت‌فهم است.
- گیت قفل در `onActivityResumed` با `post` باز می‌شود، پس محتوای اپ برای یک لحظه قبل از گیت دیده می‌شود.

**I. سرور**
- Rate-limit بر اساس hash کلید ارسالی و قبل از احراز هویت است؛ با هر کلید تصادفی یک bucket جدید ساخته می‌شود و محدودیت دور زده می‌شود. برای درخواست‌های احراز نشده باید بر اساس IP محدود شود.
- `request.body()` در middleware وقتی `Content-Length` نیست (chunked) کل بدنه را قبل از بررسی حجم در حافظه می‌خواند.
- `@app.on_event("startup")` (`server/main.py:143`) منسوخ است؛ از `lifespan` استفاده شود.
- Dedupe سرور ردیف تکراری را **حذف سخت** می‌کند؛ دستگاه‌های دیگر هیچ‌وقت از حذف آن مطلع نمی‌شوند و نسخه تکراری نزدشان می‌ماند.
- کل سیستم با یک API Key مشترک کار می‌کند (بدون کاربر/دستگاه) و حل تعارض با ساعت کلاینت‌ها است (LWW).
- وابستگی‌ها قدیمی: `uvicorn 0.35.0`، و در اندروید `androidx.biometric 1.1.0`.

**J. دیتابیس و سایر موارد**
- دیتابیس Room رمزنگاری نشده است (داده مالی plaintext روی دستگاه؛ فقط sandbox اندروید محافظ است). برای اپ مالی، SQLCipher قابل بررسی است.
- فقط اسکیمای نسخه 8 ذخیره شده؛ برای نسخه‌های 1..7 JSON وجود ندارد، پس `MigrationTestHelper` قابل استفاده نیست (تست فعلی دستی DB نسخه 1 می‌سازد که قابل قبول است).
- `ServerPreferences.snapshot()` در هر تغییر SharedPreferences رمزگشایی Keystore انجام می‌دهد و در ViewModel روی main thread صدا زده می‌شود. کلید API هم داخل state UI نگه داشته می‌شود.
- مجوزهای `READ_SMS`/`RECEIVE_SMS` انتشار در Google Play را عملاً ناممکن می‌کنند (برای استفاده شخصی مشکلی نیست).
- ترافیک cleartext کاملاً بسته است و Worker فقط `https://` می‌پذیرد؛ برای سرور داخل شبکه خانگی، گواهی TLS لازم است (در README صریح گفته شود).

---

## ۴. مراحل باقی‌مانده (پیشنهاد ترتیب اجرا)

1. [ ] **تصمیم مالک درباره Material 3** (بند A): اعمال دوباره پچ یا حذف آن + تعیین versionCode بعدی (≥ 21 اگر 1.10.0 نصب شده).
2. [ ] رفع دور زدن قفل (بند B) + تست دستی روی گوشی.
3. [ ] حفظ rawSms/sender محلی در merge سینک (بند C) + تست واحد برای merge.
4. [ ] سینک پروفایل افزایشی و دسته‌ای (بند D) + هماهنگ‌کردن محدودیت‌های Pydantic و middleware + تست سرور برای بیش از ۵۰۰ آیتم.
5. [ ] اصلاح جاب Migration در CI (بند E).
6. [ ] بررسی billing Actions و گروه‌بندی Dependabot (بند F)، سپس rebase/بستن PRهای ۲۴ و ۲۵.
7. [ ] پاک‌سازی ریشه ریپو (بند G) و حذف کد مرده (بند H).
8. [ ] بهبودهای سرور (بند I).
9. [ ] بعداً (اختیاری): شکستن فایل‌های بزرگ UI، Navigation Compose، ViewModel جدا برای هر صفحه، DI (مثلاً Hilt/Koin)، رمزنگاری DB.

## ۴.۵ ری‌دیزاین UI/UX (درخواست مالک — ۲۶ سپتامبر)

مالک خواسته طراحی تمیز با UI/UX عالی داشته باشیم و Material 3 را ترجیح می‌دهد.

**تصمیم:** ادامه با Material 3. اپ همین حالا هم روی `androidx.compose.material3` است و نیازی به کتابخانه دیگر نیست. پچ قدیمی `ModiriatMaliAndroid_UIUX_Material3_v1.10.0.patch` دوباره اعمال **نمی‌شود**: با کد فعلی تداخل دارد (`git apply --check` در ۸ فایل شکست می‌خورد) و CI همان کامیت (`54701cf`) هم قرمز بوده است. ری‌دیزاین از نو و مرحله‌به‌مرحله انجام می‌شود.

**طرح بصری (mockup):** پنج صفحه خانه، تراکنش‌ها، بررسی تراکنش (bottom sheet)، گزارش‌ها و دارایی/اهداف. سورس HTML طرح در `docs/design-mockup/*.dc.html` است و نسخه قابل مشاهده روی بوم claude.ai منتشر شده (لینک خصوصی مالک).
**وضعیت:** مالک ساختار طرح را تأیید کرد و پالت رنگ عوض شد (نسخه آبی سلطنتی روی بوم). مرحله بعد: پیاده‌سازی در کد.

**پالت نهایی — «آبی سلطنتی» (تأیید مالک: رنگ‌بندی قبلی سبز-آبی رد شد)**
رنگ‌ها با `@material/material-color-utilities` از رنگ پایه `#2A56D6` ساخته شده‌اند (همان الگوریتم Material Theme Builder). رنگ‌های درآمد، هزینه و هشدار با `Blend.harmonize` با رنگ اصلی هماهنگ شده‌اند. کنتراست متن‌ها ≥ 4.5:1 بررسی شد (primary روی سفید 6.2، income 6.4، expense 6.5).

| نقش (M3) | Light | Dark |
|---|---|---|
| primary / onPrimary | `#2653D3` / `#FFFFFF` | `#B6C4FF` / `#00277F` |
| primaryContainer / onPrimaryContainer | `#DCE1FF` / `#00277F` | `#003AB2` / `#DCE1FF` |
| کارت اصلی خانه (hero) | `#001E67` + متن سفید، متن کم‌رنگ `#B6C4FF` | `#00277F` |
| background / surface | `#FAF8FF` / `#FFFFFF` | `#121318` / `#1A1B21` |
| surfaceContainer (نوار پایین، جداکننده) | `#EFEDF4` | `#1E1F25` |
| surfaceContainerHigh (جست‌وجو) | `#E9E7EF` | `#292A2F` |
| onSurface / onSurfaceVariant | `#1A1B21` / `#444651` | `#E3E1E9` / `#C5C5D3` |
| outline / outlineVariant | `#757682` / `#E1E1EF` | `#8F909C` / `#444651` |
| error / badge | `#BA1A1A` | `#FFB4AB` |
| income / container / onContainer | `#006C50` / `#DDF5EA` / `#00513B` | `#70DAB1` / `#00513B` / `#BCFFE1` |
| expense / container / onContainer | `#B7164F` / `#FFECEE` / `#900039` | `#FFB2BF` / `#900039` / `#FFD9DE` |
| warning / container / onContainer | `#8C4F00` (نوار `#D07D1B`) / `#FFEEE1` / `#6B3B00` | `#FFB874` / `#6B3B00` / `#FFDCBF` |
| transfer | خنثی: `#444651` روی `#EFEDF4` | `#C5C5D3` روی `#292A2F` |
| info card | `#EFF0FF` + آیکن `#003AB2` | `#003AB2` |
| نمودار: درآمد / هزینه | `#006C50` / `#FF869F` (روشنایی متفاوت، مناسب کوررنگی) | `#70DAB1` / `#FF869F` |
| طیف دسته‌ها (به ترتیب سهم) | `#2653D3` `#466DED` `#6889FF` `#90A7FF` `#B6C4FF` `#DCE1FF` | همان |

**الگوهای UX برگرفته از اپ‌های دیگر (بررسی ۲۶ سپتامبر):**
- **Monzo:** «قابل خرج روزانه تا آخر ماه»، یعنی (مانده − پرداخت‌های پیش رو) ÷ روزهای باقی‌مانده. این مقدار داخل کارت اصلی خانه نمایش داده می‌شود.
- **Simple و Monzo:** بخش «پرداخت‌های پیش رو» (قبض و اشتراک تکرارشونده) در خانه. داده آن از منطق پرداخت‌های تکرارشونده موجود در `FinanceAnalytics` می‌آید.
- لیست تراکنش‌ها گروه‌بندی‌شده بر اساس روز، با جمع هر روز و جدیدترین در بالا.
- وضعیت‌ها صریح نمایش داده می‌شوند: منتظر تأیید، همگام‌شده و خطا، هم با برچسب متنی و هم با رنگ.
- رنگ هیچ‌وقت تنها نشانه نیست: علامت +/−، آیکن و برچسب هم کنار آن هست.
- طراحی برای جلسه‌های کوتاه و استفاده با یک دست: اقدام اصلی پایین صفحه، ناحیه لمس ≥ ۴۸dp، نمایش تدریجی جزئیات (مثلاً متن پیامک در بخش جمع‌شونده).
- Copilot Money و Monarch: داشبورد با بخش‌بندی ثابت و خلاصه‌های قابل اسکن. شخصی‌سازی ویجت‌ها فعلاً در دامنه کار نیست.

- فونت: **Vazirmatn** (جانشین Vazir، مجوز OFL). فایل‌های `res/font/vazir_*.ttf` موجودند ولی در `Theme.kt` از `FontFamily.SansSerif` استفاده شده، یعنی فونت اصلاً اعمال نمی‌شود. باید `FontFamily(Font(R.font.…))` ساخته و به Typography داده شود.
- شکل‌ها: کارت‌ها ۲۲–۲۸dp، چیپ ۱۰dp، دکمه‌ها pill. حداقل ناحیه لمس ۴۸dp.
- مبلغ‌ها همیشه با علامت +/− و آیکن، نه فقط رنگ (دسترس‌پذیری).
- Dark theme از همین توکن‌ها مشتق شود. Dynamic color (Android 12+) فقط به‌صورت گزینه در تنظیمات باشد و رنگ‌های درآمد و هزینه ثابت بمانند.

**برنامه پیاده‌سازی (هر مرحله یک کامیت، بعد از هر مرحله بیلد و CI):**
1. سیستم طراحی: `ui/theme/Theme.kt` (رنگ Light/Dark، فونت Vazirmatn، Typography، Shapes) و `FinanceDesignSystem.kt` (کامپوننت‌های مشترک: SectionCard، MoneyText، TransactionRow، ProgressRow، InsightCard، AppTopBar).
2. پوسته اپ: NavigationBar طبق طرح (pill indicator و badge)، و در صورت امکان Navigation Compose به‌جای `when(tab)`.
3. خانه ← 4. تراکنش‌ها و Review sheet ← 5. گزارش‌ها و بودجه ← 6. دارایی و اهداف ← 7. تنظیمات و مرکز پیامک ← 8. صفحات امنیت (`PrivacyGate`/`PrivacySettings`) از View به Compose.
9. حذف کد مرده (`FinanceHomeV09Ui.kt` و …) و شکستن فایل‌های بزرگ‌تر از ۱۰۰۰ خط.

**نکته پراکسی:** مالک پیشنهاد داد از پراکسی `127.0.0.1:10808` استفاده شود. این پورت مربوط به VPN روی کامپیوتر خود مالک است و در کانتینر ابری وجود ندارد (بررسی شد: connection refused). دور زدن سیاست شبکه محیط هم مجاز نیست. راه درست، افزودن دامنه در تنظیمات محیط است.

**مانع فعلی:** محیط ابری Claude Code به `dl.google.com` دسترسی ندارد (پراکسی پاسخ 403 می‌دهد)، پس Android SDK نصب نمی‌شود و بیلد محلی ممکن نیست. `maven.google.com` در دسترس است. راه‌حل: مالک `dl.google.com` را در Network access محیط اضافه کند، یا هر مرحله با CI گیت‌هاب (PR به `main`) تأیید شود.

## ۵. خطاها و نکاتی که AI بعدی باید بداند

- محیط Claude Code ابری Android SDK ندارد؛ بیلد اندروید را فقط CI یا ماشین محلی تأیید می‌کند. تست سرور محلی کار می‌کند:
  ```bash
  python3 -m venv .venv && .venv/bin/pip install -r server/requirements-dev.txt
  .venv/bin/python server/smoke_test.py && .venv/bin/python -m pytest -q server/tests
  ```
- `main.py` در زمان import پوشه‌های `data/` و `backups/` را می‌سازد؛ برای تست `FINANCE_DATA_DIR` و `FINANCE_BACKUP_DIR` را روی مسیر موقت بگذارید.
- آخرین CI موفق روی `main`: جاب `verify` در run `34216029576` (unit test + lintRelease + assembleDebug سبز). جاب Migration در همان run گیر کرد و لغو شد.
- لاگ جاب‌های Dependabot از API قابل دریافت نیست (404) چون قبل از اجرای step شکست خورده‌اند.
- SHA-256 فایل `gradle-wrapper.jar` در هر دو workflow چک می‌شود؛ با تغییر wrapper، هر دو را به‌روز کنید.
- هر تغییر در Entityها یعنی: افزایش نسخه DB، نوشتن Migration، commit اسکیمای جدید در `app/schemas/...` و به‌روزرسانی مسیر `8.json` در هر دو workflow.
- نام فایل `e v1.9.0` یک کاراکتر نامرئی دارد؛ برای حذف از `git rm -- "e v1.9.0"*` استفاده کنید.
- وضعیت قبلی پروژه و جزئیات Release در `HANDOFF_STATUS_FA.md` است (مربوط به ۸ سپتامبر و نسخه 1.9.0؛ به برگشت خوردن Material 3 اشاره‌ای نمی‌کند).
