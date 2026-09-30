# همگام‌سازی بازبینی‌محور و انتخاب نسخه

این مسیر در سرور 1.6.0 اضافه شده است. شمارهٔ بازبینی SQLite ترتیب تغییرات را تعیین می‌کند؛ ساعت دستگاه فقط اطلاعات رکورد است. Android از API v2 استفاده می‌کند و به v1 برنمی‌گردد.

## قرارداد

- `GET /api/v2/sync/state`: protocol=2، شناسهٔ مجموعهٔ داده و آخرین بازبینی.
- `POST /api/v2/sync/push`: client_id، dataset_id و حداکثر 100 رکورد. هر رکورد kind، base_revision، operation_id، client_fingerprint و payload دارد. اعتبارسنجی همان مدل‌های مالی موجود است و مقدار integer خارج از signed 64-bit رد می‌شود.
- نتیجهٔ هر رکورد `applied`، `unchanged`، `conflict` یا `deferred` است؛ تعداد accepted معیار موفقیت نیست. mismatch بازبینی، نسخهٔ سرور را تغییر نمی‌دهد و هر دو snapshot را ثبت می‌کند. identical business content با ساعت متفاوت، نیازمند تعارض نیست. نبود/حذف هدفِ لازم برای جابه‌جایی، deferred است؛ نه رسید موفق می‌گیرد و نه بقیهٔ رکوردها را متوقف می‌کند. دستگاه آن را pending نگه می‌دارد، نیاز به بررسی را نشان می‌دهد و در اجرای بعد دوباره می‌فرستد.
- شناسهٔ تراکنش بر اساس dedupe_key و قانون بر اساس match_type/match_value canonical می‌شود. دو شناسهٔ مستقلِ از قبل موجود، خودکار حذف نمی‌شوند؛ `LEGACY_ID_COLLISION` نیازمند بررسی دستی است.
- operation_id در محدودهٔ client_id رسید ماندگار دارد. retry بعد از پاسخ گم‌شده دوباره اعمال نمی‌شود. پاسخ replay علاوه بر رسید اصلی، latest_payload/latest_revision را می‌دهد تا تغییر سرور که قبلاً هنگام dirty بودن رکورد از آن عبور شده، فراموش نشود.
- `GET /api/v2/sync/pull?dataset_id=...&cursor=...&limit=500`: feed همهٔ شش نوع رکورد و tombstoneها، next_cursor و has_more. snapshotِ payload/revision/cursor یک تراکنش خواندن واقعی SQLite است. یک رکورد می‌تواند در feed تکرار شود؛ payload آخرین وضعیت همان snapshot است.
- `GET /api/v2/sync/conflicts?client_id=...&after_id=...`: صفحه‌بندی 100 مورد حل‌نشده. `GET .../conflicts/{id}?client_id=...` snapshotهای اصلی، نسخهٔ فعلی سرور و رسید انتخاب را برمی‌گرداند.
- `POST .../conflicts/{id}/resolve`: choice=local/server، expected_revision، client_fingerprint، operation_id، client_id، dataset_id و payload فعلی دستگاه. بازبینی قبل از انتخاب با CAS بررسی می‌شود. snapshotهای واقعاً بررسی‌شده، حتی با انتخاب سرور، در review_local_payload/review_server_payload نیز نگهداری می‌شوند. انتخاب تکراری رسید انتخاب قبلی را برمی‌گرداند.

همهٔ مسیرها همان X-API-Key و middleware حریم خصوصی را دارند. اطلاعات raw_sms پیش از ذخیره، مطابق تنظیم سرور حذف یا پاک‌سازی می‌شود. سرویس همچنان برای یک مالک با کلید مشترک است؛ client_id یک جداسازی حساب/مجوز چندکاربره نیست.

## سازگاری و استقرار

سرور جدید به‌صورت پیش‌فرض چهار مسیر sync/profileِ v1 را با HTTP426 / UPGRADE_CLIENT_REQUIRED متوقف می‌کند؛ auth/check، stats و backup تغییر رفتار ندارند. v1 می‌توانست قبل از ارسال، تغییر پروفایل محلی را با pull از بین ببرد، بنابراین مسدود کردن push به‌تنهایی کافی نبود. همهٔ دستگاه‌های فعال باید به برنامهٔ v2 ارتقا یابند. در صورت نیاز به آزمایش سازگاری، ALLOW_LEGACY_SYNC=true مسیرهای قبلی را فعال می‌کند؛ در این حالت تضمین حفظ تعارض برای نوشتن‌های v1 برقرار نیست. smoke_test این حالت را صریحاً فقط روی دیتابیس موقت فعال می‌کند.

پیش از استقرار، SQLite backup سازگار بگیرید؛ کپی فایل اصلی بدون توجه به WAL کافی نیست. schema سرور فقط جدول/index/trigger اضافه می‌کند و سطرهای مالی موجود seed می‌شوند. triggerها تغییرهای مسیر قدیمی را نیز ثبت می‌کنند. rollback به سرور قدیمی پس از فعال‌شدن v2 نیازمند تصمیم عملیاتی است؛ تضمین بازبینی و تعارض آن سرور را ندارد.

APK جدید هنوز باید در محیط Android کامل build و روی دو دستگاه تأیید شود. انتشار امضاشده و افزایش versionCode در این خروجی انجام نشده است. server 1.6.0 را جداگانه روی محیط واقعی فعال نکنید تا ارتقای دستگاه‌ها آماده باشد.

## نگهداری و بازیابی

- sync_v2_changes، sync_v2_operations و sync_v2_conflicts عمداً pruning خودکار ندارند. حذف تاریخچه یا رسید بدون طراحی reset/retention باعث شکستن idempotency و cursor می‌شود. افزایش حجم DB باید پایش شود.
- حذف مالی فقط soft delete است. hard delete دستی پشتیبانی نمی‌شود؛ feed در صورت برخورد به رکورد فیزیکی مفقود، به‌جای عبور خاموش متوقف می‌شود.
- هنگام جایگزینی/restore فایل دیتابیس سرور، سرویس را متوقف کنید، backup اصلی و WAL را حفظ کنید و dataset_id را به UUID تازه تغییر دهید. سرور راه‌اندازی‌شده باید sync_v2_meta.name='dataset' جدید داشته باشد. این تغییر نیازمند عملیات بازیابی آگاهانه است، نه reset خودکار دادهٔ مالی. کاهش head نیز سمت Android موجب بازسازی baseline می‌شود، اما برای تمام حالت‌های بازگشت تاریخچه، UUID تازه لازم است.
- Android metadata بازبینی، fingerprint و conflict_id را داخل همان SQLCipher و جدول‌های عملیاتیِ خارج از entityهای مالی Room v9 نگه می‌دارد. API key همچنان در Keystore است. metadata وارد backup مالیِ هشت جدول نمی‌شود.
- restore دستگاه، metadata را داخل همان تراکنش بازیابی بی‌اعتبار می‌کند؛ پاسخ شبکهٔ قدیمی حق نوشتن روی دادهٔ بازیابی‌شده ندارد. تغییر URL، کلید یا reset نیز نسل session را عوض می‌کند.
- local edit حین push/resolution با fingerprint کامل تشخیص داده می‌شود و باقی می‌ماند؛ حتی وقتی updatedAt برابر یا عقب‌تر است. tag/split=null در v2 پاک کردن معتبر است و fallback زمانیِ v1 استفاده نمی‌شود.
- انتخاب نسخه در تنظیمات همگام‌سازی، پشت قفل برنامه قرار دارد و hideAmounts در نمایش مبلغ رعایت می‌شود. رفع تعارض هدفِ حذف‌شده ممکن است پیش‌نیاز ارسال جابه‌جایی مرتبط باشد.

## آزمون

از ریشهٔ سورس: `python -m unittest discover -s server/tests -p test_sync_v2_core.py -v` بدون وابستگی خارجی، SQLite و SyncEngine واقعی را اجرا می‌کند. برای HTTP واقعی: ابتدا requirements-dev.txt را در محیط جدا نصب کنید، سپس `python -m pytest server/tests -q` و `python server/smoke_test.py` اجرا شوند.

Android: testDebugUnitTest، lintDebug/lintRelease، assembleDebug و connectedDebugAndroidTest باید در محیط SDK و dependency آماده اجرا شوند. SyncStateDatabaseTest نگهداری metadata در SQLCipher پس از بازگشایی، رد پاسخ قدیمی بعد از restore و حفظ جابه‌جایی پس از upsert هدف را بررسی می‌کند. این تست، جای اجرای واقعی روی گوشی را نمی‌گیرد.
