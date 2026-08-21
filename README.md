# مدیریت مالی — ModiriatMali v1.6

اپلیکیشن شخصی مدیریت مالی Android با تمرکز روی **خواندن پیامک‌های بانکی، تشخیص و دسته‌بندی تراکنش‌ها، بودجه‌بندی، گزارش‌های مالی، اهداف، دارایی/بدهی و Sync اختیاری با FastAPI + SQLite**.

> نسخه فعلی: **1.6.0** (`versionCode = 16`)  
> حداقل Android: **Android 8.0 / API 26**  
> Target / Compile SDK: **API 36**

## وضعیت نسخه 1.6

این نسخه علاوه بر بازطراحی UI، برای Release واقعی harden شده است:

- Release build با **R8/ProGuard + Resource Shrinking**
- ساخت **Signed APK + AAB** با keystore خصوصی
- عدم نگهداری keystore/password در Git
- Android Lint روی Release در CI
- بررسی امضای خروجی و SHA-256 checksum
- رد HTTP cleartext در Manifest و Network Security Config
- غیرفعال‌سازی صریح Backup و Device Transfer برای داده‌های مالی
- Android Keystore برای API Key سرور
- Debug APK تستی از GitHub Actions با اجرای دستی
- Release واقعی فقط با signing secrets

## قابلیت‌های اصلی

### پیامک و تراکنش

- دریافت پیامک جدید بانکی با اجازه کاربر
- Import پیامک‌های قبلی دستگاه
- Parser اختصاصی و عمومی با کنترل confidence
- تشخیص مبلغ، نوع تراکنش، مانده و بانک
- تشخیص انتقال داخلی و جداکردن کارمزد
- Review تراکنش‌های نامطمئن و تعیین ریال/تومان
- Dedupe محلی/سرور برای جلوگیری از ثبت دوباره

### تحلیل و بودجه

- خلاصه درآمد/هزینه و جریان نقدی
- گزارش دسته‌بندی و روند هزینه
- بودجه ماهانه
- Forecast و Anomaly
- تاریخ‌ها و گروه‌بندی شمسی در UI

### اهداف، حساب و دارایی

- اهداف مالی با صندوق مستقل و درصد پیشرفت
- واریز/برداشت هدف با کنترل موجودی
- حساب‌های بانکی حاصل از SMS
- دارایی، طلب و بدهی
- Net Worth

### Sync اختیاری

- FastAPI + SQLite
- API Key احراز هویت‌شده
- Android Keystore برای نگهداری secret
- HTTPS اجباری
- Pagination مرکب `(updated_at, id)`
- Cross-device dedupe
- Sync تراکنش، Rule، بودجه، دارایی و Goal

## مجوزهای Android

Manifest شامل این مجوزهاست:

- `RECEIVE_SMS`
- `READ_SMS`
- `POST_NOTIFICATIONS`
- `INTERNET`
- `ACCESS_NETWORK_STATE`

مجوزهای SMS فقط هنگام استفاده از قابلیت مربوط درخواست می‌شوند.

> **Google Play:** دسترسی `READ_SMS` و `RECEIVE_SMS` restricted است. Play، «SMS-based money management» را به‌عنوان use-case قابل بررسی فهرست کرده، اما همچنان declaration و تأیید Play لازم است. GitHub Release برای نصب مستقیم چنین فرایند تأییدی ندارد.

## باز کردن پروژه

پیش‌نیازها:

- Android Studio با پشتیبانی SDK 36
- JDK 17
- Android SDK Platform 36
- اینترنت در اولین Gradle Sync

پوشه‌ای را باز کنید که این فایل‌ها مستقیماً داخل آن باشند:

```text
settings.gradle.kts
gradlew
gradlew.bat
app/
server/
.github/
```

## خروجی Debug محلی

### Windows PowerShell

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

### Linux / macOS

```bash
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

خروجی:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## خروجی Release محلی

ابتدا keystore شخصی بسازید و `keystore.properties.example` را به `keystore.properties` کپی کنید. سپس secretهای واقعی را در آن فایل وارد کنید.

```properties
RELEASE_STORE_FILE=release.keystore
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=modiriatmali
RELEASE_KEY_PASSWORD=...
```

بعد:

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

`keystore.properties` و فایل‌های `*.jks` / `*.keystore` در `.gitignore` هستند.

## GitHub Actions

Workflow اصلی:

```text
.github/workflows/android-apk.yml
```

### Push / Pull Request / Run workflow

Job `verify`:

1. Smoke test سرور
2. JDK 17 + SDK 36
3. Unit test Android
4. `lintRelease`
5. `assembleDebug`
6. آپلود Debug APK به بخش Artifacts

با **Actions → Android CI & Release → Run workflow** می‌توانید بدون keystore خروجی تستی بگیرید.

### GitHub Release واقعی

از **Actions → Android CI & Release → Run workflow**، branch `main` و `build_mode = release` را انتخاب کنید:

1. تست و lint کامل اجرا می‌شود.
2. keystore از GitHub Secrets بازسازی می‌شود.
3. `assembleRelease` و `bundleRelease` با R8 اجرا می‌شوند.
4. امضای APK و AAB بررسی می‌شود.
5. SHA-256 ساخته می‌شود.
6. workflow به‌صورت خودکار GitHub Release با tag متناظر با `versionName` می‌سازد و فایل‌های زیر را اضافه می‌کند:

```text
ModiriatMali-v1.6.0-release.apk
ModiriatMali-v1.6.0.aab
ModiriatMaliAndroid-v1.6.0-source.zip
SHA256SUMS.txt
```

راهنمای قدم‌به‌قدم signing و GitHub:

```text
docs/RELEASE_GUIDE_FA.md
```

## GitHub Secrets لازم برای Release

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

**هیچ‌وقت keystore یا password واقعی را Commit نکنید.**

## سرور Sync

سرور برای کار پایه اپ اجباری نیست.

### Linux / macOS

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export FINANCE_API_KEY='CHANGE-ME-TO-A-LONG-RANDOM-KEY'
export FINANCE_ADMIN_API_KEY='CHANGE-ME-TO-A-DIFFERENT-ADMIN-KEY'
uvicorn main:app --host 127.0.0.1 --port 8100
```

### Windows PowerShell

```powershell
cd server
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
$env:FINANCE_API_KEY='CHANGE-ME-TO-A-LONG-RANDOM-KEY'
$env:FINANCE_ADMIN_API_KEY='CHANGE-ME-TO-A-DIFFERENT-ADMIN-KEY'
uvicorn main:app --host 127.0.0.1 --port 8100
```

در اپ، URL باید `https://` باشد. برای دسترسی اینترنتی سرور را پشت Nginx/Caddy و TLS معتبر قرار دهید.

> در API فعلی، اگر Sync فعال باشد داده تراکنش شامل `raw_sms` نیز به سرور شخصی ارسال می‌شود. برای اطلاعات بیشتر `docs/SECURITY_AND_PRIVACY_FA.md` را بخوانید.

## تست‌ها

```bash
./gradlew :app:testDebugUnitTest
python server/smoke_test.py
```

Room با `exportSchema = true` تنظیم شده است. بعد از اولین Build موفق با ابزار کامل Android، فایل‌های تولیدشده `app/schemas` را نیز commit کنید تا تاریخچه Migration قابل بررسی بماند.

## امنیت

- Cloud backup و device transfer داده‌های اپ غیرفعال است.
- Cleartext HTTP غیرفعال است.
- API Key Android با Keystore رمزگذاری می‌شود.
- Admin API Key سرور از Sync API Key جداست.
- فایل‌های signing، APK/AAB و runtime database در `.gitignore` هستند.
- Release assets checksum دارند.
- برای server production از HTTPS، firewall، access control و backup امن استفاده کنید.

## نسخه

- App version: `1.6.0`
- Version code: `16`
- Release tag: `v1.6.0`

جزئیات نسخه‌ها در `CHANGELOG.md` و راهنمای Release در `docs/RELEASE_GUIDE_FA.md` است.
