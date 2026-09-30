# راهنمای APK آزمایشی

خروجی debug از workflow «Android Build & Release (server)» روی runner خودمیزبان تعریف‌شده فقط برای آزمایش است. شناسهٔ نصب `com.personal.financemanager.experimental` و نسخهٔ نمایشی `2.6.0-test` است؛ نسخهٔ اصلی 2.6.0/code27 و Room9 فعلاً تغییر نکرده‌اند. این APK کنار برنامهٔ اصلی نصب می‌شود و فضای داده و کلیدهای مستقل دارد. واردکردن داده باید با پشتیبان رمزگذاری‌شده و انتخاب خود کاربر انجام شود.

در Actions، اجرای مربوط به همان commit شاخهٔ کاری را باز کنید. artifact با پیشوند `ModiriatMali-experimental-<commit>` و در خروجی‌های جدید پسوند `-attempt<شماره>` پس از موفقیت server/unit/lint/KSP/schema شامل APK، SHA256SUMS، BUILD_ID و فایل ادامهٔ کار می‌شود. این APK هنوز پذیرش native ندارد؛ BUILD_ID صریحاً `native_acceptance=not_verified` دارد. push شاخهٔ `codex/financial-integrity-2026-09-30` سپس تمام ۱۰ آزمون native را الزام می‌کند؛ نبود KVM یا شکست تست job را ناموفق می‌کند و باید در نتیجهٔ همان run بررسی شود.

artifact نهایی `ModiriatMali-v2.6.0-debug-self-hosted` فقط پس از موفقیت همهٔ gateهای لازم ساخته می‌شود. اجرای دستی debug با `run_migration_test=false` پذیرش native محسوب نمی‌شود؛ برای بررسی کامل آن را true بگذارید. release همیشه native را لازم دارد. APK آزمایشی امضای debug دارد و اجرای خودکار به secret امضای release نیاز ندارد. انتشار عمومی انجام نمی‌شود.

بستهٔ experimental همچنین `ModiriatMali-instrumentation.apk` را دارد؛ این فایل خود برنامه نیست، بلکه runner همهٔ۱۰ تست native کامپایل‌شده است. پس از فراهم‌شدن گوشی آزمایشی یا emulator، دو APK همان بسته را نصب و با ADB اجرا کنید:

```text
adb install -r ModiriatMali-experimental.apk
adb install -r ModiriatMali-instrumentation.apk
adb shell am instrument -w com.personal.financemanager.experimental.test/androidx.test.runner.AndroidJUnitRunner
```

تست‌ها از دیتابیس‌های مستقل تست استفاده می‌کنند. برای پذیرش CI، نتیجهٔ XML و موفقیت gate لازم است؛ ساخت یا نصب فایل instrumentation به‌تنهایی اجرای موفق تست‌ها را ثابت نمی‌کند.

پیش از نصب، SHA256 فایل را با SHA256SUMS و commit را با BUILD_ID مقایسه کنید. این آزمایش‌ها جای پذیرش دو گوشی واقعی، بررسی RTL/اعلان/ویجت و استقرار هماهنگ را نمی‌گیرند. فعلاً بنا بر انتخاب کاربر، آن پذیرش‌ها و انتشار عمومی به مرحلهٔ بعد موکول شده‌اند.

برای ساخت محلی با JDK17 و SDK Platform37.0 و BuildTools36.0.0:

```text
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
python3 scripts/ci-check-native-results.py app/build/outputs/androidTest-results/connected
```

خروجی محلی `app/build/outputs/apk/debug/app-debug.apk` است. برای شبکه‌ای که Google Maven را مسدود می‌کند، می‌توان فقط با انتخاب صریح `-PandroidMavenMirror=https://maven.aliyun.com/repository/google` یا متغیر `ANDROID_MAVEN_MIRROR` از mirror گروه‌های Android استفاده کرد. حالت پیش‌فرض مخازن رسمی است؛ نسخه‌ها برای مشکل شبکه تغییر نکرده‌اند. این گزینه SDK را نصب نمی‌کند و Maven Central را جایگزین نمی‌کند.
