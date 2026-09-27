# راهنمای نهایی GitHub، Build و Release — ModiriatMali v2.2.0

این نسخه برای انتشار با GitHub Actions آماده شده است. Workflow فقط دستی اجرا می‌شود و روی runner خودمیزبان `server` اجرا می‌شود (نه runnerهای GitHub):

```text
.github/workflows/android-self-hosted.yml
```

نسخه فعلی:

```text
versionCode = 23
versionName = "2.2.0"
```

## 1) روش پیشنهادی برای آپدیت همان Repository قبلی بدون از دست‌دادن تاریخچه

بهترین روش این است که Repository قبلی را در یک پوشه تازه Clone کنید و فقط محتویات پروژه را جایگزین کنید. پوشه `.git` دست‌نخورده می‌ماند، بنابراین تمام Commitهای قدیمی حفظ می‌شوند.

### Windows PowerShell

فرض کنید ZIP نهایی را Extract کرده‌اید و پوشه داخلی پروژه این مسیر است:

```text
C:\Projects\ModiriatMaliAndroid_UIUX_Step07_Release_Final
```

و آدرس Repository قدیمی:

```text
https://github.com/USERNAME/REPOSITORY.git
```

دستورات:

```powershell
cd C:\Projects

git clone https://github.com/USERNAME/REPOSITORY.git ModiriatMali-repo
cd .\ModiriatMali-repo

git checkout main
git pull --ff-only origin main

$src = "C:\Projects\ModiriatMaliAndroid_UIUX_Step07_Release_Final"

# این Clone تازه است؛ فقط .git را نگه می‌داریم تا history قبلی حفظ شود.
Get-ChildItem -Force | Where-Object { $_.Name -ne ".git" } | Remove-Item -Recurse -Force
Get-ChildItem -LiteralPath $src -Force | Copy-Item -Destination . -Recurse -Force

git status
git add -A
git diff --cached --stat
git commit -m "Release v2.2.0"
git push origin main
```

اگر branch اصلی Repository شما `master` است، به‌جای `main` همان `master` را استفاده کنید.

قبل از `git commit` حتماً `git status` را بررسی کنید و مطمئن شوید این فایل‌ها Commit نمی‌شوند:

```text
local.properties
keystore.properties
*.jks
*.keystore
*.apk
*.aab
server/data/
server/backups/
```

`.gitignore` پروژه این موارد را پوشش می‌دهد.

## 2) اولین Build تستی در GitHub

بعد از Push:

1. Repository را در GitHub باز کنید.
2. وارد تب **Actions** شوید.
3. Workflow با نام **Android Build & Release (server)** را باز کنید.
4. **Run workflow** را بزنید.
5. branch را `main` قرار دهید.
6. `build_mode = debug` را انتخاب کنید.

Workflow این موارد را انجام می‌دهد:

- Smoke test سرور FastAPI/SQLite
- Android Unit Tests
- `lintRelease`
- ساخت Debug APK
- تولید Room Schema نسخه 8
- اجرای تست Migration (v1 تا v8) و رمزنگاری دیتابیس روی Emulator API 35. اختیاری است (`run_migration_test`) و روی سرور `/dev/kvm` لازم دارد.

بعد از سبزشدن Workflow، دو Artifact مهم خواهید داشت:

```text
ModiriatMali-v2.2.0-debug-self-hosted   (شامل APK دیباگ، room-schema-v8.json و SHA256SUMS.txt)
```

داخل Artifact اول:

```text
ModiriatMali-v2.2.0-debug.apk
```

این APK برای نصب و تست مستقیم روی گوشی مناسب است.

## 3) کنترل Room Schema داخل Repository

Snapshot نسخه 8 از قبل در این مسیر ثبت شده است:

```text
app/schemas/com.personal.financemanager.data.FinanceDatabase/8.json
```

Release امضاشده عمداً بدون این فایل اجرا نمی‌شود. بعد از Build نیز Workflow بررسی می‌کند Schema تولیدشده با فایل Commit‌شده فرق نکرده باشد. فایل `room-schema-v8.json` داخل Artifact فقط یک نسخه قابل دانلود برای کنترل یا بازیابی است.

## اجرای Build روی Ubuntu Self-hosted Runner

برای نصب پیش‌نیازها، ثبت Runner و گرفتن Debug APK یا Release APK/AAB از Workflow دستی، راهنمای زیر را بخوانید:

```text
docs/SELF_HOSTED_RUNNER_UBUNTU_FA.md
```

## 4) ساخت Keystore برای Release

این Keystore را فقط یک‌بار بسازید و برای تمام آپدیت‌های آینده همین فایل را نگه دارید.

### Windows PowerShell

```powershell
keytool -genkeypair -v `
  -keystore release.keystore `
  -alias modiriatmali `
  -keyalg RSA -keysize 4096 -validity 10000
```

حداقل دو Backup آفلاین امن از `release.keystore` داشته باشید. Keystore را داخل GitHub Repository Commit نکنید.

## 5) قرار دادن Signing Secrets در GitHub

مسیر:

```text
Repository → Settings → Secrets and variables → Actions → New repository secret
```

چهار Secret زیر را بسازید:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

برای ساخت Base64 در Windows PowerShell:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore")) | Set-Clipboard
```

مقدار Clipboard را داخل `ANDROID_KEYSTORE_BASE64` قرار دهید.

اگر Alias را هنگام ساخت Keystore برابر `modiriatmali` گذاشته‌اید:

```text
ANDROID_KEY_ALIAS = modiriatmali
```

## 6) ساخت APK و AAB امضاشده از GitHub

وقتی:

- Debug Workflow سبز است؛
- `8.json` داخل Repository Commit شده؛
- چهار Signing Secret تنظیم شده؛

به این مسیر بروید:

```text
Actions → Android Build & Release (server) → Run workflow
```

و انتخاب کنید:

```text
branch: main
build_mode: release
```

Release فقط پس از موفقیت Unit/Lint/Migration Test اجرا می‌شود و این خروجی‌ها را می‌سازد:

```text
ModiriatMali-v2.2.0-release.apk
ModiriatMali-v2.2.0.aab
SHA256SUMS.txt
mapping.txt
```

سپس GitHub Release با Tag زیر خودکار ایجاد می‌شود:

```text
v2.2.0
```

### کدام خروجی را استفاده کنم؟

برای نصب مستقیم روی گوشی:

```text
ModiriatMali-v2.2.0-release.apk
```

برای Google Play:

```text
ModiriatMali-v2.2.0.aab
```

## 7) Build محلی روی Windows

پیش‌نیازها:

- Android Studio Quail 3 یا نسخه سازگار با AGP 9.3
- JDK 17
- Android SDK Platform 36
- Build Tools 36.0.0
- اینترنت برای اولین Gradle Sync

Debug:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

خروجی:

```text
app\build\outputs\apk\debug\app-debug.apk
```

### Release محلی

`keystore.properties.example` را به `keystore.properties` کپی کنید:

```properties
RELEASE_STORE_FILE=release.keystore
RELEASE_STORE_PASSWORD=YOUR_PASSWORD
RELEASE_KEY_ALIAS=modiriatmali
RELEASE_KEY_PASSWORD=YOUR_KEY_PASSWORD
```

بعد:

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
```

خروجی‌ها:

```text
app\build\outputs\apk\release\app-release.apk
app\build\outputs\bundle\release\app-release.aab
```

## 8) نسخه بعدی

برای هر Release جدید هر دو مقدار را تغییر دهید، مخصوصاً `versionCode` که باید همیشه بزرگ‌تر شود:

```kotlin
versionCode = 24
versionName = "2.2.1"
```

سپس Commit و Push کنید و Workflow Release را دوباره اجرا کنید.

## 9) Backup داخل برنامه

در Settings بخش **پشتیبان و خروجی** اضافه شده است:

- Backup کامل داده‌های مالی با AES-256-GCM
- Password حداقل 8 نویسه
- PBKDF2-HMAC-SHA256 برای مشتق‌سازی کلید
- بازیابی اتمیک؛ Backup خراب باعث پاک‌شدن نیمه‌کاره دیتابیس نمی‌شود
- متن خام SMS و API Key داخل Backup ذخیره نمی‌شوند
- خروجی CSV تراکنش‌ها برای Excel

رمز Backup داخل برنامه ذخیره نمی‌شود؛ اگر رمز را فراموش کنید فایل قابل بازیابی نیست.
