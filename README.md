# مدیریت مالی — ModiriatMali v1.10.0

اپ Android برای مدیریت مالی شخصی با Jetpack Compose + Room و پردازش پیامک بانکی، بودجه، گزارش، اهداف، دارایی/بدهی و Sync اختیاری با FastAPI.

```text
versionCode = 20
versionName = 1.10.0
minSdk = 26
compileSdk / targetSdk = 36
```

## بازطراحی Material 3 در 1.10.0

- زبان بصری جدید Material 3 با سطوح tonal، گوشه‌های هماهنگ و سلسله‌مراتب تایپوگرافی یکپارچه
- ناوبری Adaptive: NavigationBar در موبایل و NavigationRail در عرض‌های بزرگ
- بازطراحی کامل صفحه بررسی تراکنش با اسکرول واقعی، Header/Action ثابت و رفتار درست کنار کیبورد
- تبدیل صفحه تراکنش‌ها به یک LazyColumn واحد تا هدر، فیلترها و لیست در همه ارتفاع‌ها اسکرول شوند
- بازنویسی صفحه امنیت و حریم خصوصی با Compose و محدودیت عرض Responsive
- یکپارچه‌سازی Selectorهای گزارش، دارایی و مرکز پیامک با کنترل‌های Material جدید
- بازطراحی Home، Settings و کارت‌های مشترک بر پایه Design System واحد

## قابلیت‌های اصلی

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
- تست Migration واقعی Database v1 → v8 روی Emulator در CI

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
- Android SDK 36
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

Workflow:

```text
.github/workflows/android-apk.yml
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
ModiriatMali-v1.10.0-release.apk
ModiriatMali-v1.10.0.aab
ModiriatMaliAndroid-v1.10.0-source.zip
SHA256SUMS.txt
```

راهنمای دقیق جایگزینی پروژه در Repository قبلی، حفظ Git history، ساخت Keystore و گرفتن APK/AAB:

```text
docs/RELEASE_GUIDE_FA.md
```

## Room و Migration

Database فعلی Version 8 است. Migrationهای 1→2 تا 7→8 ثبت شده‌اند. تست Instrumented جدید یک Database واقعی Version 1 می‌سازد، تمام Migrationها را تا Version 8 اجرا می‌کند، داده نمونه را بررسی می‌کند و جدول‌ها/ستون‌ها/Foreign Key نهایی را کنترل می‌کند.

`exportSchema = true` فعال است. اولین Debug Workflow فایل زیر را تولید می‌کند:

```text
app/schemas/com.personal.financemanager.data.FinanceDatabase/8.json
```

برای Release نهایی آن فایل را از Artifact `room-schema-v1.10.0` داخل Repository Commit کنید.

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
