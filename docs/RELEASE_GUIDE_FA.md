# راهنمای آزمون و انتشار

مرجع جاری وضعیت در AI_CONTINUATION_HANDOFF_FA.md و راهنمای نصب آزمایشی در TEST_APK_GUIDE_FA.md است. این شاخه هنوز انتشار عمومی جدید نیست. نسخهٔ پایهٔ release برابر2.6.0/code27، نسخهٔ debug برابر2.6.0-test با applicationId مستقل .experimental، سرور1.6.0 و schema مالی Room9 است.

## آزمون خودکار و APK

Workflow .github/workflows/android-self-hosted.yml با push روی شاخهٔ codex/financial-integrity-2026-09-30 و اجرای دستی فعال می‌شود. همان runner تعریف‌شده [self-hosted, linux, x64] با تنظیمات proxy/SDK موجود استفاده می‌شود. push همیشه debug و تمام nativeها را اجرا می‌کند. آزمون smoke و pytest سرور، JDK17 و SDK37.0، unit test، lintRelease، KSP/Room و ساخت APK انجام می‌شوند؛ schemaهای تغییرکرده یا جدید ثبت‌نشده باعث شکست می‌شوند. Emulator API35 تمام چهار کلاس native و ۱۰ تست فعلی را اجرا می‌کند. ci-check-native-results.py حضور و موفقیت هر تست را از XML کنترل می‌کند؛ missing، skipped، failure و error پذیرفته نمی‌شوند. نبود KVM نیز شکست است.

Artifact ModiriatMali-v2.6.0-debug-self-hosted شامل APK مستقل، SHA256SUMS، BUILD_ID و فایل‌های راهنما/ادامهٔ کار است. تنها بعد از موفقیت server/unit/lint/schema و native لازم ساخته می‌شود. artifacts گزارش‌ها در حالت شکست برای عیب‌یابی نگهداری می‌شوند. ذخیره و دانلود artifact نیازمند ظرفیت Actions فعال مخزن است؛ build موفق به‌تنهایی دلیل تحویل APK نیست.

برای ساخت محلی: JDK17، SDK Platform37.0 و BuildTools36.0.0 لازم است. ./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleDebugAndroidTest سپس ./gradlew :app:connectedDebugAndroidTest و python3 scripts/ci-check-native-results.py app/build/outputs/androidTest-results/connected را اجرا کنید. اسکرین‌شات‌های Robolectric با -Pscreenshots=true جداگانه فعال می‌شوند؛ corpus خصوصی پیامک در Git نیست.

## انتشار پس از پذیرش

Workflow .github/workflows/android-self-hosted.yml برای انتشار فقط دستی است؛ push شاخهٔ کاری همواره debug است. حالت debug برای runner خودمیزبان اختیاری native دارد؛ حالت release حتی وقتی run_migration_test=false باشد native را الزام می‌کند. KVM غایب یا گزارش ناقص انتشار را متوقف می‌کند. هیچ class filter نباید تست‌های sync/financial را حذف کند. امضای APK و AAB، lint، schema، server و همهٔ native testها باید موفق باشند.

قبل از انتشار، پذیرش دو دستگاه واقعی، رابط فارسی/RTL، قفل، اعلان و ویجت انجام شود. شمارهٔ جدید versionCode/versionName و release notes نهایی پس از پذیرش انتخاب شود؛ tag2.6.0 قبلی را دوباره منتشر یا بازنویسی نکنید. کلید امضای قبلی حفظ شود. secretهای واقعی فقط در GitHub Secrets یا فایل محلی ignore‌شده باشند.

از دادهٔ واقعی سرور و پشتیبان رمزگذاری‌شدهٔ هر دستگاه بدون حذف/بازنویسی backup تهیه و قابلیت بازگشت بررسی شود. ابتدا سرور1.6.0 و سپس همهٔ کلاینت‌های سازگار طی یک برنامهٔ هماهنگ ارتقا یابند؛ فعال‌سازی موقت ALLOW_LEGACY_SYNC=true حفاظت تعارض را برای نوشتن v1 تضمین نمی‌کند و راهکار عادی ارتقا نیست. rollback قدیمی که metadata/عضویت جدید را نمی‌فهمد ممکن است حفاظت تعارض یا اقساط را از بین ببرد؛ توقف نوشتن و restore نسخهٔ سازگار باید در برنامهٔ بازگشت لحاظ شود.

برای اعمال تغییرات، روی شاخهٔ کاری commitهای عادی و push بدون force انجام دهید و main را از مسیر PR پس از پذیرش ادغام کنید. فایل‌ها را روی checkout فعلی با حذف recursive جایگزین نکنید. پوشه‌های .git، DB، local.properties، keystore.properties، کلیدها و cacheهای محلی جزو خروجی سورس نیستند. اگر PR ایجاد می‌شود به chat جاری وصل و handoff به‌روز شود. اکنون merge، انتشار عمومی و استقرار واقعی انجام نشده‌اند.
