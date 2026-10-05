# ادامهٔ کار ModiriatMaliAndroid — پایان پیاده‌سازی مرحلهٔ دوم

تاریخ 2026-09-30، Asia/Tehran. این سند وضعیت جدید را توضیح می‌دهد و بر بخش sync در handoffهای قدیمی اولویت دارد. عین آن داخل سورس در docs/PHASE2_HANDOFF_FA.md قرار می‌گیرد. مطابق درخواست کاربر، مراحل، خطاها و گام‌های باقی‌مانده همراه خروجی‌اند.

## تصمیم کاربر و محدوده

کاربر پس از بررسی کامل و مرحلهٔ اول گفت «بریم مرحله بعدی». برای تعارض پاسخ داد: **حفظ هر دو نسخه و انتخاب کاربر**. مرحلهٔ دوم R02 (sync) و R07 (محدودهٔ عدد SQLite) پیاده شد. هیچ انتشار یا تغییر remote انجام نشده؛ کد Android هنوز تأیید build/native ندارد. سیاست انتخاب نسخه را به last-writer-wins برنگردانید.

## هویت و مسیرها

- مخزن خصوصی: https://github.com/MohammadArak/ModiriatMaliAndroid/
- base و head کنترل‌شده با GitHub plugin: c45f1de10418d5e906d49f99e9a2562f3a86a6a7.
- مبنای دست‌نخوردهٔ 266 فایل: D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid
- بررسی کامل و manifest blob اصلی: D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-review-2026-09-30
- مرحلهٔ اول 274 فایل: D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase1
- **سورس فعال:** D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase2
- **خروجی فعال:** D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase2-2026-09-30

Farkha پروژهٔ دیگری است؛ کد و DB آن را تغییر ندهید. پوشه‌های Android snapshot و بدون .git هستند. clone احرازشده روی ویندوز قبلاً شکست خورد؛ blobها با GitHub plugin دریافت شدند و hashشان تأیید شد. برای Git کار واقعی، checkout احرازشده و head تازه بگیرید. phase2.patch روی مرحلهٔ اول و cumulative-phase2.patch روی commit اصلی اعمال می‌شود؛ هر دو فقط فایل‌های صریح manifest را دارند. DELIVERY_VERIFICATION.json هویت فایل‌ها و بسته‌ها را ثبت می‌کند.

برنامه: 2.6.0/code27، Room9، min26/compile37/target36؛ Gradle9.7.1، AGP9.3.2، Kotlin2.4.10، KSP2.3.11، Room2.8.4، SQLCipher4.19.0 و JDK17. نسخهٔ سرور اکنون 1.6.0 است. نسخهٔ APK هنوز افزایش نیافته و APK جدیدی تولید نشده است.

## انجام‌شده

1. بررسی 9 یافتهٔ R01..R09 انجام شد. مرحلهٔ اول R01 حفاظت کلید/DB در failure و R03 سیاست privacy اعلان را اصلاح کرد؛ کد آن حفظ شده است.
2. کپی مستقل از تمام فایل‌های مرحلهٔ اول، بعد از تطبیق SHA256 ساخته شد؛ base و مرحلهٔ اول تغییر نکردند.
3. server/sync_v2.py موتور واقعی SQLite: تغییرات AUTOINCREMENT، trigger برای شش جدول، seed موجودها، CAS، receipt، conflict snapshots و resolution.
4. main.py APIهای v2 و اعتبارسنجی مدل/64-bit را وصل می‌کند. read با BEGIN و write با BEGIN IMMEDIATE انجام می‌شود. هیچ تصمیم پذیرش بر پایهٔ زمان دستگاه نیست.
5. Worker از SyncV2Coordinator استفاده می‌کند؛ همهٔ جدول‌های مالی شامل tombstone خوانده می‌شوند. پروفایل watermark ندارد. fingerprint کل محتوا و acknowledgement هر رکورد معیار dirty است.
6. receipt replay، نسخهٔ تازهٔ سرور را همراه رسید اصلی می‌دهد؛ پس از رد موقت remote هنگام dirty بودن، تغییر سرور پشت cursor گم نمی‌شود. lost resolution پس از crash قابل بازیابی است.
7. SyncStateStore دو جدول عملیاتی را داخل SQLCipher ایجاد می‌کند؛ entity/schema مالی Room9 تغییر نکرد. metadata در backup هشت جدول مالی نیست. restore و configure/clear در تراکنش Room، نسل قبلی را بی‌اعتبار می‌کنند. تست اتصال منتظر ذخیرهٔ تنظیمات می‌ماند.
8. Mutex مشترک، Worker دستی/دوره‌ای و resolution را سریال می‌کند. local edits جداگانه ادامه دارند؛ پاسخ فقط وقتی payload هنوز برابر snapshot است جایگزین می‌شود. ویرایش جدید حین شبکه pending می‌ماند.
9. SyncConflictsActivity از تنظیمات باز می‌شود و نسخهٔ دستگاه/سرور را نشان می‌دهد. تا auth gate پوشیده است؛ مبلغ مخفی و privacy raw SMS رعایت می‌شوند. انتخاب دوبارهٔ stale، نیازمند reload است.
10. نسخه‌های اصلِ conflict و نسخه‌های واقعاً بررسی‌شده در زمان انتخاب حفظ می‌شوند. حتی انتخاب سرور، local جدید را از آرشیو حذف نمی‌کند. archive هنوز صفحهٔ مرور جدا ندارد؛ API conflict/{id} و SQLite آن را نگه می‌دارند.
11. جابه‌جایی فاقد هدف معتبر deferred می‌شود: ack/receipt موفق ندارد، pending باقی می‌ماند و سایر رکوردها ادامه می‌یابند. در اجرای بعد retry می‌شود و lastError نیاز به بررسی هدف را نشان می‌دهد.
12. FinancialGoalDao.upsert به @Upsert تغییر کرد تا REPLACE باعث cascade حذف فرزندان نشود. تست native اضافه شده، اما اجرا نشده است.
13. v1 sync/profile به‌صورت پیش‌فرض HTTP426 می‌دهند. ALLOW_LEGACY_SYNC=true فقط حالت اختیاری قدیمی است؛ در آن حالت تضمین انتخاب نسخه برای نوشتن v1 برقرار نیست. auth/stats/backup قدیمی همچنان قابل استفاده‌اند.

## آزمون و خطا

- **46 pytest موفق:** 30 core SQLite، 12 HTTP واقعی و 4 security موجود. داده‌ها ساختگی، محیط temp جدا؛ middleware/auth/CAS/overflow/nested SMS واقعاً اجرا شدند. server-tests.txt نتیجهٔ نهایی است.
- **server smoke موفق:** روی temp و حالت legacy صریح. FINANCE_DB_PATH نیز داخل temp تعیین شد تا متغیر محیط کاربر به DB واقعی اشاره نکند.
- **20 JUnit موفق:** DatabaseKeyPreparationTest، FinancialNotificationPolicyTest، SyncRevisionPolicyTest و SyncWireIdentityTest. production Kotlin، JUnit4.13.2 و org.json واقعی؛ این مجموعه Android stub ندارد. compiler پروب2.4.0 است، نه compiler محصول2.4.10.
- type probe منطق sync/codec/DAO/ServerPreferences با Kotlin/coroutines/JSON واقعی موفق شد. typeprobe/ APIهای پلتفرم را فقط با امضا شبیه‌سازی می‌کند؛ هر اجرای stub error می‌دهد. این شواهد، Room/KSP/Compose/Android را تأیید نمی‌کنند.
- syntax تمام 175 فایل Kotlin بدون خطا بررسی شد؛ parser فقط syntax است.
- Gradle offline و online، پیش از compile روی AGP9.3.2 در خط7 build.gradle.kts متوقف شدند. android-build.log شرح و فرمان دارد. AGP/SDK/native را در محیط آماده بررسی کنید؛ CI قدیمیِ base، شاهد این سورس نیست.
- نصب اولیهٔ pinned Python deps روی files.pythonhosted.org timeout شد. metadata رسمی PyPI با JDK TLS دریافت و wheelهای mirror فقط پس از تطبیق SHA256 نصب offline شدند. 27 package در venv بررسی نصب است؛ test-dependencies.json مدرک نسخه/هش است. runtime داخل ZIP نیست.
- pytest temp پیش‌فرض ویندوز WinError5 داشت؛ با basetemp تازه داخل output/runtime و بررسی محدودهٔ مسیر حل شد. cleanup SQLite اتصال thread را صریح می‌بندد.
- یک خطای نوع heterogeneous array در Kotlin2.4 پیدا شد؛ arrayOf<Any?> در SyncStateStore اصلاح شد. تست resolution هم تغییر identity را قبل از canonicalization بررسی می‌کند.

## قواعد حفظ داده

- R01 مرحلهٔ اول: engine/key failure مجوز پاک کردن کلید، rename دیتابیس یا plaintext fallback نیست. این مسیر را به حالت قبلی برنگردانید.
- row metadata مربوط به نسخهٔ واقعاً acknowledged است؛ pull یک local dirty، base_revision آن را جلو نمی‌برد. تمام محتوا، نه فقط updatedAt، چک شود.
- outcome conflict/deferred را SYNCED نکنید. receipt و feed را بی‌برنامه پاک نکنید. version انتخاب‌شده هم زیر CAS است؛ نسخهٔ دیگر حذف نمی‌شود.
- پول/JSON conflict را در SharedPreferences یا log ننویسید. metadata داخل SQLCipher است؛ legacy cursor/watermark در prefs منبع پروتکل v2 نیست.
- tag/split=null در v2 حذف معتبر است. sender/raw_sms مدارک محلی حفظ یا مطابق policy پاک می‌شوند؛ fallback زمانی قدیمی را استفاده نکنید.
- collision دو ID مالی مستقل را با حذف خودکار حل نکنید. LEGACY_ID_COLLISION به بررسی دستی نیاز دارد.
- restore فایل سرور باید با سرویس متوقف، backup/WAL سازگار و dataset UUID تازه باشد. تشخیص پایین‌آمدن head کمک می‌کند، ولی جای epoch تازه برای تمام حالت‌های rollback را نمی‌گیرد.
- این سرویس single owner با کلید مشترک است. client_id احراز هویت چندکاربره نیست. آرشیو و history فعلاً retention/pruning ندارند؛ رشد حجم را پایش کنید.

## ادامهٔ لازم

1. در محیط SDK/JDK17 آماده، testDebugUnitTest، lintDebug/lintRelease، assembleDebug و connectedDebugAndroidTest اجرا شود. تست جدید SyncStateDatabaseTest و تست‌های encryption/migration/privacy مرحلهٔ اول حیاتی‌اند. Room بازگشایی با دو جدول عملیاتی، metadata پس از restore و upsert هدف بدون cascade تأیید شوند.
2. روی دو دستگاه/امولاتور، ساعت آینده/گذشته و ویرایش هم‌زمان/همان میلی‌ثانیه، پاسخ گم‌شده، هر دو انتخاب، ویرایش حین پاسخ، تغییر URL/API key حین sync، restore حین sync و وضعیت هدف حذف‌شده آزمون شوند. RTL، پوشش قفل، hideAmounts و نمایش تصمیم‌ها هم بصری بررسی شوند. این پذیرش گوشی اجرا نشده است.
3. سپس مرحلهٔ سوم: R04 شناسهٔ ثابت سری اقساط، R05 باقی‌ماندن کارمزد انتقال داخلی در هزینه و R06 اتصال یک‌به‌یک context پیامک. شواهد دقیق و fixtureهای قبلی در PROJECT_REVIEW_FA.md/پوشهٔ review است. این سه اصلاح هنوز انجام نشده‌اند.
4. مرحلهٔ انتشار: R08 الزام migration/encryption/native در gate انتشار و R09 هماهنگی مستندات/versionCode. نسخهٔ جدید APK افزایش یابد؛ استقرار server1.6 و ارتقای همهٔ دستگاه‌ها هماهنگ شود. server را با دستگاه قدیمیِ فعال، بدون برنامهٔ ارتقا منتشر نکنید.
5. پس از checkout Git احرازشده، patch مناسب را اعمال و diff را بازبینی کنید. branch/PR/CI/push/merge/deploy این خروجی هنوز انجام نشده؛ وضعیت را برای کاربر دقیق اعلام کنید.
