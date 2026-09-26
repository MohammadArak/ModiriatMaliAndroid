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
**وضعیت:** مالک ساختار طرح را تأیید کرد و پالت «سرمه‌ای و طلایی» را انتخاب کرد. مراحل ۱ و ۲ پیاده‌سازی (سیستم طراحی و نوار پایین) و بازطراحی آیکن انجام شد. جزئیات در بخش ۴.۶ آمده است.

**پالت رنگ — انتخاب نهایی مالک: «ب · سرمه‌ای و طلایی» (پیاده‌سازی شد)**
تاریخچه: سبز-آبی (رد شد) ← آبی سلطنتی `#2A56D6` (رد شد) ← چهار گزینه جدید روی بوم (`docs/design-mockup/Palettes.dc.html`). صفحه‌ها فعلاً با گزینه «الف» (پیشنهاد) رنگ شده‌اند. همه گزینه‌ها با `@material/material-color-utilities` ساخته شده‌اند؛ درآمد، هزینه و هشدار با `Blend.harmonize` هماهنگ شده‌اند و کنتراست متن‌ها ≥ 4.5:1 است.

| گزینه | hero | primary (دکمه) | primaryContainer / on | background / کارت / border | درآمد / هزینه |
|---|---|---|---|---|---|
| **الف · بنفش شب** (پیشنهاد، سبک Nubank) | `#2D0077` | `#6A3ED3` | `#E8DDFF` / `#3A0093` | `#FDF8FD` / `#FFFFFF` / `#E7E0EC` | `#006C50` / `#B7164F` |
| ب · سرمه‌ای و طلایی | `#162153` | `#394377` | `#DDE1FF` / `#222C5F` + طلایی `#EBC23E` | `#FBF8FD` / `#FFFFFF` / `#E3E1EC` | `#006C50` / `#B7164F` |
| ج · زغالی و مرجانی (سبک Monzo) | `#201A18` | `#AE3108` | `#FFDBD1` / `#731B00` | `#FFF8F6` / `#FFFFFF` / `#F5DED8` | `#306B19` / `#910900` |
| د · گرافیتی و لیمویی (سبک Revolut) | `#1B1C17` | `#1B1C17` (متن `#C5F259`) | `#C5F259` / `#263500` | `#FBF9F1` / `#FFFFFF` / `#E2E4D4` | `#2E6B1A` / `#AA3700` |

جزئیات گزینه الف (Light): onSurface `#1C1B1E`، onSurfaceVariant `#49454E`، outline `#7A757F`، surfaceContainer `#F1ECF1`، surfaceContainerHigh `#ECE7EB`، progress track `#E6E1E6`. هشدار: `#8C4F00` روی `#FFEEE1`. info: `#F5EEFF` با آیکن `#521DBB`. طیف دسته‌ها: `#6A3ED3` `#845AEE` `#9D79FF` `#B69CFF` `#CFBDFF` `#E8DDFF`. نمودار: درآمد `#006C50`، هزینه `#FF869F`.
Dark (الف): primary `#CFBDFF`، onPrimary `#3A0093`، primaryContainer `#521DBB`، background `#141316`، surface `#1C1B1E`، surfaceContainer `#201F22`، onSurface `#E6E1E6`، onSurfaceVariant `#CAC4CF`، درآمد `#70DAB1`، هزینه `#FFB2BF`.
ساخت دوباره: `node pal.mjs "<seed>"` با `@material/material-color-utilities@0.3.0` (رنگ پایه الف `#6B3FD4`).

**بررسی اپ‌های مشابه (۲۶ سپتامبر) — الگوهایی که به طرح اضافه شد یا باید در کد پیاده شود:**
| منبع | الگو | وضعیت در طرح |
|---|---|---|
| Monzo | قابل خرج روزانه تا آخر ماه | ✅ در کارت اصلی خانه |
| Simple، Monzo، Emma | پرداخت‌های پیش رو و تشخیص اشتراک‌ها | ✅ خانه + اعلان یادآوری |
| Axio (Walnut)، آنالیزا | همه کارت‌ها و حساب‌ها یک‌جا با مانده آخرین پیامک | ✅ ردیف «حساب‌ها» در خانه |
| PennyWise، Axio | تأیید یا تغییر دسته مستقیم از اعلان (notification actions) | ✅ صفحه «اعلان‌ها». در کد: `NotificationHelper` + BroadcastReceiver برای action |
| PennyWise، Banktrack | تشخیص پیامک تکراری (شماره مرجع، مبلغ و زمان نزدیک) و نمایش شفاف ادغام | ✅ بنر در تراکنش‌ها. منطق dedupe در کد هست |
| Banktrack | تشخیص ناهمخوانی مانده و اصلاح با یک لمس | ⏳ برای بعد |
| Money Manager (Realbyte) | نمای تقویمی ماه (هزینه هر روز) | ⏳ پیشنهاد برای تب گزارش‌ها |
| Cashew | Material You، انتخاب رنگ تأکیدی توسط کاربر، چیدمان قابل تنظیم خانه | ⏳ انتخاب رنگ در تنظیمات (dynamic color اختیاری) |
| ابزارک‌ها (Origin، Skwad) | ویجت صفحه اصلی: قابل خرج امروز و آخرین تراکنش | ⏳ با Glance پس از ری‌دیزاین |
| Cleo و Emma | بینش‌ها به زبان ساده و قابل اقدام | ✅ کارت‌های بینش در گزارش‌ها |
| YNAB (نقد کاربران) | تغییر مداوم UI و کلیک‌های اضافه در ثبت تراکنش، کاربران را ناراضی می‌کند | اصل طراحی: مسیر تأیید تراکنش حداکثر ۱ لمس |
| بازار ایران | مبالغ بزرگ به تومان، نمایش فشرده («۴۵ م») در جاهای کم‌جا، تبدیل ریال/تومان شفاف | ✅ |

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

**مسیر فعال‌سازی دسترسی:** در claude.ai/code (یا تب Code اپ Claude یا اپ دسکتاپ)، دکمه ابر با نام محیط (Default) بالای کادر پیام ← نگه‌داشتن ماوس روی محیط ← آیکن چرخ‌دنده ← در دیالوگ **Update cloud environment**، بخش **Network access** را روی **Custom** بگذارید ← در **Allowed domains** بنویسید `dl.google.com` ← تیک **Also include default list of common package managers** را بزنید ← ذخیره. اگر در جلسه فعلی اعمال نشد (آزمون: `curl -I https://dl.google.com`)، یک جلسه جدید روی همین برنچ باز کنید. گزینه ساده‌تر: **Full** (همه دامنه‌ها).

**مانع فعلی:** محیط ابری Claude Code به `dl.google.com` دسترسی ندارد (پراکسی پاسخ 403 می‌دهد)، پس Android SDK نصب نمی‌شود و بیلد محلی ممکن نیست. `maven.google.com` در دسترس است. راه‌حل: مالک `dl.google.com` را در Network access محیط اضافه کند، یا هر مرحله با CI گیت‌هاب (PR به `main`) تأیید شود.

## ۴.۶ پیشرفت پیاده‌سازی ری‌دیزاین (۲۶ سپتامبر)

### انجام‌شده
- [x] **مرحله ۱: سیستم طراحی** (`ui/theme/Theme.kt`)
  - ColorScheme کامل Light و Dark با پالت سرمه‌ای و طلایی. primary `#394377`، tertiary طلایی `#755B00`، hero `#162153`، accent طلایی روی hero `#ECC246`.
  - رنگ‌های معنایی جدید (`hero`، `heroAccent`، `gold`، `goldContainer`، `onExpenseContainer`، `transferContainer`، `chartIncome`، `chartExpense`). فیلدهای گرادیان قدیمی `heroStart/Middle/End` حذف شدند.
  - فونت **Vazirmatn** در ۵ وزن (`res/font/vazirmatn_*.ttf`، مجوز در `assets/licenses/Vazirmatn-OFL.txt`). فایل‌های Vazir قدیمی که استفاده نمی‌شدند حذف شدند.
  - Typography و Shapes جدید.
  - رنگ دسته‌ها در `categoryTint()` هماهنگ با رنگ اصلی و با نسخه Dark. نمودار دسته‌ها از طیف سرمه‌ای استفاده می‌کند.
  - کارت اصلی خانه و دارایی رنگ یکدست `hero` گرفتند (گرادیان حذف شد). یک باگ کنتراست رفع شد: کارت دارایی در Dark پس‌زمینه روشن با متن سفید داشت.
  - رنگ‌های XML (status/navigation bar، splash) به‌روز شدند.
- [x] **مرحله ۲: نوار پایین**
  - آیکن‌ها از Material Symbols Rounded (Apache 2.0) در `res/drawable/nav_*_{filled,outline}.xml`: پر برای تب انتخاب‌شده و خطی برای بقیه.
  - تب دارایی آیکن قلک (savings) و تب گزارش‌ها آیکن donut گرفت.
  - Badge استاندارد M3 با شمارش تا ۹۹+ و توضیح برای TalkBack.
  - نوار با رنگ `surfaceContainer` و indicator `primaryContainer`.
- [x] **آیکن برنامه بازطراحی شد:** سکه طلایی با نمودار میله‌ای سرمه‌ای روی پس‌زمینه گرادیان سرمه‌ای.
  - فایل‌ها: `ic_launcher_background.xml`، `ic_launcher_foreground.xml`، نسخه تک‌رنگ `ic_launcher_monochrome.xml` (themed icon اندروید ۱۳+) و آیکن اعلان `ic_stat_finance.xml` با همان نماد.
  - پوشه `mipmap-anydpi-v33` حذف شد؛ `v26` حالا تگ monochrome دارد. `values/colors.xml` و `finance_app_icon.xml` که استفاده نمی‌شدند حذف شدند.
  - پیش‌نمایش: `docs/screenshots/app-icon.png`.
- [x] کد مرده `FinanceHomeV09Ui.kt` حذف شد.
- [x] **اسکرین‌شات واقعی از اپ روی JVM** (`app/src/test/.../ui/AppScreenshotTest.kt`، با Robolectric 4.16 و Roborazzi 1.75):
  - اجرا: `./gradlew :app:testDebugUnitTest -Pscreenshots=true --tests '*AppScreenshotTest*'`
  - خروجی: `app/build/screenshots/` (Light و Dark، ۵ تب). نسخه فعلی در `docs/screenshots/` کپی شده.
  - بدون `-Pscreenshots=true` این تست از اجرای عادی حذف می‌شود تا CI کند نشود.

**اعتبارسنجی این مرحله:**
- `testDebugUnitTest`: ۶۸ تست موفق
- `lintRelease`: ۰ خطا (۴۲ هشدار قبلی از نوع KTX و نسخه وابستگی‌ها)
- `assembleDebug`: موفق
- اسکیمای Room تغییری نکرد

### باقی‌مانده (به ترتیب)
- [x] **مرحله ۳: صفحه خانه** (`FinanceHomeUi.kt`، بازنویسی کامل):
  - کارت سرمه‌ای شامل خالص ماه، کاشی‌های درآمد و هزینه، چیپ وضعیت سینک، و «قابل خرج در هر روز تا آخر ماه» به رنگ طلایی
  - بنر بررسی با یک لمس، هشدار بودجه و هزینه غیرعادی
  - ردیف افقی «حساب‌ها» با مانده آخرین پیامک، دسترسی سریع، بودجه‌های پرمصرف، پرداخت‌های پیش رو (۱۰ روز)، هدف بعدی و آخرین تراکنش‌ها
  - منطق در `FinanceHomeLogic.kt`: `homeSpendingPace` (گرد به هزار)، `homeDaysLeftInMonth`، `homeUpcomingPayments`؛ ۵ تست جدید
  - `PersianDateFormatter.fullDayLabel` و `shortDayMonth` اضافه شد
  - جداکننده هزارگان فارسی `٬` در `MoneyFormatter.grouped`
  - اسکرین‌شات کامل خانه: `docs/screenshots/light-0-home-full.png`
  - اعتبارسنجی: ۷۱ تست موفق، lint بدون خطا
- [x] **لوگو: مالک گزینه «ب · کیف پول طلایی» را انتخاب کرد و پیاده شد** (پس‌زمینه تخت `#162153`، کیف طلایی `#E9B93A`، بند `#2D386A`؛ نسخه‌های monochrome و اعلان هم هست). سابقه گزینه‌ها:
  - سابقه: سکه و نمودار با گرادیان رد شد؛ لوگوهای حرف «م» (هم گرادیانی و هم تخت) رد شدند. مالک گفت: «م ساده نباشد؛ یک المان مثل کیف پول یا نمودار باشد».
  - گزینه‌های فعلی (تخت، سرمه‌ای و طلایی) در `docs/screenshots/logo-options-v3.png`: الف کیف پول + برگه نمودار (پیشنهاد)، ب کیف پول طلایی، ج کیف پول سرمه‌ای روی طلایی، د کارت نمودار، ه نمودار دایره‌ای.
  - SVG منبع در scratchpad ساخته شد (`el.py`). بعد از انتخاب، باید به VectorDrawable تبدیل شود: `ic_launcher_foreground.xml` (مختصات 108، محدوده امن 66)، پس‌زمینه تخت `#162153` (بدون گرادیان)، `ic_launcher_monochrome.xml` و `ic_stat_finance.xml` با همان شکل.
  - اصول (از بررسی اپ‌های موفق): تخت، یک عنصر، بدون گرادیان و متن، خوانا در ۴۸px.
- [x] **مرحله ۴ (بخش اول): صفحه تراکنش‌ها**
  - هدر، جست‌وجو، بنر، فیلترها، خلاصه و نوار ابزار داخل همان `LazyColumn` قرار گرفتند و با لیست اسکرول می‌شوند. قبلاً ثابت بودند و فقط نوار باریکی برای لیست می‌ماند.
  - خلاصه به یک ردیف فشرده سه‌ستونه تبدیل شد.
  - جست‌وجو به شکل pill پرشده درآمد.
  - بنر بررسی با رنگ هشدار.
  - تراکنش منتظر: چیپ «پیشنهاد: دسته · درصد اطمینان» و دکمه پر «تأیید».
  - برچسب «منتظر تأیید» در ردیف‌ها.
- [ ] مرحله ۴ (بخش دوم): Review sheet (`FinanceTransactionReviewUi.kt`) طبق mockup، و بنر «ادغام پیامک‌های تکراری».
- [ ] نکته باز: جای علامت منفی در متن‌های راست‌به‌چپ یکدست نیست. در ردیف‌ها «۸۵۰٬۰۰۰−» و در کارت خانه «+۲۴٬۵۰۰٬۰۰۰» است. باید یک تابع مشترک با bidi isolate (`\u2068…\u2069`) در `MoneyFormatter` ساخته شود.
- [ ] مرحله ۵: گزارش‌ها و بودجه (نمودار شش‌ماهه، نوار دسته‌ها، کارت بینش).
- [ ] مرحله ۶: دارایی و اهداف. نوار پیشرفت اهداف به رنگ طلایی `gold` باشد.
- [ ] مرحله ۷: تنظیمات و مرکز پیامک. مرحله ۸: صفحات امنیت از View به Compose.
- [ ] اکشن‌های اعلان («تأیید: خوراک» و «دسته دیگر») در `NotificationHelper` + receiver.
- [ ] بعد از اتمام: `versionCode` حداقل 21 (نسخه 1.10.0 قبلاً روی دستگاه‌ها ممکن است نصب باشد)، CHANGELOG و RELEASE_NOTES، و اجرای CI.
- [ ] باگ‌های بخش ۳ (قفل برنامه، پاک شدن rawSms، سینک پروفایل ۵۰۰+) هنوز باز هستند.

## ۵. خطاها و نکاتی که AI بعدی باید بداند

- **راه‌اندازی بیلد در محیط ابری Claude Code** (دسترسی شبکه محیط روی Full است):
  ```bash
  SDK=$HOME/android-sdk; mkdir -p $SDK/cmdline-tools && cd /tmp
  curl -sSo clt.zip https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
  unzip -qo clt.zip -d $SDK/cmdline-tools && mv $SDK/cmdline-tools/cmdline-tools $SDK/cmdline-tools/latest
  yes | $SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK --licenses
  $SDK/cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK "platform-tools" "platforms;android-36" "build-tools;36.0.0"
  echo "sdk.dir=$SDK" > local.properties   # local.properties در .gitignore است
  ```
  - JDK 21 موجود کار می‌کند. `/dev/kvm` وجود ندارد، پس امولاتور عملی نیست و برای دیدن UI از تست اسکرین‌شات استفاده کنید.
  - **خطای شناخته‌شده:** دانلودکننده داخلی Robolectric از پراکسی عبور نمی‌کند (`Failed to fetch maven artifact org.robolectric:android-all-instrumented:15-robolectric-13954326-i7`). راه‌حل: jar و pom را با curl از `https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented/<ver>/` در `~/.m2/repository/org/robolectric/android-all-instrumented/<ver>/` بگذارید.
  - **خطای شناخته‌شده:** `captureToImage()` در Robolectric timeout می‌دهد؛ به‌جای آن `captureRoboImage` از Roborazzi استفاده شود.
- تست سرور محلی:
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
