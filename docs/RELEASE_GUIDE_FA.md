# راهنمای Build و Release

این پروژه دو خروجی دارد:

1. **Debug APK برای تست** — بدون keystore شخصی.
2. **Release APK/AAB امضاشده** — برای انتشار واقعی، با keystore خصوصی.

## 1) خروجی تست از GitHub Actions

بعد از اینکه پروژه روی branch اصلی `main` قرار گرفت:

1. تب **Actions** را باز کنید.
2. Workflow با نام **Android CI & Release** را انتخاب کنید.
3. **Run workflow** را بزنید.
4. branch را `main` و `build_mode` را `debug` انتخاب کنید.
5. بعد از سبزشدن Job، در بخش **Artifacts** فایل `ModiriatMali-v1.6.0-debug` را دریافت کنید.
6. داخل آن، `ModiriatMali-v1.6.0-debug.apk` برای نصب مستقیم روی گوشی قرار دارد.

## 2) ساخت keystore برای Release

Keystore را فقط یک‌بار بسازید و برای همه آپدیت‌های آینده همان را نگه دارید.

### Windows PowerShell

```powershell
keytool -genkeypair -v `
  -keystore release.keystore `
  -alias modiriatmali `
  -keyalg RSA -keysize 4096 -validity 10000
```

### Linux / macOS

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias modiriatmali \
  -keyalg RSA -keysize 4096 -validity 10000
```

از keystore حداقل دو Backup آفلاین امن داشته باشید. از دست دادن این کلید می‌تواند انتشار آپدیت سازگار را مختل کند.

## 3) Release محلی با Gradle

`keystore.properties.example` را به `keystore.properties` کپی و مقادیر واقعی را وارد کنید:

```properties
RELEASE_STORE_FILE=release.keystore
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=modiriatmali
RELEASE_KEY_PASSWORD=...
```

سپس:

### Windows

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
```

### Linux / macOS

```bash
./gradlew clean :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:bundleRelease
```

خروجی‌ها:

```text
app/build/outputs/apk/release/app-release.apk
app/build/outputs/bundle/release/app-release.aab
```

## 4) قرار دادن signing secrets در GitHub

در Repository بروید به:

```text
Settings → Secrets and variables → Actions → New repository secret
```

این چهار Secret را بسازید:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

### تبدیل keystore به Base64 در Windows PowerShell

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore")) | Set-Clipboard
```

### Linux

```bash
base64 -w 0 release.keystore
```

### macOS

```bash
base64 < release.keystore | tr -d '\n'
```

Base64 را فقط در Secret `ANDROID_KEYSTORE_BASE64` قرار دهید؛ خود keystore را در Repository آپلود نکنید.

## 5) ساخت Release کامل فقط از سایت GitHub

وقتی `versionName = "1.6.0"` و `versionCode = 16` در branch `main` است:

1. **Actions → Android CI & Release → Run workflow** را باز کنید.
2. branch را `main` انتخاب کنید.
3. `build_mode` را روی `release` بگذارید.
4. **Run workflow** را بزنید.
5. ابتدا test/lint/debug verify اجرا می‌شود.
6. سپس Release job با keystore خصوصی اجرا می‌شود.
7. R8 و Resource Shrinking روی Release فعال‌اند.
8. APK و AAB امضاشده بررسی می‌شوند.
9. workflow به‌صورت خودکار Release با tag `v1.6.0` می‌سازد و این فایل‌ها را به آن متصل می‌کند:

```text
ModiriatMali-v1.6.0-release.apk
ModiriatMali-v1.6.0.aab
ModiriatMaliAndroid-v1.6.0-source.zip
SHA256SUMS.txt
```

اگر Release `v1.6.0` از قبل وجود داشته باشد، workflow عمداً متوقف می‌شود. برای نسخه بعدی `versionCode` و `versionName` را افزایش دهید.

## 6) نسخه بعدی

مثلاً:

```kotlin
versionCode = 17
versionName = "1.6.1"
```

`versionCode` باید همیشه افزایش پیدا کند.

## نکته Google Play

Google Play دسترسی SMS را restricted می‌داند، اما **SMS-based money management / budget tracking** را در فهرست use-caseهای مجاز آورده است؛ همچنان درخواست این permissions نیازمند declaration و بررسی/تأیید Play است. پیش از ارسال AAB، سیاست جاری Play و فرم Permissions Declaration را بررسی کنید.
