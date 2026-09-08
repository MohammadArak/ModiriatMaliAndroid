# راه‌اندازی Ubuntu Self-hosted Runner

Workflow مستقل زیر برای اجرای دستی روی Ubuntu x86_64 آماده است:

```text
.github/workflows/android-self-hosted.yml
```

این Workflow عمداً فقط `workflow_dispatch` دارد و روی Push یا Pull Request اجرا نمی‌شود. Runner شخصی را به Repository عمومی یا اجرای خودکار کد Pull Requestهای ناشناس اختصاص ندهید.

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
- Android SDK Platform 36
- Android Build Tools 36.0.0
- Git، Zip و Unzip

پیش‌نیازهای Migration Test:

- Android Emulator
- System Image API 35 Google APIs x86_64
- دسترسی خواندن/نوشتن به `/dev/kvm`

## 4) اجرای Workflow

در GitHub:

```text
Actions → Android Self-hosted Build → Run workflow
```

ورودی‌ها:

- `build_mode=debug`: تست سرور، Unit Test، Lint و Debug APK
- `build_mode=release`: تست‌ها، Lint، APK و AAB امضاشده
- `run_migration_test=true`: اجرای Migration دیتابیس v1 تا v8 روی Emulator محلی

برای Release چهار Repository Secret زیر لازم است:

```text
ANDROID_KEYSTORE_BASE64
ANDROID_KEYSTORE_PASSWORD
ANDROID_KEY_ALIAS
ANDROID_KEY_PASSWORD
```

Workflow Release فایل Keystore موقت را پس از اجرا حذف می‌کند و این خروجی‌ها را در Artifact قرار می‌دهد:

```text
ModiriatMali-v1.9.0-release.apk
ModiriatMali-v1.9.0.aab
mapping.txt
room-schema-v8.json
SHA256SUMS.txt
```

Workflow Debug نیز APK، Room Schema و فایل SHA-256 را تحویل می‌دهد. اگر Build شکست بخورد، گزارش‌های Lint/Test و Log Emulator به‌صورت Artifact تشخیصی Upload می‌شوند.

