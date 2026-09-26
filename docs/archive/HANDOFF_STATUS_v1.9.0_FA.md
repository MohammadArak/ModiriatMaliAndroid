# وضعیت تحویل و ادامه کار — ModiriatMali v1.9.0

تاریخ آخرین بررسی: ۸ سپتامبر ۲۰۲۶

این فایل برای ادامه کار توسط توسعه‌دهنده یا یک AI دیگر نوشته شده است.

## انجام‌شده

- Gradle Wrapper دست‌ساز/ناقص با Wrapper رسمی Gradle 9.7.1 جایگزین شد.
- SHA-256 رسمی Gradle Distribution و Wrapper JAR در تنظیمات و CI کنترل می‌شود.
- Android Gradle Plugin از 9.3.0 به 9.3.2 ارتقا یافت.
- خطاهای واقعی Kotlin/Compose در Privacy UI، state، Regex، import و APIهای آزمایشی اصلاح شد.
- وابستگی Fragment KTX 1.9.0 برای Activity Result و Lint جدید اضافه شد.
- ارسال Sync با تنظیمات حریم خصوصی منطبق شد: Sender قبل از ارسال Redact می‌شود و raw SMS فقط در حالت مجاز و به‌شکل پاک‌سازی‌شده ارسال می‌شود.
- Room schema نسخه 8 تولید و داخل `app/schemas` ثبت شد.
- Manifest مرتب شد و شرط‌های SDK غیرممکن/اضافی حذف شدند.
- Workflow قبلی GitHub-hosted حفظ و کنترل checksum و clean build به آن اضافه شد.
- Workflow دستی `.github/workflows/android-self-hosted.yml` برای Ubuntu x64 افزوده شد.
- Workflow شخصی Debug APK و Workflow شخصی Release، APK/AAB امضاشده، mapping، schema و SHA-256 را Artifact می‌کنند.
- نصب‌کننده Ubuntu و preflight runner در `scripts/` افزوده شدند.
- راهنمای فارسی کامل در `docs/SELF_HOSTED_RUNNER_UBUNTU_FA.md` افزوده شد.

## نتیجه اعتبارسنجی

- Android clean build: موفق (`testDebugUnitTest`, `lintRelease`, `assembleDebug`, `assembleRelease`, `bundleRelease`)
- Android JVM tests: تعداد 68، بدون Failure/Error/Skip
- Release minification/resource shrinking: موفق
- Lint: صفر Error؛ 31 Warning و 1 Hint غیرمسدودکننده
- FastAPI/SQLite smoke test: موفق
- Server pytest: تعداد 3، همگی موفق
- XML resources/manifest: تعداد 18 فایل، همگی قابل Parse
- GitHub Actions YAML: هر دو Workflow قابل Parse
- Debug APK: package/version/minSdk/targetSdk کنترل شد
- Release signing path: با Keystore موقت آزمایشی ساخته شد؛ APK با v2/v3 و AAB با JAR signature تأیید شد
- فایل‌های APK/AAB و Room schema از نظر ساختار ZIP/JSON کنترل شدند
- Secret scan الگوهای رایج: مورد واقعی پیدا نشد

## باقی‌مانده برای مالک پروژه

1. پروژه را در Repository موردنظر Push کنید.
2. روی ماشین Ubuntu دستور `scripts/setup-self-hosted-runner-ubuntu.sh` را اجرا و Runner را با Labelهای `self-hosted`, `linux`, `x64` ثبت کنید.
3. اگر Migration Test روی Emulator لازم است، Setup را با `--with-emulator` اجرا، ماشین را Restart و دسترسی `/dev/kvm` را کنترل کنید.
4. ابتدا Workflow `Android Self-hosted Build` را با `build_mode=debug` اجرا کنید.
5. برای Release، چهار Secret امضا را طبق راهنما ثبت و Workflow را با `build_mode=release` اجرا کنید.
6. Migration Instrumentation در محیط فعلی اجرا نشد چون `/dev/kvm` وجود نداشت؛ اولین بار روی Runner مجهز به KVM با `run_migration_test=true` اجرا شود.

## بدهی‌های غیرمسدودکننده

- `targetSdk/compileSdk` فعلاً 36 نگه داشته شده؛ ارتقا به 37 باید همراه تست رفتاری Android 17 انجام شود.
- هشدارهای Lint باقی‌مانده عمدتاً KTX style، launcher monochrome برای resource قدیمی، resource بلااستفاده و target SDK جدیدتر هستند.
- تعدادی API و Icon در Compose Deprecated شده‌اند؛ فعلاً Build را مسدود نمی‌کنند، ولی در ارتقای بعدی Compose بهتر است به AutoMirrored/dynamic anchors منتقل شوند.
- تست واقعی روی گوشی، TalkBack، فونت بزرگ و سناریوهای مجوز SMS همچنان تست انسانی می‌خواهند.

## نقطه شروع پیشنهادی برای AI بعدی

ابتدا این دستورات را اجرا کند:

```bash
scripts/ci-self-hosted-preflight.sh
./gradlew --no-daemon clean :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

سپس خروجی Workflow اجراشده در GitHub را بررسی کند. در صورت سبز بودن Debug، مرحله بعد فقط تنظیم Secrets امضا و اجرای Release است.
