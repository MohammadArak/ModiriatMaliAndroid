# مرحلهٔ۲۳ — ساخت تازه هنوز تأیید نشده

نشان scheduling برای بودجه، دارایی/بدهی و هدف/حرکت هدف همراه تغییر مالی در همان Room transaction اضافه شده است؛ درخواست‌های موجود UI تغییر نکردند. شواهد پایین متعلق به مرحلهٔ۲۲ و تاریخی‌اند؛ نتیجهٔ تازه پس از self-hosted جایگزین خواهد شد. سورس fixes-phase23، خروجی phase23-2026-10-04؛ PHASE23_FINANCIAL_PRODUCER_INTENT_FA.md و WORK_IN_PROGRESS_HANDOFF_FA.md مرجع WIP هستند. هنوز APK یا native جدید پذیرفته نشده. privateSMS واردGit/CI/بسته نشود؛ main/PRdraft/release/deploy/runnerpermissions ثابت‌اند.

---

# مرحلهٔ ۲۲ — درخواست پایدار برای ارسال تغییرات ثبت‌شده

وضعیت فعلی: ساخت و آزمون‌های host موفق‌اند؛ native فقط کامپایل شده و به دلیل مجوز KVM اجرا نشده است. این نسخه آزمایشی و PR45 باز/draft است.

نشان یک‌ردیفی `sync_dispatch_intent` در همان تراکنش پایگاه دادهٔ رمزگذاری‌شدهٔ تغییر مالی نوشته می‌شود. اگر برنامه پس از commit و پیش از درخواست WorkManager بسته شود، راه‌اندازی بعدی با سرور HTTPS تنظیم‌شده، یک بار درخواست ارسال می‌دهد. هیچ عملیات ثبت، ویرایش، حذف، آموزش یا بازگردانیِ مالی دوباره اجرا نمی‌شود. خواندن سالم جدول را ایجاد نمی‌کند؛ نشان فقط UUID نسل درخواست را نگه می‌دارد و فاقد شناسهٔ مالی، پیامک و اطلاعات سرور است.

هر تغییر جدید نسل تازه‌ای می‌نویسد. worker پیش از sync نسل را می‌خواند و پس از پایان موفقِ همان تلاش، با بررسی نشستِ سرور و حذف مشروط همان نسل آن را پاک می‌کند. پایان کار worker قدیمی درخواست تغییر جدیدتر را پاک نمی‌کند. این نشان رسیدِ پذیرش تک‌تک رکوردها توسط سرور نیست؛ اثر انگشت، ACK و تعارض‌های واقعی همچنان در وضعیت همگام‌سازی موجود مدیریت می‌شوند. حل تعارض نیازمند انتخاب کاربر است و رکوردهای وابستهٔ معوق نگه داشته می‌شوند.

دامنه: ورود و بازبینی پیامک، ویرایش، حذف عادی و تکراریِ تأییدشده، بازگردانی حذف، undo و آموزش رسیدِ مستقل، تطبیق اقساط و بازیابی پشتیبان رمزگذاری‌شده. ورودی تکراری، ارسالِ عمداً خاموش، رکورد LOCAL_ONLY و بازگشت تراکنش نشان تازه نمی‌سازند. ارسال‌های عادی تولیدکننده‌ها مستقل‌اند. بررسیِ شروع برنامه روی IO، پس از آزاد شدن قفل پایگاه داده و بدون قفل پروفایل درخواست WorkManager می‌دهد؛ فقط این بررسی در هر فرایند یک بار پذیرفته می‌شود.

برخلاف بازیابی هشدار مرحلهٔ۲۰ که خودکار ارسال نمی‌کرد، این مرحله برای نشانِ commit‌شدهٔ پایگاه داده یک درخواست فوری خودکار دارد. هشدارهای قبلی همچنان با همان سیاست مستقل نگه داشته می‌شوند. خطای عادی بررسی یا زمان‌بندی هشدار عمومی می‌دهد و نشان را پاک نمی‌کند؛ Cancellation و Error پنهان نمی‌شوند. شکست sync یا تغییر نشست نشان را نگه می‌دارد؛ پیگیری دستی و کار دوره‌ای موجود باقی‌اند. سرورِ تنظیم‌نشده در این بررسی پایگاه داده/کلید را باز نمی‌کند. رفتار تغییر سرور و تعارض‌ها از قرارداد قبلی پیروی می‌کند؛ نشان هیچ رکورد را به سرورِ خاص متصل نمی‌کند.

جدول عملیاتی مانند جدول‌های موجود SyncStateStore خارج از entityهای مالی Room است؛ schema10 عوض نمی‌شود. allowlist پشتیبان دستی، CSV و payload مالی آن را نمی‌فرستند؛ پشتیبان سیستم کل پایگاه داده را حذف می‌کند. نوشتن مستقیم DAO/SQL یا تولیدکنندهٔ خارج از این قرارداد، دادهٔ قدیمیِ فاقد نشان، و حذف داده/نصب دوباره پوشش داده نمی‌شوند. نشان باید همراه تغییر مالی commit شود؛ پاک‌سازی آن تضمین ارسال همهٔ رکوردها نیست. آزمون reopen و لغو callback شبیه‌سازی مرز فرایند هستند و جای آزمون kill واقعی روی دستگاه را نمی‌گیرند.

منابع قرارداد اتمی: [SQLite atomic commit](https://www.sqlite.org/atomiccommit.html) و [SQLite transactions](https://www.sqlite.org/lang_transaction.html). شواهد اجرا و محدودیت native پس از ساخت در همین سند و فایل ادامهٔ کار درج می‌شوند.


## شواهد نهایی

اجرای اول head36511cb/run37211339164 در یک assertion آموزش شکست خورد: نمونهٔ مصنوعی نام فروشگاه/طرف مقابل نداشت و طبق قرارداد قاعده‌ای ساخته نمی‌شد. ۴۲۱ از۴۲۲ host موفق بودند. fixture host و معادل native با فروشگاه مصنوعی تکمیل و assertion به دقیقاً یک قاعدهٔ MERCHANT/confirmation1 تبدیل شد؛ production تغییر نکرد. digest/CRC و XML اولیه حفظ شدند. آمار زیر فقط اجرای نهایی است و با تلاش اول جمع نشده است.

ساخت `ad85bf5946a61f3761a5a1cdee8ba165b76151b6` و tree `68baa4762ee9eb3bcf2c5e974f00ede1568dee7e` روی self-hosted Linux/x64؛ [اجرای GitHub](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37212017584)، job `111464953464`. ۴۲۲ آزمون برنامه در۶۶ کلاس، ۴۸ سرور، ۹ ابزار CI و۶۸ رابط در۱۰ کلاس با failure/error/skip صفر موفق‌اند. ۹ آزمون CI محلی و runner جمع نمی‌شوند؛ آمار host، رابط و native نیز مستقل‌اند. هر۲۰ روش Journal و۹ Recovery با نام source و XML واقعی تطبیق یافت. آزمون reopen، rollback، خطای write با SQLite trigger، نسل قدیم/جدید، مستقل‌ماندن producers، لغو پس از commit، receipt consumption و incomplete profile روی Room/SQLite واقعی host اجرا شدند. این شواهد اجرای SQLCipher روی Android و kill واقعی فرایند را اثبات نمی‌کنند.

debug/release Kotlin، KSP/Room، lintRelease، schema10 بدون تغییر و هر دو APK موفق‌اند. شناسهٔ com.personal.financemanager.experimental، نسخهٔ2.6.0-test/code27، min26/target36/compile37 و امضا برابر مرحلهٔ۲۱ است. APK `30239522` بایت با SHA256 `ca9f65e7cd299727a0f6584e325bea27170880517cbe1ac1f0e9f0c9c1f70695`؛ instrumentation `572466` بایت با SHA256 `8ce56f2f43b9d2f4b3365a8d8c1de6f1de458aa30a07d70ddb6751be3190b911`. هویت ساخت، digest GitHub، CRC و checksum همهٔ اعضا و APK signature بررسی شده‌اند؛ نصب/ارتقا هنوز پذیرفته نشده است.

کل workflow فقط در gate اجباری «Install emulator packages (required native gate)» با KVM permission_denied/errno13 متوقف شد. ۱۳۵ native در۱۵ کلاس و۲۰ معادل جدید در instrumentation DEX یافت شدند، صفر اجرا؛ deviceAcceptance=False. gate و مجوز runner تغییر نکرده است. APK آزمایشی پیش از آن gate طبق سیاست موجود تهیه می‌شود و خروجی release عمومی منتشر نشده است.

۵۰ PNG تازه؛ 47 تصویر با مرحلهٔ۲۱ بایت‌به‌بایت برابر و 3 تصویر متفاوت مستقیم مشاهده شد. source UI در این مرحله تغییر نکرد؛ این شواهد component/semantics هستند، نه TalkBack/navigation دستگاه. شش benchmark۲۰هزاررکورد مصنوعی تازه فقط الگوریتم host را می‌سنجند؛ عملکرد SQLCipher/import/UI واقعی هنوز نیازمند دستگاه است.

پس از build فقط این سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تکمیل می‌شوند؛ سایر۳۹۸ فایل از۴۰۱ با source آزموده‌شده برابرند. head/tree/ref نهایی در git-push-verification.json و CURRENT کنار APK ثبت می‌شوند. بسته با اعمال واقعی patch روی کپی مبنای مرحلهٔ۲۱، همهٔ bytes/modes و checksum/CRC کنترل می‌شود. main، merge، release/deploy و runner admin تغییر نکرده‌اند. raw SMS/XML خصوصی وارد Git/CI/fixture/بسته نشده است.


## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase22`؛ خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase22-2026-10-04`. مبنای مرحلهٔ۲۱ head79e32fc/۳۹۵فایل با GitHub تازه تطبیق یافت. مرحلهٔ۲۲ ۴۰۱فایل و۱۶ مسیر تغییر دارد. build و head نهایی به دلیل سه سند متفاوت‌اند؛ CURRENT و git-push-verification.json مرجع‌اند. فایل‌های پایین/قبل تاریخی‌اند؛ نتایج این بخش مقدم‌اند.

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


- مرحله۱۶: نتیجهٔ Operation فوری، monitor مشترک process، جلوگیری از نتیجهٔ قدیمی و پوشش scheduling callbackهای ingestion/context.


- مرحله۱۷: transaction کامل ingestion/context/unknown پیش ازdispatch، suppression واقعی درbatch،monitor مستقلperiodic وretry فوری+دوره‌ای بدون پنهان‌کردن failure دیگری.


- مرحله۱۸: retryAdmission اتمی و مشترک،monitor.retryIfNeeded اتمی،حفظreconciliation اقساط پس ازخطایscheduling و gate الزامtestهایtimeoutدار.


- مرحله۱۹: موعد برای مشاهدهٔ enqueue بدون terminal، حفظ Operation اصلی، retry فقط صریح، جلوگیری از اثر پاسخ دیرهنگام، اصلاح متن عدم تأیید و۲۰ آزمون جدید میزبان/رابط.


- مرحله۲۰: checkpoint هشدارهای مستقل فوری/دوره‌ای خارجbackup،بازیابیsafeبدونbusy قدیمی،حفظwarningتاACK تازه،جلوگیری ازstalerestore وeventنامرتب،هشدارIO و۲۷contractمیزبان/رابط جدید.


- مرحلهٔ۲۱: مالک صریح تراکنش بیرونی، صف مستقل scheduling فقط پس از commit، حذف صف پس از rollback، rollback-only برای nested failure caught، probe عمومی بدون restricted API برای raw outer روی dispatcher دیگر، حفاظت receipt/profile standalone و ۲۲ contract تازهٔ host + ۲۲ معادل native.
- مرحلهٔ۲۲: نشان نسلِ scheduling در همان commit مالی؛ بازیابیِ یک‌بارهٔ شروع فرایند فقط برای HTTPS تنظیم‌شده روی IO؛ مصرف نشان پس از تلاش sync موفق فقط با نشست و نسلِ فعلی؛۲۹ آزمون host و۲۰ معادل native تازه. مسیرِ kill واقعی و ارسال دو دستگاه هنوز اجرا نشده است.

مسیرهای اصلی: data/SyncDispatchJournal.kt جدول عملیاتی یک‌ردیفی و mark/compare-delete داخل Room transaction؛ data/FinancialTransactionBoundary.kt mark پیش از owner.defer؛ TransactionRepository.kt intent داخل ingestion/edit/delete/DBundo و intent مستقل قبل consume receipt برای editundo/learning؛ LearningRuleRepository.reconcileInstallments mark همراه DB mutation و enqueue بعد profile lock؛ FinanceDataPortability.restoreEncryptedBackup mark همراه restore/invalidate؛ sync/SyncDispatchRecovery.kt CAS یک‌بار در هر فرایند؛ SyncScheduler.recoverCommittedRequests روی IO بدون DB/key برای تنظیم‌نشده؛ FinanceManagerApp شروع بررسی؛ SyncWorker capture قبل sync و complete مشروط نسل/نشست بعد آن. تغییر DB schema/entity ندارد؛ جدول raw عملیاتی مانند SyncStateStore است. backup/CSV/payload allowlist آن را بیرون نگه می‌دارند.

قرارداد نشان صرفاً دوام «قصد scheduling» است؛ outbox مالی per-row، ACK همهٔ رکوردها یا تحویل تضمین‌شده نیست. UUID حاوی هیچ شناسهٔ مالی/پروفایل/کلید نیست. شکست یا cancellation sync نشان را پاک نمی‌کند؛ نسل جدید نمی‌تواند به‌وسیلهٔ worker قدیمی مصرف شود. تلاش موفق با unresolved conflicts/deferred rows می‌تواند نشان را مصرف کند؛ این رکوردها همچنان در fingerprint/ACK/conflictهای sync نگه داشته می‌شوند و انتخاب کاربر لازم است. بررسیِ startup در یک فرایند loop نمی‌زند؛ شکست عادی هشدار عمومی دارد و manual/periodic/restart بعدی باقی‌اند. producerهای عادی با همان APPEND_OR_REPLACE مستقل و periodic6h/UPDATE باقی می‌مانند. نسل جدید نشان را جایگزین می‌کند، نه درخواستِ عادی producer را. سیستم حذف داده/نصب مجدد را تحمل نمی‌کند؛ fsync سخت‌افزاری اضافه یا اثبات نشده است.

مالک صریح outer transaction مرحلهٔ۲۱، caught nested rollback-only، رد unmanaged Room outer حتی پس از تغییر dispatcher، guard رسید مستقل و profileLock→Room باقی‌اند. raw Room nesting در owner، direct DAO/SQL خارج این producerها، detached caller و retry sync داخل caller transaction پشتیبانی نمی‌شوند. undoEdit/learn/confirmSuggestion مستقل‌اند؛ برای ترکیب جدید باید RAM rollback و قفل‌ها طراحی/آزموده شوند، guard حذف نشود. marker startup رکورد قدیمیِ فاقد نشان را کشف نمی‌کند. مرز postcommit→dispatch برای producerهای این مرحله نشان durable دارد، ولی آزمون واقعی kill، برنامه بسته/سرور خاموش و WorkManager persistence روی Android هنوز باز است.

باقی‌مانده‌ها: (۱) اجرای همهٔ۱۳۵ native/۱۵کلاس با SQLCipher، migration/concurrency/reopen/rollback؛ (۲) نصب/ارتقا، notification، coldstart و kill واقعی در بازهٔ commit→enqueue و sync→clear، غیرفعال‌بودن سرور، تغییر پروفایل هم‌زمان با recovery/worker و WorkManager واقعی؛ (۳) TalkBack/navigation و حذف/undo پس از restart؛ (۴) staging دو کلاینت با حفظ هر دو نسخهٔ conflict/انتخاب کاربر، timeout/شبکه/مهاجرت و release acceptance هماهنگ؛ (۵) در صورت نیاز محصول، پوشش producerهای مالی دیگر/direct DAO و ترکیب receipt/profile، با طراحی صریح؛ (۶) synchronous blocking submit/listener و هشدارcheckpoint پیش از تکمیل IO. مورد۶ با deadline۶۰ثانیهٔ موجود پس از submit حل نشده است. marker مالی با checkpoint۴بایتی noBackup دو قرارداد جدا دارد؛ checkpoint فقط پس از IO پایدار است. همهٔ این موارد pass دستگاه محسوب نشوند.

خطاهای شناخته‌شده: KVMerrno13 مانع native است، runner permission دستکاری نشود. آزمون fatal identity مرحلهٔ۲۱ با Error دارای field اختصاصی اصلاح شده و این الگو در آزمون تازه حفظ شد؛ coroutine recovery ممکن است Error بدون field را کپی کند. fixture آموزش و XML اجرای اول این مرحله جدا نگه داشته شدند؛ آمار تلاش‌ها جمع نمی‌شود. دانلود اول ZIP آزمایشی با SocketTimeout قطع شد و بررسی محلی پیش از اتمام آن معتبر نبود؛ فایل ناقص فقط در خروجی محلی نگه داشته شد، وارد بسته نشد. پس از دریافت دوباره، exit0 و digest GitHub/CRC/checksum همهٔ اعضا تأیید شد. FetchArtifact timeoutخواندن۶۰ثانیه دارد، target موجود را overwrite نمی‌کند و URL امضاشده را چاپ نمی‌کند. ابزارهای verify پس از exit0 دانلود اجرا شوند. تاریخچهٔ اجرا در workflow-log-summary.json است.

حفاظت‌های قبلی: dedupe/tombstone ملت و merchant receipt guard، preview readonly، unknown review encrypted/purge، transfer principal خارج درآمد/هزینه و fee یک‌بار، installment stable ID/full-profile guard، deletionundo hashed durable lastslot خارجsync/export/backup، editundo RAM/session-only/review-owned-fields و strict revision، conflict هر دو نسخه و userchoice، commit و آزادشدن profile lock پیش از enqueue، manual retry admission مشترک، channel isolation، deadline و latefuture guard. ظاهر RTL/light/dark/font2/320dp/min48dp و screen-reader custom actions طبق شواهد قبلی است، پذیرش TalkBack واقعی نیست.

snapshotها .git ندارند؛ GitHub plugin با parent زنده/nonforce/ref readback و همهٔ blob/mode استفاده شود. UTF8/CRLF/schema بدون newline فایل‌های دست‌نخورده حفظ شوند. Python review.venv، Java17 و APKtoolsphase4 موجودند؛ Androidbuild فقط GitHubself-hostedlinux/x64. prepare-tools.py و prepare-phase22-tests.py پس از اصلاح helper/source دوباره اجرا نشوند. privateSMS/XML هرگز commit/CI/delivery نشود؛ trainaccuracy بدون labels ادعا نشود. PR45 draft/main/merge/release/deploy محفوظ‌اند. آدرس download امضاشدهٔ artifact در گزارش/خروجی ذخیره نشود.
