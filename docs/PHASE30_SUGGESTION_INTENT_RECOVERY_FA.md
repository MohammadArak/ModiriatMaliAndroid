# مرحله۳۰ — پیشنهاد اتمی و بازیابی ارسال‌های قدیمی

وضعیت: سورس پیاده‌شده؛ build/Kotlin/Room/SQLCipher/UI به درخواست کاربر معلق. رانر و اجرای صف‌شده مرحله۲۸ پیگیری نشده‌اند. آخرین build تأییدشدهٔ تاریخی مرحله۲۷ است؛ هیچ آمار تاریخی یا تعداد test definition شاهد پذیرش مراحل۲۸تا۳۰ نیست.

مبنا مرحله۲۹ head3d3781c07d1531c153d8279ea313402e97a1e53b/tree b6e9e483af5f07043d5b9462c724dac4f165f298؛۴۲۹blob/mode/بایت تأیید و snapshot قبلی محفوظ. مرحله۲۹ کپی دقیق note قبلی بدون متن «مثل تراکنش قبلی» و حفظ note دستی/فاصله/خط جدید را دارد؛۸model+۴Room+۴native تازه تعریف شده و۹CI محلی pass؛ Android معلق است.

## رفتار جدید

refreshPendingSuggestions اکنون در withFinancialTransaction مالک بیرونی یا nested owner مجاز انجام می‌شود. انتخاب history/rules/targets و updateSuggestion در همان Room transaction است. DAO فقط row موجود با status=PENDING، deletedAt=null و updatedAt مورد انتظار را تغییر می‌دهد؛ Int affected rows بازمی‌گرداند. پیشنهاد یکسان، row بررسی‌شده/حذف‌شده و revisionMAX بی‌اثرند. revision=max(now,old+1)، syncStatus برای sourceDEBUG/LOCAL_ONLY محلی می‌ماند و بقیه PENDING می‌شوند. دادهٔ پیشنهاد و marker همگام‌سازی با هم commit/rollback می‌شوند؛ update موفقِ محلی marker نمی‌سازد. batch تغییرکردهٔ قابل‌ارسال فقط یک درخواست پس از commit می‌دهد. raw caller transaction حتی dispatcher دیگر پیش از write رد می‌شود. nested failure caught تراکنش outer را rollback-only می‌کند. شکست enqueue پس از commit نتیجه را دوباره مالی اجرا نمی‌کند و retry فقط scheduling است.

suggestFromHistoryIfUnpaired نیز همان helper را استفاده می‌کند؛ حتی ingest با scheduleSync=false، اگر پیشنهاد قابل‌ارسال نوشته شده باشد marker پایدار ثبت می‌شود، بدون enqueue فوری. تغییر پیشنهاد category/note/status مالی تراکنش را بازنویسی نمی‌کند؛ suggestedReason متن دقیق مرحله۲۹ را حفظ می‌کند. ACK قدیمی با updatedAt قدیمی نمی‌تواند پیشنهاد جدید را SYNCED کند.

LegacyPendingSyncRecovery فقط داخل transaction، اگر marker قبلی هست همان generation را حفظ می‌کند؛ در غیر این صورت وجود transactions با syncStatus=PENDING و source غیرDEBUG را می‌خواند و marker می‌سازد. tombstone و رکورد قدیمی هم برای ارسال معتبرند؛ SYNCED/LOCAL_ONLY/DEBUG marker نمی‌سازند و healthy read جدول عملیاتی ایجاد نمی‌کند. هیچ تراکنش/مبلغ/revision/note بازنویسی یا عملیات مالی replay نمی‌شود. SyncScheduler startup همان configured/HTTPS gate قبلی را حفظ می‌کند و session را قبل و بعد بررسی می‌کند؛ عدم تطابق enqueue را رد می‌کند. این تغییر، audit کامل profile/lock را تمام نمی‌کند. snapshot/سیاست ارسال سایر entityها و ACK سرور تغییر ندارند؛ marker فقط scheduling intent است.

## اعتبارسنجی انجام‌شده و معلق

۱۴ آزمون محلی روی SQL واقعی TransactionDao، query واقعی recovery/journal و CREATE SQL خروجی واقعی schema10 با SQLite host pass؛ متن فارسی/خط جدید، guard stale/deleted/confirmed، LOCAL_ONLY، ACK قدیمی، تکرار revision، rollback، شکست marker، شکست row دوم batch، tombstone/debug و reopen کنترل شد. این اجرای SQL است، نه اجرای Kotlin/Room/SQLCipher/WorkManager.۹CI محلی pass و تمام۳۳۵ روش native/۲۲کلاس را gate الزام می‌کند.

۲۴ آزمون تازه واقعی file-backed Room و۲۴ body دقیق SQLCipher تعریف و هم‌ارزی bodyها محلی تأیید شد: refresh/reopen/no-op/local/debug/future/MAX/deleted/reviewed/old/unrelated/staleDAO/ACK، markerfailure/batchrollback/cancellation/raw/owned/nestedcaught، schedulereject/retry/concurrency/batchcount، unpairedingest، legacyrecovery/healthyread/debug/priorgeneration/failure/outerrollback/staleworker/recoveryactor. هنوز اجرا/کامپایل Android نشده‌اند. انتظار۶۳۰host/۷۳کلاس،۹۰UI/۱۴کلاس و۳۳۵native/۲۲کلاس فقط تعداد بر اساس source است، نتیجه build نیست. فایل LOCAL_SQL_VERIFICATION.json نسخه SQLite و محدودیت اجرا را ثبت می‌کند.

خطای helper محلی: fixture ابتدا فرض می‌کرد تمام field metadataهای schema دارای notNull هستند؛۱۳test در setup شکست خوردند. fixture از PRAGMA جدول ساخته‌شده با SQL واقعی schema خوانده شد و همان۱۴ قرارداد بدون حذف assertion pass شدند. در بازبینی، fixture Room به repository ثابت برای بررسی retry و account واقعی استخراج‌شده از parser نمونهٔ مصنوعی اصلاح شد. این خطای ابزار/fixture است؛ محصول روی Android هنوز آزموده نشده. Kotlin compiler محلی موجود نیست و buildAndroid محلی انجام نشده.

schema10/entity/server/export/backup/پارسر/corpus تغییر ندارد؛ دو pyc موجود در baseline tracked ثابت‌اند و pyc تازه افزوده نشده. privateSMS خارج Git/CI/testfixture/ZIP. commit با [skip ci]، nonforce/freshparent/readback/fulltree؛ main/merge/release/deploy/runneradmin ثابت، PR45 باز/draft.

## کارهای باقی‌مانده با معیار تکمیل

|قدم|معیار تکمیل|
|---|---|
|تأیید مراحل۲۸تا۳۰|پس از اعلام آمادگی runner، آخرین head را روی self-hosted Linux/x64 build و Kotlin/KSP/lint/Room/UI اجرا کنید؛ APK/digest/signature/BUILD_ID/images/DEX تأیید؛ native فقط با XML اجرای واقعی و بدون skip پذیرفته شود. KVMerrno13 قبلی را nativepass ننامید.|
|حدود شمارنده یادگیری|confirmations/corrections بدون Int overflow؛ policy واضح و boundary+rollback+intent tests.|
|الگوهای شخصی SMS|guard full expected/receipt برای save/delete/undo، بدون hard-delete/resurrect از snapshot قدیمی، خطای UI واقعی و tests.|
|گیرکردن scheduling|submit/addListener/checkpoint پیش از deadline ممکن است blocking باشد؛ پاسخ فوری و timeout، eventorder و storagefailure tests.|
|profile/lock|تعویض DB/session، receipt/worker/recovery/reset، stress cancellation/deadlock؛ این phase فقط sessiongate را حفظ کرده.|
|دستگاه و رابط واقعی|install/upgrade/schema10/SQLCipher/kill/restart/WorkManager/اعلان/undo حذف پایدار و navigation/TalkBack/RTL/font/keyboard/lightdark.|
|دوکلاینت staging|edit هم‌زمان،offline/reconnect/deleteundo/backuprestore/profile؛ حفظ هر دو نسخه conflict با انتخاب کاربر. محیط هنوز ارائه نشده.|
|انتشار|پس از gates، PRdraftreview و merge/signing/release/rollback با مجوز؛ فعلاً انتشار انجام نشده.|
|بهبود مستقل|undo بعدrestart برای رسیدهای RAM؛ parser با corpus خصوصی برچسب‌خورده؛ clock ثابت screenshot.|

## ادامه برای AI دیگر

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase30؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase30-2026-10-05. implement فقط یک‌بار؛ snapshot قبلی محفوظ و کد build صف‌شده37293403579 مرحله۲۸ را تغییر ندهید. build هنوز پیگیری نشود. برای ادامه remote head تازه را با PUSH_VERIFICATION و همه blob/mode/bytes تطبیق دهید؛ prepare-push و verify-and-package برای source-only است، proof APK نمی‌دهد. آزمون SQL مستقل با test-production-sql.py در خروجی است. فایل CURRENT کنار sourceZIP وضعیت/هویت و همین باقی‌مانده را دارد. تاریخچه زیر بر وضعیت جاری مقدم نیست.
