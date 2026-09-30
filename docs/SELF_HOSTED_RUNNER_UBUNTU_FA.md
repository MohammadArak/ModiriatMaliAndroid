# راه‌اندازی Ubuntu Self-hosted Runner

Workflow زیر روی runner تعریف‌شدهٔ Ubuntu x86_64 اجرا می‌شود:

```text
.github/workflows/android-self-hosted.yml
```

اجرای انتشار همچنان فقط دستی است. push شاخهٔ `codex/financial-integrity-2026-09-30` به‌صورت خودکار debug و همهٔ آزمون‌های native را اجرا می‌کند. روی Pull Request اجرای خودکار این runner تعریف نشده است. تغییرات شاخهٔ کاری باید متعلق به افراد مجاز مخزن باشند.

## 1) آماده‌سازی ماشین Ubuntu

با همان کاربری که GitHub Actions Runner را اجرا خواهد کرد، از ریشه پروژه اجرا کنید:

```bash
chmod +x scripts/setup-self-hosted-runner-ubuntu.sh
./scripts/setup-self-hosted-runner-ubuntu.sh
```

اگر Migration Test روی Emulator هم لازم است:

```bash
./scripts/setup-self-hosted-runner-ubuntu.sh --with-emulator
```

حالت Emulator به `/dev/kvm` نیاز دارد. پس از اضافه‌شدن کاربر به گروه `kvm`، ماشین را Restart کنید یا Log out/Log in انجام دهید.

در اجرای مرحلهٔ چهارم، proxy و SDK آماده شدند ولی KVM برای کاربر runner قابل‌استفاده نبود. با همان کاربر سرویس runner این بررسی‌های خواندنی را انجام دهید:

```bash
id
ls -l /dev/kvm
test -r /dev/kvm && test -w /dev/kvm
```

اگر دستگاه وجود ندارد، مدیر میزبان باید پشتیبانی virtualization/KVM و در ماشین مجازی nested virtualization را بررسی کند. اگر دستگاه موجود است ولی دسترسی ندارد، عضویت گروه و راه‌اندازی مجدد سرویس runner پس از اصلاح توسط مدیر سرور لازم است. حذف gate یا تغییر skipped به success راه‌حل نیست. APK experimental پیش از gate ساخته می‌شود و پذیرش native ندارد؛ release و artifact نهایی در شکست gate متوقف می‌شوند.

## 2) ثبت GitHub Runner

در GitHub به این مسیر بروید:

```text
Repository → Settings → Actions → Runners → New self-hosted runner
```

سیستم‌عامل Linux و معماری x64 را انتخاب و دستورات همان صفحه را اجرا کنید. Runner باید Labelهای استاندارد زیر را داشته باشد:

```text
self-hosted, linux, x64
```

Runner را با `svc.sh` به‌صورت Service نصب و اجرا کنید. توکن ثبت Runner را داخل Repository یا فایل‌های پروژه قرار ندهید.

## 3) تست آماده‌بودن Runner

این دستور باید بدون خطا تمام شود:

```bash
scripts/ci-self-hosted-preflight.sh
```

پیش‌نیازهای Build:

- JDK 17
- Python 3 و `venv`
- Android SDK Platform 37.0
- Android Build Tools 36.0.0
- Git، Zip و Unzip

پیش‌نیازهای Migration Test:

- Android Emulator
- System Image API 35 Google APIs x86_64
- دسترسی خواندن/نوشتن به `/dev/kvm`

## 4) اجرای Workflow

در GitHub:

```text
Actions → Android Build & Release (server) → Run workflow
```

ورودی‌ها:

- `build_mode=debug`: تست سرور، Unit Test، Lint و Debug APK
- `build_mode=release`: همهٔ تست‌ها از جمله native، Lint، APK و AAB امضاشده
- `run_migration_test=true`: اجرای هر چهار کلاس native، مهاجرت تا Room9، رمزنگاری، sync و یکپارچگی مالی؛ در release و push شاخه الزامی است

برای Release چهار Repository Secret زیر لازم است:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

Workflow Release فایل Keystore موقت را پس از اجرا حذف می‌کند و این خروجی‌ها را در Artifact قرار می‌دهد:

```text
ModiriatMali-v<versionName>-release.apk
ModiriatMali-v<versionName>.aab
mapping.txt
room-schema-v9.json
SHA256SUMS.txt
```

Workflow Debug نیز APK، Room Schema و فایل SHA-256 را تحویل می‌دهد. اگر Build شکست بخورد، گزارش‌های Lint/Test و Log Emulator به‌صورت Artifact تشخیصی Upload می‌شوند.

