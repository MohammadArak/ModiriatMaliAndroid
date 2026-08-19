# مدیریت مالی — ModiriatMali v1.2

اپلیکیشن شخصی مدیریت مالی برای Android با تمرکز روی **خواندن پیامک‌های بانکی، تشخیص و دسته‌بندی هوشمند تراکنش‌ها، تحلیل هزینه و درآمد، بودجه‌بندی، پیش‌بینی مالی، مدیریت دارایی/بدهی، اهداف مالی و Sync اختیاری با سرور FastAPI + SQLite**.

> نسخه فعلی: **1.2.0** (`versionCode = 12`)  
> حداقل Android: **Android 8.0 / API 26**  
> Target / Compile SDK: **API 36**

## قابلیت‌ها

### تراکنش و پیامک بانکی

- دریافت و خواندن پیامک‌های بانکی با مجوز کاربر
- Parser اختصاصی برای بانک ملت و قرض‌الحسنه مهر ایران
- Parser عمومی برای پیامک‌های بانکی قابل تشخیص
- Match پیام رمز پویا/خرید/انتقال با تراکنش اصلی
- استخراج مبلغ، نوع تراکنش، مانده، بانک و اطلاعات قابل تشخیص از متن SMS
- تشخیص انتقال بین حساب‌های خود کاربر و جداسازی کارمزد انتقال
- واردکردن پیامک‌های قبلی دستگاه

### دسته‌بندی و پیشنهاد هوشمند

- حدس دسته‌بندی تراکنش بر اساس محتوای SMS
- حدس پذیرنده/علت تراکنش و Confidence
- یادگیری از اصلاحات کاربر برای بهتر شدن دسته‌بندی‌های بعدی
- تشخیص خرج‌های تکرارشونده
- تشخیص هزینه‌های غیرعادی
- پیش‌بینی هزینه تا پایان ماه
- پیشنهادهای مالی بر اساس رفتار و وضعیت حساب‌ها

### بودجه و تحلیل مالی

- بودجه ماهانه و هشدار نزدیک‌شدن به سقف
- نمودار هزینه و درآمد
- نمودار سهم دسته‌ها
- تحلیل جریان نقدی
- نمایش Pending واقعی در محاسبات مالی

### حساب‌ها، دارایی و بدهی

- ساخت/به‌روزرسانی خودکار حساب بانکی از مانده موجود در SMS
- ثبت دارایی دستی: پول نقد، سرمایه‌گذاری، طلا و ارز، کریپتو، خودرو، ملک و سایر
- ثبت طلب
- ثبت بدهی: قرض، وام، قسط، بدهی کارت و سایر
- محاسبه خودکار ارزش خالص:

```text
Net Worth = موجودی بانک + دارایی دستی + طلب - بدهی
```

- نمودار ترکیب دارایی
- نسبت بدهی به دارایی و پیشنهادهای مرتبط
- امکان خارج‌کردن یک دارایی از محاسبه Net Worth بدون حذف آن
- ویرایش و Soft Delete دارایی، طلب و بدهی

### اهداف مالی در v1.2

- ساخت هدف مالی با مبلغ هدف، اولویت و افق زمانی
- صندوق مستقل برای هر هدف
- ثبت واریز و برداشت از صندوق هدف
- محاسبه درصد پیشرفت و مبلغ باقی‌مانده
- پیشنهاد مبلغ پس‌انداز ماهانه متناسب با افق هدف
- نمایش هدف بعدی در Home و Wealth
- Sync کامل `financial_goals` و `goal_movements`
- Migration دیتابیس Android از نسخه 6 به 7 بدون حذف اطلاعات قبلی

## نصب APK آماده

ساده‌ترین راه نصب، استفاده از فایل APK آخرین Release همین مخزن است.

1. وارد بخش **Releases** مخزن شوید.
2. آخرین Release یعنی **v1.2.0** را باز کنید.
3. فایل `ModiriatMali-v1.2.apk` را دریافت کنید.
4. روی گوشی فایل APK را باز کنید.
5. اگر Android اجازه نصب نداد، برای برنامه‌ای که APK را باز کرده گزینه **Install unknown apps / نصب برنامه‌های ناشناس** را فعال کنید.
6. بعد از نصب، برنامه را اجرا کنید و مجوزهای لازم را فقط در صورت نیاز تأیید کنید.

> APK منتشرشده توسط workflow فعلی از نوع **Debug** است و برای نصب و تست مستقیم مناسب است. برای انتشار عمومی/Play Store باید Release signing و keystore جداگانه اضافه شود.

## مجوزهای Android

برنامه در Manifest این مجوزها را دارد:

- `RECEIVE_SMS` — دریافت پیامک جدید بانکی
- `READ_SMS` — واردکردن/تحلیل پیامک‌های موجود
- `POST_NOTIFICATIONS` — اعلان‌ها در نسخه‌های جدید Android
- `INTERNET` — Sync با سرور اختیاری
- `ACCESS_NETWORK_STATE` — بررسی وضعیت شبکه

داده‌های بانکی به‌صورت پیش‌فرض روی دیتابیس محلی Android نگهداری می‌شوند. Sync سرور فقط در صورت تنظیم سرور توسط کاربر انجام می‌شود.

## باز کردن پروژه در Android Studio

### پیش‌نیازها

- Android Studio جدید با پشتیبانی از SDK 36
- JDK 17
- Android SDK Platform 36
- اینترنت برای دریافت dependencyهای Gradle در اولین Build

پوشه‌ای را در Android Studio باز کنید که فایل‌های زیر مستقیماً داخل آن هستند:

```text
settings.gradle.kts
gradlew
gradlew.bat
app/
server/
```

سپس Gradle Sync را اجرا کنید.

## Build از سورس

### Windows

در PowerShell از ریشه پروژه:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

### Linux / macOS

```bash
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

APK بعد از Build موفق در این مسیر قرار می‌گیرد:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## اجرای تست‌ها

تست‌های Android:

```bash
./gradlew :app:testDebugUnitTest
```

Smoke test سرور:

```bash
python server/smoke_test.py
```

تست‌ها مواردی مثل انتقال داخلی، کارمزد، Pending، پرداخت‌های تکرارشونده، خرج غیرعادی، Forecast، Net Worth و اهداف مالی را پوشش می‌دهند.

## سرور Sync — FastAPI + SQLite

سرور برای کارکرد پایه اپ **اجباری نیست**. اگر Backup/Sync بین دستگاه و سرور لازم دارید، سرور داخل پوشه `server` قابل اجراست.

### پیش‌نیاز پیشنهادی

- Python 3.12+
- یک API Key طولانی و تصادفی
- HTTPS معتبر برای آدرسی که داخل اپ ثبت می‌شود

### Linux / macOS

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export FINANCE_API_KEY='CHANGE-ME-TO-A-LONG-RANDOM-KEY'
uvicorn main:app --host 127.0.0.1 --port 8100
```

### Windows PowerShell

```powershell
cd server
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
$env:FINANCE_API_KEY='CHANGE-ME-TO-A-LONG-RANDOM-KEY'
uvicorn main:app --host 127.0.0.1 --port 8100
```

دیتابیس اصلی به‌صورت پیش‌فرض در این مسیر ساخته می‌شود:

```text
server/data/finance.db
```

فایل‌های Backup نیز توسط سرور در مسیر مربوط به backup نگهداری می‌شوند.

### اتصال اپ به سرور

در تنظیمات Sync برنامه:

- آدرس پایه سرور را با `https://` وارد کنید.
- همان مقدار `FINANCE_API_KEY` سرور را به‌عنوان API Key وارد کنید.
- برنامه عمداً Sync اطلاعات بانکی روی HTTP بدون TLS را قبول نمی‌کند.

برای استفاده روی اینترنت، پیشنهاد می‌شود FastAPI پشت Nginx/Caddy قرار بگیرد و HTTPS معتبر روی دامنه فعال شود.

## GitHub Actions

Workflow در مسیر زیر قرار دارد:

```text
.github/workflows/android-apk.yml
```

روی هر Push به `main` این مراحل اجرا می‌شود:

1. تست Smoke سرور SQLite
2. نصب JDK 17 و Android SDK 36
3. اجرای Unit Testهای Android
4. Build فایل Debug APK
5. ساخت Artifact برای APK و سورس
6. در Push روی `main`، ساخت/به‌روزرسانی Release `v1.2.0` و قرار دادن `ModiriatMali-v1.2.apk` در Assets

Workflow را می‌توان از تب **Actions** به‌صورت دستی هم با `workflow_dispatch` اجرا کرد.

## ساختار کلی پروژه

```text
app/
  src/main/                 Android app
  src/test/                 Unit tests
  schemas/                  Room schema
server/
  main.py                   FastAPI server
  smoke_test.py             SQLite/API smoke test
  requirements.txt          Python dependencies
.github/workflows/
  android-apk.yml           CI, APK build and GitHub Release
```

## حریم خصوصی و امنیت

- `server/.env`، دیتابیس‌های SQLite، backupها و فایل‌های runtime در `.gitignore` هستند.
- API Key واقعی را داخل Git commit نکنید.
- Sync فقط با HTTPS انجام شود.
- برای نسخه Production بهتر است APK با keystore اختصاصی Release امضا شود و کلید امضا خارج از مخزن نگهداری شود.

## رفع اشکال سریع

### Gradle Sync یا Build خطا می‌دهد

- JDK را روی 17 قرار دهید.
- مطمئن شوید Android SDK 36 نصب است.
- یک بار Gradle Sync را با اینترنت فعال اجرا کنید.

### پیامک‌ها وارد نمی‌شوند

- مجوز SMS برنامه را در Settings Android بررسی کنید.
- بعضی نسخه‌ها/ROMهای Android محدودیت Background دارند؛ در صورت نیاز Battery optimization را برای برنامه بررسی کنید.

### Sync کار نمی‌کند

- URL باید با `https://` شروع شود.
- API Key اپ و `FINANCE_API_KEY` سرور باید یکسان باشند.
- دسترسی شبکه، DNS و گواهی TLS سرور را بررسی کنید.

## نسخه

- App version: `1.2.0`
- Version code: `12`
- Release tag: `v1.2.0`

جزئیات تغییرات نسخه‌ها در [CHANGELOG.md](CHANGELOG.md) قرار دارد.
