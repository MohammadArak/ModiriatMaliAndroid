# مدیریت مالی — ModiriatMali

شاخهٔ بهبود فعلی برای آزمون است؛ انتشار عمومی جدید انجام نشده است. اپ پایه 2.6.0/code27، سرور1.6.0 و Room9 است. [وضعیت ادامهٔ کار](docs/AI_CONTINUATION_HANDOFF_FA.md)، [راهنمای APK آزمایشی](docs/TEST_APK_GUIDE_FA.md) و [راهنمای انتشار](docs/RELEASE_GUIDE_FA.md) مرجع جاری‌اند.

اپ Android برای مدیریت مالی شخصی با Jetpack Compose + Room و پردازش پیامک بانکی، بودجه، گزارش، اهداف، دارایی/بدهی و Sync اختیاری با FastAPI.

```text
versionCode = 27
versionName = 2.6.0 (debug: 2.6.0-test)
minSdk = 26
compileSdk = 37 / targetSdk = 36
```

![صفحه خانه](docs/screenshots/light-1-home.png)

## قابلیت‌های اصلی

- طراحی Material 3 با پالت سرمه‌ای و طلایی، فونت وزیرمتن، حالت روشن و تیره
- خانه با «قابل خرج روزانه تا آخر ماه»، حساب‌ها، پرداخت‌های پیش رو و بودجه‌ها
- تأیید دسته پیشنهادی مستقیم از اعلان (بدون باز کردن برنامه)

- داشبورد مالی Responsive با حالت مخفی‌کردن مبلغ‌ها
- تراکنش‌ها با جست‌وجوی فارسی، فیلتر، Review، Swipe و Undo
- تشخیص پیامک بانکی، گزارش Inbox و ساخت/تست Pattern از نمونه واقعی
- فیلتر OTP و پیام‌های امنیتی
- گزارش شمسی، مقایسه ماه‌ها، بودجه پیش‌بینانه و تشخیص خرج غیرعادی
- دارایی، بدهی، طلب، Net Worth و اهداف مالی
- قفل برنامه، جلوگیری از Screenshot و سیاست نگهداری متن خام SMS
- Sync اختیاری HTTPS با API Key نگهداری‌شده در Android Keystore
- Backup رمزگذاری‌شده و Restore داخل برنامه
- CSV تراکنش‌ها برای Excel
- Release APK/AAB امضاشده با GitHub Actions
- اجرای Debug/Release روی Ubuntu Self-hosted Runner با Artifact و SHA-256
- CI خودکار server، unit/lint/KSP و آزمون‌های Room9/SQLCipher روی Emulator؛ اجرای native شرط انتشار است.
- شناسهٔ پایدار اقساط با تفکیک/انتقال پرداخت و حفظ موارد قدیمی مبهم
- Sync v2 با حفظ هر دو نسخهٔ تعارض و انتخاب کاربر، receipt و ACK هر رکورد
- اسکرین‌شات واقعی از برنامه روی JVM: `./gradlew :app:testDebugUnitTest -Pscreenshots=true --tests '*AppScreenshotTest*'` (خروجی در `app/build/screenshots/`)

## Backup و Export

در تنظیمات، بخش **پشتیبان و خروجی** وجود دارد.

Backup:

- AES-256-GCM
- PBKDF2-HMAC-SHA256
- Password حداقل 8 نویسه
- بدون متن خام SMS
- بدون API Key
- بازیابی داخل Transaction دیتابیس

CSV نیز با Storage Access Framework ساخته می‌شود، بنابراین برای ذخیره فایل نیازی به Permission عمومی Storage نیست.

## باز کردن پروژه

پوشه‌ای را در Android Studio باز کنید که این فایل‌ها مستقیماً در آن باشند:

```text
settings.gradle.kts
gradlew
gradlew.bat
app/
server/
.github/
```

پیش‌نیاز پیشنهادی:

- JDK 17
- Android SDK Platform 37.0
- Build Tools 36.0.0
- اینترنت در اولین Gradle Sync

## Debug APK روی Windows

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

خروجی:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Release محلی

`keystore.properties.example` را به `keystore.properties` کپی کنید و مقادیر واقعی را وارد کنید؛ این فایل در Git Commit نمی‌شود.

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
```

خروجی‌ها:

```text
app\build\outputs\apk\release\app-release.apk
app\build\outputs\bundle\release\app-release.aab
```

## GitHub Actions

فقط یک Workflow وجود دارد. این Workflow **دستی** است (روی push اجرا نمی‌شود) و روی runner خودمیزبان `server` اجرا می‌شود:

```text
.github/workflows/android-self-hosted.yml
Actions → Android Build & Release (server) → Run workflow
```

- `build_mode=debug`: تست، lint و APK دیباگ به‌صورت Artifact.
- `build_mode=release` روی `main`: APK و AAB امضاشده، به‌همراه GitHub Release با تگ `v<versionName>`.

راهنمای نصب ابزارها، ثبت Runner و اجرای Debug/Release:

```text
docs/SELF_HOSTED_RUNNER_UBUNTU_FA.md
```

### Debug

Workflow در حالت Debug:

1. سرور را Smoke Test می‌کند.
2. Unit Test اجرا می‌کند.
3. `lintRelease` اجرا می‌کند.
4. Debug APK می‌سازد.
5. Room Schema نسخه 8 را تولید و Artifact می‌کند.
6. Migration v1 → v8 را روی Emulator API 35 تست می‌کند.

### Release

Release فقط در اجرای دستی `build_mode=release` انجام می‌شود و به این Secrets نیاز دارد:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

خروجی Release:

```text
ModiriatMali-v2.0.0-release.apk
ModiriatMali-v2.0.0.aab
ModiriatMaliAndroid-v2.0.0-source.zip
SHA256SUMS.txt
```

راهنمای دقیق جایگزینی پروژه در Repository قبلی، حفظ Git history، ساخت Keystore و گرفتن APK/AAB:

```text
docs/RELEASE_GUIDE_FA.md
```

## Room و Migration

Database فعلی Version 8 است. Migrationهای 1→2 تا 7→8 ثبت شده‌اند. تست Instrumented جدید یک Database واقعی Version 1 می‌سازد، تمام Migrationها را تا Version 8 اجرا می‌کند، داده نمونه را بررسی می‌کند و جدول‌ها/ستون‌ها/Foreign Key نهایی را کنترل می‌کند.

`exportSchema = true` فعال است و Snapshot نسخه 8 داخل پروژه ثبت شده است:

```text
app/schemas/com.personal.financemanager.data.FinanceDatabase/8.json
```

هر دو Workflow قبل از Release بررسی می‌کنند که Snapshot تولیدشده با فایل Commit‌شده تفاوت نداشته باشد.

## امنیت

- Android Cloud Backup و Device Transfer برای داده اپ غیرفعال‌اند.
- Cleartext HTTP غیرفعال است.
- API Key سرور با Android Keystore نگهداری می‌شود.
- Backup کاربر رمزگذاری می‌شود و API Key/raw SMS را شامل نمی‌شود.
- Release با R8 و Resource Shrinking ساخته می‌شود.
- Keystore، APK/AAB، runtime DB و local configها در `.gitignore` هستند.

## Server

سرور Sync اختیاری است.

```powershell
cd server
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
$env:FINANCE_API_KEY='CHANGE-ME-TO-A-LONG-RANDOM-KEY'
$env:FINANCE_ADMIN_API_KEY='CHANGE-ME-TO-A-DIFFERENT-ADMIN-KEY'
uvicorn main:app --host 127.0.0.1 --port 8100
```

برای استفاده اینترنتی، سرور را پشت TLS معتبر و Reverse Proxy امن قرار دهید.

## مستندات

- وضعیت پروژه، تصمیم‌ها و ادامه کار: `docs/PROJECT_REVIEW_HANDOFF_FA.md`
- طرح بصری (mockup): `docs/design-mockup/` و اسکرین‌شات‌ها: `docs/screenshots/`
- راهنمای Release: `docs/RELEASE_GUIDE_FA.md` · Runner شخصی: `docs/SELF_HOSTED_RUNNER_UBUNTU_FA.md`
- مستندات نسخه‌های قبل: `docs/archive/`
