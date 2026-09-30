# راهنمای APK آزمایشی

خروجی workflow «Android verification and test APK» فقط برای آزمایش است. شناسهٔ نصب `com.personal.financemanager.experimental` و نسخهٔ نمایشی `2.6.0-test` است؛ نسخهٔ اصلی 2.6.0/code27 و Room9 فعلاً تغییر نکرده‌اند. این APK کنار برنامهٔ اصلی نصب می‌شود و فضای داده و کلیدهای مستقل دارد. واردکردن داده باید با پشتیبان رمزگذاری‌شده و انتخاب خود کاربر انجام شود.

در Actions، اجرای مربوط به همان commit شاخهٔ کاری را باز کنید. artifact با نام `ModiriatMali-test-apk-<commit>` شامل APK، SHA256SUMS، BUILD_ID و فایل ادامهٔ کار است. APK فقط پس از موفقیت unit/lint/KSP/Room و اجرای تمام ۱۰ آزمون native منتشر می‌شود؛ نتیجهٔ job سرور هم باید موفق باشد. artifact گزارش‌ها در شکست نیز برای رفع خطا نگهداری می‌شود. APK آزمایشی امضای debug دارد؛ کلید انتشار و سرور واقعی در این workflow استفاده نمی‌شوند.

پیش از نصب، SHA256 فایل را با SHA256SUMS و commit را با BUILD_ID مقایسه کنید. این آزمایش‌ها جای پذیرش دو گوشی واقعی، بررسی RTL/اعلان/ویجت و استقرار هماهنگ را نمی‌گیرند. فعلاً بنا بر انتخاب کاربر، آن پذیرش‌ها و انتشار عمومی به مرحلهٔ بعد موکول شده‌اند.

برای ساخت محلی با JDK17 و SDK Platform37.0 و BuildTools36.0.0:

```text
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
python3 scripts/ci-check-native-results.py app/build/outputs/androidTest-results/connected
```

خروجی محلی `app/build/outputs/apk/debug/app-debug.apk` است. برای شبکه‌ای که Google Maven را مسدود می‌کند، می‌توان فقط با انتخاب صریح `-PandroidMavenMirror=https://maven.aliyun.com/repository/google` یا متغیر `ANDROID_MAVEN_MIRROR` از mirror گروه‌های Android استفاده کرد. حالت پیش‌فرض مخازن رسمی است؛ نسخه‌ها برای مشکل شبکه تغییر نکرده‌اند. این گزینه SDK را نصب نمی‌کند و Maven Central را جایگزین نمی‌کند.
