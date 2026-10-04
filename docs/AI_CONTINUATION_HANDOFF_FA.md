# مرحلهٔ۱۵ — ذخیرهٔ موفق و تلاش دوبارهٔ همگام‌سازی، 2026-10-04

اگر callback زمان‌بندی همگام‌سازی پس از commit ویرایش، بازگردانی ویرایش، حذف معمولی، حذف تکراریِ بررسی‌شده، بازگردانی حذف یا learning یک Exception عادی بدهد، نتیجهٔ مالیِ ثبت‌شده دیگر به شکست تبدیل نمی‌شود. receipt و مصرف آن، journal حذف و syncStatus=PENDING حفظ می‌شوند. خطای learning پایگاه‌داده پس از تأیید اعلان نیز تأیید مالیِ ثبت‌شده را ناموفق اعلام نمی‌کند. خطای DB پیش از commit همچنان شکست واقعی ذخیره است؛ رکورد قدیمی یا ورودی نامعتبر Saved نمی‌گیرد. CancellationException دوباره پرتاب می‌شود و Errorهای JVM پنهان نمی‌شوند.

TransactionSyncDispatch callbackها را سریال می‌کند و فقط یک Boolean بدون کلید، SMS، snapshot یا متن exception برای هشدار همان repository نگه می‌دارد. در UI هشدار «اطلاعات ذخیره شده‌اند؛ شروع همگام‌سازی انجام نشد» و دکمهٔ retry مستقل از snackbar ذخیره/undo است. retry فقط درخواست scheduler را تکرار می‌کند؛ هیچ update، delete، undo یا learning اجرا نمی‌شود. شکست مجدد هشدار را حفظ و بازگشت موفق callback آن را پاک می‌کند. عملیات LOCAL_ONLY نه scheduler را فراخوانی می‌کند و نه هشدار نامرتبط را پاک می‌کند. دکمهٔ «همگام‌سازی اکنون» تنظیمات به همان درخواست امن روی IO وصل شده است؛ busy از درخواست‌های تکراری در UI جلوگیری می‌کند.

هشدار RAM/session-only و محدود به instance همان repository است؛ هشدار callback مربوط به receiver جداگانه خودکار به ViewModel منتقل نمی‌شود. وضعیت مالی PENDING و journal حذف در Room ماندگارند؛ بازکردن دوبارهٔ DB این وضعیت‌ها را نگه می‌دارد. پذیرفته‌شدن callback فقط درخواست زمان‌بندی است، نه پایان عملیات داخلی WorkManager، موفقیت شبکه یا حل تعارض. Future/Operation غیرهم‌زمان WorkManager در این مرحله مشاهده نشده است. پس از شروع دوبارهٔ برنامه هشدار محلی بازیابی نمی‌شود؛ retry دستی تنظیمات و worker دوره‌ای موجود در کد باقی‌اند، اما اجرای آن‌ها روی دستگاه هنوز پذیرش نشده است.

محدودهٔ اصلاح، مسیرهای review/delete/undo/learning یادشده و دکمهٔ دستی تنظیمات است. سایر callbackهای مستقیم در SMS ingestion، برنامه‌ریزی اولیهٔ application، learning/installment repositories و ViewModel هنوز باید مستقل بررسی شوند؛ ادعای اصلاح تمام خطاهای زمان‌بندی برنامه نمی‌شود. Room10، schema، backup/sync format، revision/conflict contract، journal حذف و undo ویرایش session-only مرحله۱۴ تغییر نکرده‌اند. XML/SMS واقعی، گزارش خصوصی و دادهٔ train در Git/CI/fixture/تحویل نیستند.

ساخت `010253755134eea4889d3ea781d3a263f658e87b`؛ tree `d6588209c0010f15f215802ed9ee23f63732e068`؛ [اجرای self-hosted](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37191712762) روی linux/x64. ۲۷۷ آزمون برنامهٔ میزبان در۵۴کلاس،۴۸سرور،۸ابزارCI و۶۰تعامل/تصویر در۹کلاس، failure/error/skip صفر دارند. ۱۰ آزمون Room/host SQLite جدید در۲۷۷ حساب شده‌اند: شکست ذخیره/undo/حذف/learning بعد از commit، بازشدن دوبارهٔ DB، حذف تکراری، تأیید اعلان، trigger واقعیِ rollback/learning، LOCAL_ONLY، retry بدون mutation و لغو. این اجرا SQLCipher/native نیست. شش UI جدید هشدار، retry صریح، busy، شکست دوباره، عدم ادعای موفقیت شبکه، هم‌زیستی undo و عرض۳۲۰/font۲/night با scroll را بررسی می‌کنند.

KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دو APK موفق‌اند. digest گیت‌هاب، CRC، checksum هر عضو، BUILD_ID، XML واقعی، package و امضای debugv2 تأیید شده‌اند. از۴۴PNG، 39 با مرحله۱۴ عیناً برابر و 5 تازه/تغییرکرده مشاهده شدند. شش benchmark تازه با۲۰هزار رکورد مصنوعی تأیید ساختار شدند؛ هیچ ادعای سرعت واقعی گوشی، SQLCipher یا import از آن‌ها نمی‌شود.

workflow کلی failure فقط در gate الزامی KVM است: permission_denied/errno13، mode0o660/gid993. تمام۶۴native در۹کلاس کامپایل و نام کلاس/متد در instrumentationDEX تطبیق شده، اما صفر اجرا و deviceAcceptance=False است. مجوز runner تغییر نکرده و gate ضعیف نشده است. تصاویر component جای navigation/TalkBack/گوشی واقعی نیستند.

APK آزمایشی com.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37 با همان امضای مرحله۱۴ است. SHA256 `c2d237938df63c841cc73b88087bbd147d6eb107400710e88a76246ae402547d`؛ instrumentation `be50b4156ff75a84033578ae48a6981ba6105715a67de22510571845348c21dd`. پس از ساخت فقط سه سند جاری کامل می‌شوند؛ سایر۳۶۴ از۳۶۷فایل با سورس ساخت یکسان می‌مانند. head/tree نهایی و all-blob/mode readback در git-push-verification.json کنار تحویل ثبت می‌شوند. راهنما و handoff CURRENT کنار APK، مرجع جاری هستند؛ اسناد داخل artifact snapshot زمان ساخت‌اند.

باقی‌مانده: مشاهده/مدل‌سازی شکست غیرهم‌زمان Operation در WorkManager، بررسی سایر مسیرهای scheduler و نیاز به هشدار ماندگار، اجرای همه۶۴native رمزگذاری/مهاجرت/هم‌زمانی، ارتقای گوشی، notification واقعی، حذف/undo پس از مرگ process، مسیر کامل edit/undo، TalkBack و همگام‌سازی دو دستگاه با انتخاب نسخه و پذیرش استقرار هماهنگ. undo ویرایش ماندگار، طراحی جداگانه لازم دارد. PR45 باز/draft است؛ main،merge،release،deployment و تنظیمات مدیریتی runner تغییر نکرده‌اند.

## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase15`؛ خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase15-2026-10-04`. مبنا head687222d14dc97583b7ab473400f31ae1423ef7d0،treea6e6c77826a8c4a61ba1e251297a93f35a830868 و۳۶۱فایل مرحله۱۴ بود؛ قبل از کپی تمام blob/modeها با GitHub زنده تطبیق شدند. سورس مرحله۱۵۳۶۷فایل دارد. head نهایی اسناد با commit ساخت متفاوت است؛ رسید CURRENT و git-push-verification.json را بخوانید.

مراحل طی‌شده:

- مرحلهٔ۱: حفظ داده هنگام خطای رمزگذاری و حریم خصوصی اعلان.
- مرحلهٔ۲: پروتکل تعارض sync با حفظ هر دو نسخه و محدودهٔ عدد SQLite.
- مرحلهٔ۳: هویت اقساط، گزارش انتقال داخلی/کارمزد و اتصال یکتای پیام تکمیلی.
- مرحلهٔ۴: آماده‌سازی self-hosted و APK آزمایشی.
- مرحلهٔ۵: هویت واحد زمان ارسال/دریافت پیامک ملت و بررسی تکرار.
- مرحلهٔ۶: جلوگیری از ثبت رسید فروشنده به عنوان پیام بانک و بررسی محلی SMS واقعی با مرز حریم خصوصی.
- مرحلهٔ۷: پیش‌نمایش ورود و بررسی صریح تکراری‌های قدیمی.
- مرحلهٔ۸: خوانایی گزارش‌ها و صفحهٔ خانه.
- مرحلهٔ۹: تاریخچهٔ بزرگ و benchmark مصنوعی.
- مرحلهٔ۱۰: صف پیامک ناشناخته و undo پایدار حذف تکراری Room10.
- مرحلهٔ۱۱: نمایش فشرده و باز/بسته‌کردن بخش‌ها با ترجیح محلی.
- مرحلهٔ۱۲: اقدام‌های تراکنش برای صفحه‌خوان، تأیید حذف در UI و فونت بزرگ.
- مرحلهٔ۱۳: حذف اتمی و undo امن/ماندگار معمولی.

جزئیات تاریخی در docs/PHASE*_FA.md، PROJECT_REVIEW_HANDOFF_FA.md و SYNC_V2_PROTOCOL_FA.md باقی‌اند؛ ادعاهای تاریخیِ «هنوز push نشده» بر وضعیت جاری مقدم نیستند.


- مرحلهٔ۱۴: ویرایش اتمی، undo مبتنی بر receipt، learning معتبر و تک‌مصرف و اتصال truthful UI/notification.


- مرحله۱۵: جداسازی شکست synchronous scheduler از نتیجهٔ مالی، retry مستقل و تأیید notification پس از learning failure.

مسیرها: data/TransactionSyncDispatch.kt، TransactionRepository.scheduleSyncIfNeeded/retrySyncScheduling/confirmSuggestion، FinanceViewModel.retrySyncScheduling/syncNow و FinanceManagerAppUi/FinanceSyncRetryUi. ۱۰ TransactionSyncDispatchRepositoryTest و معادل encrypted TransactionSyncDispatchDatabaseTest؛۶ SyncRetryTransactionsScreenshotTest و۲PNG. scripts/tests/test_native_results.py تمام۶۴native/۹کلاس را الزام می‌کند؛ workflow روی self-hosted linux x64 است و دوPNG phase15 اجباری‌اند.

نتایج Boolean/receipt فعلی حفظ شده‌اند. DB transaction پیش از scheduling commit می‌شود؛ catch فقط Exception عادی callback را به retryNeeded تبدیل می‌کند، CancellationException و Error را نمی‌بلعد. synchronized ترتیب درخواست‌های همین dispatcher را حفظ می‌کند. retry بدون DAO فراخوانی است؛ زمان/revision و تعداد تأیید rule را تغییر نمی‌دهد. LOCAL_ONLY هشدارِ قبلی را پاک نمی‌کند. هشدار RAM/private-instance است و پس از بازشدن DB false می‌شود، اما pending tombstone و journal باقی‌اند. WorkManager enqueueUniqueWork یک Operation غیرهم‌زمان دارد که اکنون منتظر آن نمی‌مانیم؛ callback-return را پذیرش شبکه یا persistence قطعی scheduler معرفی نکنید.

مراحل قبل محفوظ‌اند: dedupeKey/tombstone پیامک ملت، guard رسید فروشنده، import preview فقط‌خواندنی، unknown encrypted و purge متن، journal محلی hash آخرین حذف خارج sync/backup/export، پاک‌شدن journal در restore مالی، انتقال داخلی بدون income/expense و fee یک بار، اقساط با هویت صریح، تعارض sync با حفظ هر دو نسخه/انتخاب کاربر. هیچ XML/SMS واقعی به repository، CI، fixture یا بسته افزوده نشود؛ train/دقت بدون برچسب انسانی ادعا نشود.

از اتصال GitHub استفاده کنید؛ snapshotها.git ندارند. parent زنده/non-force/ref readback و تمام byte/modeها را کنترل کنید. raw CRLF/schema بدون newline حفظ شوند. Python در review-2026-09-30/.venv، Java17 در C:/Program Files/Java/jdk-17 و ابزارهای APK در phase4/runtime موجودند؛ authoritative Android build روی runner است. package-source/strictpatch واقعی و مقایسه همه۳۶۷فایل انجام می‌شود. helperهای خروجی را کورکورانه دوباره اجرا نکنید: prepare-tools.py فایل‌های ساخته‌شده را بازنویسی می‌کند و scriptهای بسته از overwrite جلوگیری می‌کنند.

validation-status.json، XML واقعی، workflow-log-summary.json و شواهد APK/visual/native در بسته هستند؛ DELIVERY_VERIFICATION.json کنار آن CRC/hash/patch را ثبت می‌کند.۱۰Room جدید زیرمجموعه۲۷۷unit و۸ابزار محلی همان۸runner هستند؛۶۴native کامپایل‌شده را با صفر اجرا جمع نکنید. KVM مشکل محیط است و مجوز میزبان تغییر نکرده؛ تا پذیرش native، گوشی، TalkBack و دو دستگاه PRdraft بماند. اسناد تاریخی phase14 هنوز مورد scheduler را باز نشان می‌دهند؛ سند جاری phase15 بر آن‌ها مقدم است.
