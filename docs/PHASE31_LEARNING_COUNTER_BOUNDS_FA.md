# مرحله۳۱ — سقف امن شمارنده‌های یادگیری

وضعیت: سورس پیاده‌شده و آزمون‌های آینده آماده؛ Android/Kotlin/Room/SQLCipher/UI/APK به درخواست کاربر معلق و runner پیگیری نشده است. مبنا مرحله۳۰ head929a4bbdcd331af5c1551324852bee636d03f587/tree200edc8d1d367b6a311290a4a6dc04c2e462eb15؛۴۳۳blob/mode/بایت تأیید و snapshot محفوظ.

## تغییر این مرحله

confirmations/corrections یادگیری اکنون اشباع می‌شوند: عددInt.MAX_VALUE بیشتر نمی‌شود و منفی نمی‌گردد. مقدار منفی تاریخی فقط وقتی همان قانون دوباره یاد گرفته شود، در همان نوشته به صفر نرمال می‌شود؛ اگر increment لازم است به۱ می‌رسد. startup/backfill دسته‌جمعی داده مالی نداریم. مسیر دسته یکسان، اختلاف با پیشنهاد، تغییر دسته و یادگیری دوبارهٔ tombstone همگی پوشش دارند. ساخت قانون تازه همچنان confirmations=1 و corrections=0/1؛ تغییر دسته یا tombstone confirmations را۱ می‌کند. سقف revisionLong.MAX_VALUE همچنان قبل از هر نوشته رد می‌شود. identity/createdAt/schema/categorypolicy/intenttransaction محفوظ؛ installmenttotal و rule undo تغییر ندارند. پس از اشباع هم learning event معمولی revision و intent را جلو می‌برد؛ رویداد مالی دوباره اجرا نمی‌شود.

۱۰ آزمون تازه file-backed Room و۱۰ body دقیق SQLCipher تعریف شده: شمارنده اولیه، سقف confirmations/confidence/reopen، سقف corrections، تغییر دسته، tombstone، مقدار منفی تاریخی، رسیدن به سقف/اشباع/revision/intent، markerfailure، outerrollback/cancellation و revisionMAX. Android هنوز اجرا/کامپایل نشده.۹CI محلی pass و gate تمامی۳۴۵native/۲۳کلاس را الزام می‌کند. تعداد مورد انتظار۶۴۰host/۷۴کلاس،۹۰UI/۱۴کلاس و۳۴۵native صرفاً تعریف source است و نتیجه build نیست.

## جمع کارهای انجام‌شده بدون runner

مرحله۲۹ head3d3781c07d1531c153d8279ea313402e97a1e53b: کپی عین note تراکنش مبنای قبلی، بدون «مثل تراکنش قبلی»؛ انتخاب بالاترین وزن و سپس تاریخ/revision/id پایدار در دسته برنده؛ متن future/خالی معتبر نیست. note دستی و فاصله/خط جدید هنگام ذخیره/اعلان محفوظ.۱۲host+۴native تازه تعریف شده.

مرحله۳۰ head929a4bbdcd331af5c1551324852bee636d03f587: پیشنهاد+revision+PENDING+intent اتمی، LOCAL_ONLY/DEBUG محفوظ، guard stale/deleted/confirmed/MAX/no-op، یک scheduling پس از commit برای batch، intent unpaired ingest حتیschedule=false. startup فقط marker ارسال قدیمی PENDING غیرDEBUG را بازیابی می‌کند؛ tombstone/old معتبر، marker قبلی محفوظ، بدون replay مالی.۲۴host+۲۴native تازه تعریف شد.۱۴ آزمون محلی actualDAO/recovery/journalSQL روی CREATEschema10 با SQLite host pass؛ این نتیجهٔ SQL است و Kotlin/Room/WorkManager/SQLCipher نیست. فایل‌های actualSQL و schema در مرحله۳۱ از مبنای مرحله۳۰ ثابت‌اند؛ ۱۴تست را دوباره به آمار۹CI جمع یا runtimeAndroid تلقی نکنید.

مراحل۲۹تا۳۱ هرکدام source commit جدا با [skip ci] دارند تا build به درخواست کاربر معلق بماند؛ workflow/gate/runneradmin تغییر داده نشده. بعد از آماده‌شدن runner، آخرین head باید با workflow_dispatch روی self-hosted ساخته و همه مراحل۲۸به‌بعد تأیید شود. PR45 باز/draft؛ main/merge/release/deploy تغییر ندارد. APK تأییدشدهٔ جدید برای این مراحل نداریم؛ build مرحله۲۷ تاریخی است و تغییرهای جاری را تأیید نمی‌کند. sourceZIP و fullblobmode proof، مدرک سورس‌اند.

## دقیقاً چه باقی مانده

|قدم|معیار تکمیل|
|---|---|
|آزمون و APK مراحل۲۸تا۳۱|پس از اعلام آمادگی runner، جدیدترین head build، Kotlin/KSP/lint/Room/UI و واقعیnative اجرا؛ artifact/digest/signature/BUILD_ID/DEX/images تأیید. snapshot مرحله۲۸ مربوط به صف تاریخی37293403579 است و نباید با latest اشتباه شود.|
|الگوهای شخصی SMS — قدم بعدی کدنویسی|SmsPatternRepository هنوز plain save، hard-delete و restore snapshot دارد؛ expected version/receipt و حفاظت در برابر بازگردانی قدیمی، پیام موفقیت/خطا واقعی و rollback/concurrency tests. local-only هستند.|
|گیرکردن زمان‌بندی|submit/addListener/checkpoint ممکن است پیش از deadline blocking باشد؛ پاسخ فوری/deadline/eventorder/storagefailure و latecallback tests.|
|profile/lock|DB/session switch، worker/recovery/reset/receipt، stress cancellation/deadlock؛ sessiongate مرحله۳۰ audit کامل را جایگزین نمی‌کند.|
|native/device|SQLCipher/schema10/installupgrade/killrestart/WorkManager/اعلان/undo حذف پایدار؛ اجرای تعریف۳۴۵روش را بدونXML اجرا قبول نکنید، KVMerrno13 تاریخی pass نیست.|
|رابط واقعی|navigation/TalkBack/RTL/fontبزرگ/keyboard/lightdark/errorundo روی device؛ component screenshot کافی نیست.|
|دوکلاینت staging|edit هم‌زمان/offline/reconnect/deleteundo/backuprestore/profile؛ هر دو نسخه conflict محفوظ و انتخاب کاربر. محیط هنوز داده نشده.|
|انتشار|پس از gates، reviewdraft/merge با مجوز، signing/release/rollback و گزارش پذیرش؛ فعلاً انتشار انجام نشده.|
|بهبود مستقل|undo پس از restart برای رسید RAM؛ parser با SMSخصوصیِ برچسب‌خورده؛ clock ثابت screenshot.|

## خطاها و دستور ادامه برای AI دیگر

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase31؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase31-2026-10-05. implement یک‌بار اجرا شده و روی modifiedsource دوباره اجرا نشود. source-manifest/base-manifest/base-tree/PUSH_VERIFICATION هویت خامUTF8/CRLF و mode را دارند؛ sourceZIP با CRC/allbytes/allmodes و CURRENT همراه تأیید می‌شود. سورس مرحله۲۸/۲۹/۳۰ محفوظ است. تمام schema10/entity/server/sync(exportها شاملSyncSchedulerمرحله۳۰)/backup/پارسر و production suggestionSQL از مبنای مرحله۳۰ این phase ثابت‌اند؛ تغییر این phase فقط learningcounter +tests +docs+gatecount. privateSMS در Git/CI/fixtures/بسته نیست. دو pyc قدیمی tracked baseline ثابت‌اند، pyc تازه افزوده نشده.

خطاهای ابزار پیشین: خواندن متن با encodingWindows/مسیر android.yml و metadata nullable fixture SQL اصلاح شد؛ مرحله۳۰ SQL۱۴pass پس از اصلاحfixture ازPRAGMA، بدون تضعیفassertion. اسکریپت آماده‌سازی source ابتدا دو pyc موجود baseline را جدید تلقی کرد؛ شرط به ممنوعیت pyc جدید و محافظت baseline تغییر کرد. nativefixtures retry از repository ثابت و parserhint واقعی استفاده می‌کنند. هیچ خطای Android جاری قابل گزارش نیست چون اجرا نشده؛ فقدان kotlinc/runner را pass ننامید. کاربر صریحاً runner را فعلاً خودش درست می‌کند؛ status آن poll نشود و adminpermission تغییر نکند. پس از هر مرحله sourcepushnonforce/freshparent/fulltree readback و handoff جدید آماده شود. وضعیت این سند از تاریخچه پایین مقدم است.
