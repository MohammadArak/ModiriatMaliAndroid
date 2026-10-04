# مرحلهٔ۲۴ — بازگردانی امن بودجه

وضعیت: در حال آزمون روی self-hosted؛ نتیجهٔ ساخت این مرحله هنوز تأیید نشده است.

دامنه: ساخت/ویرایش بودجه، روشن/خاموش‌کردن هشدار، حذف و بازگردانی همان تغییر. BudgetUndoReceipt در حافظه و به همان FinanceDatabase متصل است؛ before واقعی در transaction و after واقعی پس از mutation گرفته می‌شوند و رسید فقط پس از commit بیرونی به caller می‌رسد. API رسید و مصرف رسید، caller transaction خام/owned را پیش از mutation رد می‌کنند. عملیات معمولی budget همچنان transactionپذیرند. بازگردانی فقط با current == after، Mutex مشترک خود رسید و consumed=false انجام می‌شود؛ مصرف پس از commit موفق است. شکست نوشتن marker، داده و نشان را rollback می‌کند و رسید قابل retry می‌ماند. timestamp محلی از revision قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. API قدیمی restore(snapshot) حذف شده؛ ساخت نیز با همین undo به tombstone نسخهٔ جاری تبدیل می‌شود، نه حذف معمولیِ یک snapshot قدیمی. بازگردانیِ احیای بودجه، deletedAt قبلی را نگه می‌دارد.

خواندن و merge سرور بودجه اکنون یک transaction هستند؛ merge نشان محلی نمی‌سازد/مصرف نمی‌کند. echo برابر، undo را باطل نمی‌کند؛ هر تغییر واقعی یا revision جدیدتر محلی/سرور باعث رد می‌شود. دادهٔ کاربر، schema10، sync payload، backup و اقلام مالی جدید نداریم. receipt دادهٔ RAM است؛ بعد از restart/reopen معتبر نیست و دوام undo بودجه ادعا نشده. raw DAO و rollbackهای caller بیرون قرارداد رسید هستند.

ViewModel و صفحهٔ گزارش‌ها رسید واقعی را ردوبدل می‌کنند؛ ویرایش/فعال‌کردن/حذفِ snapshot قدیمی رد می‌شود. رد عملیات، پیام موفقیت/بازگردانی نمی‌سازد؛ رد undo پیام «بودجه تغییر کرده؛ بازگردانی انجام نشد.» دارد. scheduling فقط برای mutation/undo موفق پس از برگشت repository است. sync warning/monitorهای قبلی باقی‌اند.

۲۴ آزمون host واقعی Room، ۲۴ معادل encrypted native تعریف شده‌اند؛ چهار آزمون component روی صفحهٔ واقعی گزارش‌ها برای receipt/callback، رد حذف، رد undo و بازگردانیِ ساخت اضافه شده‌اند. شمارش و نتیجه باید از XML و APK واقعی پس از workflow خوانده شوند؛ کامپایل native جای اجرا نیست.

دارایی و هدف/حرکت هدف هنوز snapshot restore قبلی دارند و مرحلهٔ بعدند. پوشش سایر producers، device SQLCipher/kill/WorkManager، navigation/TalkBack، دو کلاینت staging و release acceptance باقی‌اند. main/PRdraft/merge/release/deploy/runner permissions تغییر نکند. Android build فقط self-hosted Linux/x64؛ corpus خصوصی پیامک هرگز Git/CI/fixture/delivery نشود.


---
# مرحلهٔ۲۳ — نشان ارسال برای بودجه، دارایی و هدف مالی

وضعیت: ساخت و آزمون‌های host موفق‌اند؛ native صرفاً کامپایل شده و به دلیل مجوز KVM اجرا نشده است. APK آزمایشی و PR45 باز/draft است.

مرحلهٔ۲۲ نشان scheduling intent را در همان پایگاه دادهٔ رمزگذاری‌شدهٔ تغییر مالی ذخیره کرد، ولی ذخیرهٔ بودجه، دارایی/بدهی و هدف/حرکت هدف هنوز فاقد این نشان بود؛ درخواست ارسال آن‌ها در FinanceViewModel پس از بازگشت repository انجام می‌شد. این مرحله نشان را همراه mutation همان سه repository در Room transaction ثبت می‌کند. توقف پس از commit و پیش از درخواست UI، پس از شروع بعدی با HTTPS تنظیم‌شده با همان recovery یک‌بارهٔ مرحلهٔ۲۲ پیگیری می‌شود؛ عملیات مالی تکرار نمی‌شود.

بودجه: set، enable/disable، delete و restore. دارایی/بدهی/مطالبه: save/edit، delete و restore. هدف: save/edit، status، restore snapshot، delete/restore همراه حرکت‌های وابسته، add/delete/restore movement همراه وضعیت مشتق‌شدهٔ هدف. خواندن و نوشتنِ محلی بودجه و دارایی اکنون در یک transaction هستند؛ هدف قبلاً transaction داشت و فقط نشان به آن افزوده شد. دو DAO هدف/حرکت تعداد سطرهای به‌روزشده در حذف هدف را برمی‌گردانند تا حذف فاقد اثر نشان نسازد؛ SQL و schema تغییر ندارند. constructor داخلی با FinanceDatabase برای آزمونِ پایگاه دادهٔ اختصاصی اضافه شد؛ constructor عمومی Context برقرار است.

ورودی نامعتبر، رکوردِ موردنیازِ ناموجود، عملیاتی که خود قرارداد قبلی رد می‌کرد، و حذف بدون سطرِ تغییرکرده، نشان تازه نمی‌سازند. BudgetRepository.upsertFromServer و مسیر merge سرورِ SyncV2Rows از قرارداد نشانِ تغییر محلی خارج‌اند؛ merge نه نشان تازه می‌سازد و نه نشان محلی قبلی را پاک می‌کند. نوشتن مستقیم DAO/SQL برای کاربر همچنان خارج این پوشش است. تکرارِ معتبر یک عملیات که طبق رفتار قبلی updatedAt/سطر را می‌نویسد، تغییر محلی محسوب می‌شود؛ این مرحله تشخیصِ no-op همهٔ عملیات را اضافه نمی‌کند.

enqueue در ViewModel، policy فوری APPEND_OR_REPLACE و دوره‌ای۶ساعت/UPDATE و monitorها تغییر نکرده‌اند. repositoryها در این مرحله enqueue تازه‌ای ندارند؛ marker درون transaction و enqueue موجودِ UI بعد از آن باقی است. callerای که خود عملیات scheduling را درون transaction اجرا کند به‌وسیلهٔ این تغییر خودکار به بعدِ commit منتقل نمی‌شود؛ برای ترکیب‌ها از قرارداد صریح قبلی و درخواست پس از commit استفاده شود. rollback بیرونی همهٔ mutationها و نشان را برمی‌گرداند؛ شکست نوشتن نشان اجازهٔ commit مالیِ آن عملیات را نمی‌دهد. پایان worker قدیمی نسل جدید را مصرف نمی‌کند.

این نشان یک UUID عملیاتی و فاقد دادهٔ مالی/پیامک/نشست/کلید است؛ per-row outbox یا ACK همهٔ رکوردها نیست. خارج financial backup/CSV/sync payload و خارج entityهای Room است؛ schema10 بدون تغییر است. marker قدیمیِ فاقد داده یا دادهٔ legacy بدون marker به‌طور خودکار کشف نمی‌شود. مدیریت conflict با حفظ هر دو نسخه و انتخاب کاربر پابرجاست. ظاهر، قواعد تشخیص پیامک، UI navigation و release acceptance در این مرحله تغییر نمی‌کنند.

شواهد آزمون و شناسه‌های واقعی ساخت در ادامه ثبت شده‌اند. آزمون host reopen/rollback و recovery callback، آزمون واقعی kill روی Android یا SQLCipher دستگاه نیست.


## شواهد نهایی

ساخت `4eda06393249ba799224af25a6d0adef42728a64` و tree `54f22473a4a110192919980141229c9cbebe19be`؛ [اجرای self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37214807780)، job `111473047339`. ۴۴۴ host در۶۷کلاس،۴۸سرور،۹ابزارCI و۶۸رابط در۱۰کلاس با failure/error/skip صفر موفق‌اند. ۲۲ روش جدید با XML واقعی/نام source تطبیق یافت؛۲۲native معادل body یکسان دارند. ۹CIمحلی و runner یک شمارش‌اند، با هم جمع نشوند. آزمون‌های host شامل reopen بدون UIenqueue، rollback ترکیبی سه نوع producer، SQLite triggerِ شکست intent، حفظ goal/child/status، reject missing/invalid/deleted و merge سرور بدون marker هستند. شبیه‌سازی recovery و reopen جای اجرای واقعی SQLCipher Android/kill نیست.

Kotlin debug/release، KSP/Room، lintRelease، schema10 بدون تغییر و هر دو APK موفق‌اند. package مستقل com.personal.financemanager.experimental، نسخه2.6.0-test/code27، min26/target36/compile37 و امضای برابر مرحله۲۲ است. APK `30239522`بایت با SHA256 `17224ed3e9e6cceb3f762edd328eefdf62ff2123fd553abcb27adab094b2f437`؛ instrumentation `600418`بایت با SHA256 `9b3a2871b8d44ad33de04ac1b4f2ba9940f66c524421b4c880089ce10251541f`. BUILD_ID، GitHub digest، CRC/checksum تمام artifact members و signature/هویت APK بررسی شدند. DEX واقعی APK با مرحله۲۲ تفاوت دارد و invoke نوشتن marker در هر۱۵ coroutine محلیِ تعیین‌شده با dexdump تأیید شد؛ صرفاً به BUILD_ID یا حضور classname اکتفا نشده. نصب/ارتقا هنوز پذیرفته نشده.

کل workflow فقط در gate اجباری KVM با permission_denied/errno13 شکست خورد. ۱۵۷native در۱۶کلاس در instrumentation DEX تأیید شدند؛ صفر اجرا و deviceAcceptance=False. مجوز runner یا gate تغییر نکرد. APK آزمایشی قبل gate طبق سیاست موجود تولید شد؛ release عمومی منتشر نشد.

۵۰PNG تازه؛47 با مرحله۲۲ byte-identical و3 متفاوت مستقیم مشاهده شد. source UI/FinanceViewModel تغییر نکرد؛ شواهد component/semantics هستند و پذیرش navigation/TalkBack نیستند. شش benchmark۲۰هزاررکورد مصنوعی صرفاً الگوریتم host را می‌سنجند.

پس از build فقط همین سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تکمیل شدند؛ سایر۴۰۱فایل از۴۰۴ با source آزموده‌شده برابرند. head/tree/ref نهایی در git-push-verification.json و CURRENT کنار APK درج می‌شود. بسته با اعمال واقعی patch روی کپی مرحله۲۲، همهٔ bytes/modes و CRC/checksum تأیید می‌شود. rawSMS/XML خصوصی وارد Git/CI/fixture/بسته نشده؛ main/merge/release/deploy/runneradmin ثابت‌اند.


## ادامهٔ کار با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase23`؛ خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase23-2026-10-04`. مبنای مرحله۲۲ head7b8da46/۴۰۱فایل باGitHubتازه تطبیق یافت؛ مرحله۲۳ ۴۰۴فایل و۱۱مسیر تغییر دارد. head نهایی با commit ساخت فقط در۳سند فرق دارد؛ CURRENT و git-push-verification.json مرجع‌اند. buildmanifest/remote tree و validation-status.json شواهد‌اند.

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
- مرحله۲۳: marker همراه commit بودجه/دارایی/هدف و حرکت هدف، read-modify-write اتمی بودجه و دارایی، شمارش سطرهای حذف هدف، جداکردن merge سرور و۲۲host/۲۲native جدید.

مسیرها: BudgetRepository،WealthRepository وFinancialGoalRepository constructor داخلی FinanceDatabase برای DB آزمایشی اختصاصی دارند؛ عمومی Context محفوظ است. همهٔ writeهای محلی تعیین‌شده Room.withTransaction دارند و recordSyncDispatchIntent داخل آن است. FinancialGoalDao.markDeleted وGoalMovementDao.markGoalMovementsDeleted اکنون Int affected-rowcount می‌دهند؛ query/schema دست‌نخورده است. deleteGoal فقط با اثر حداقل یک UPDATE نشان می‌نویسد. status/حرکت‌های هدف و child tombstone/restore همان transaction هستند. BudgetRepository.upsertFromServer marker ندارد؛ SyncV2Rows همچنان merge را از DAO انجام می‌دهد. FinanceViewModel و enqueueها هیچ تغییر ندارند؛ repository این مرحله enqueue جدید اضافه نمی‌کند. marker خودش outer callback را defer نمی‌کند؛ برای scheduling ترکیبی، commit boundary صریح مرحله۲۱ و call پس از commit لازم است.

قرارداد مرحله۲۲ باقی است: یک slot فقط UUID عملیاتی در همان encryptedDB، mark داخل financialcommit، startup فقط HTTPS تنظیم‌شده رویIO/یک‌بارprocess/noDBforunconfigured؛ worker فقط پس از تلاش sync موفق و نشست یکسان نسل captured را compare-delete می‌کند. نسل جدید از worker قدیمی محفوظ است. marker نه ACKهمهٔرکوردهاست نه per-rowoutbox؛ conflicts/deferred هنوز fingerprint/ACK واقعی و انتخاب کاربر دارند. backup/CSV/payload allowlist و systembackup exclusion برقرار، schema10/entity بدون تغییر. direct DAO/SQL و producer خارج دامنه فاقد تضمین marker هستند. تکرار معتبر با write قبلی همچنان marker می‌سازد؛ تشخیص no-op همهٔ APIها افزوده نشده است. بعد از خطا نشان پاک نشود و مالی replay نشود.

باقی‌مانده: (۱) اجرای۱۵۷native/۱۶کلاس با SQLCipher، migration/rollback/reopen/concurrency؛ (۲) install/upgrade، WorkManager/notification واقعی، kill در commit→enqueue وsync→clear، سرور خاموش/تنظیم‌نشده و profilechange هنگام recovery؛ (۳) navigation/TalkBack و deletionundo پس ازrestart؛ (۴) stagingدوکلاینت با هر دو نسخهٔ conflict و انتخاب کاربر، شبکه/timeout و releaseacceptance هماهنگ؛ (۵) marker برای APIهای دیگر LearningRuleRepository/rule replace/ویرایش دستی اقساط و تغییرات synced suggestion که هنوز قرارداد کامل ندارند، فقط در صورت دامنهٔ محصول و بدون markکردن merge یا LOCAL_ONLY؛ (۶) RAMrollback/lockorder برای ترکیب receipt/profile و rawRoomnesting، marker برای legacyPENDING بدون intent؛ (۷) blocking synchronous submit/listener و checkpoint هشدار پیش ازIO. دستگاه unavailable را pass اعلام نکنید. ADMIN/runnerpermission تغییر ندهید؛ KVMerrno13 مانع موجود است.

برای مرحلهٔ بعد، بررسی undo قدیمیِ بودجه، دارایی و هدف/حرکت هدف اولویت دارد: restoreهای snapshot در این repositoryها گارد تطبیق revision/receipt مشابه TransactionRepository ندارند و می‌توانند snapshot قدیمی را روی وضعیت جدید بنویسند. در این مرحله رفتار restore تغییر نکرده و فقط atomic marker افزوده شده است؛ از marker، حفاظتِ stale undo نتیجه نگیرید. راه درست باید با نسخهٔ جاری، تغییرهای متعلق به کاربر، تغییر سرور، مصرف یک‌بارهٔ رسید و rollback سنجیده شود؛ حذف/undo خودکار بدون تطبیق داده انجام نشود.

حفاظت‌های قبلی: dedupe/tombstone ملت و merchantreceiptguard،previewreadonly،unknownreviewencrypted/purge،transfer principal خارجexpense/income وfeeیک‌بار،installmentstableID/fullpullguard،deletionundohashed durablelastslot خارجsync/export/backup،editundoRAM/revision/ownedfields،conflict هر دو نسخه/userchoice،outerowner وcaughtnestedrollback-only،ردunmanagedcaller حتیdispatcherchanged،receipt/profileguard وprofileLock→Room،manualretry admission مشترک/channel isolation/deadline/latefutureguard،checkpoint۴بایت noBackup با durability فقط پس ازIO. UI RTL/lightdark/font2/320/min48dp وcustomscreenreaderactions component evidence دارند؛ TalkBack واقعی هنوز ندارد.

خطاها/ابزارها: snapshotها .git ندارند؛ GitHubplugin باparentزنده/nonforce/refreadback وتمامblobmode استفاده شود. UTF8/CRLF/schema بدونnewline فایل‌های دست‌نخورده حفظ شوند. Pythonreview.venv،Java17 وAPKtoolsphase4 موجود؛Androidbuild فقطself-hostedlinux/x64. prepare-tools/implement-phase23/prepare-phase23-tests دوباره روی سورس اصلاح‌شده اجرا نشوند. FetchArtifact timeoutخواندن۶۰ثانیه/عدمoverwrite/بدونچاپsignedURL دارد؛ verify فقط پس از download exit0 وdigest GitHub. timeoutدانلود یاKVM مشکل محیط‌اند، productfailure محسوب نشوند. خطایfixture آموزشِ مرحله۲۲ وErroridentityمرحله۲۱ در گزارش‌های تاریخی‌اند؛ آمار آن تلاش‌ها به این مرحله جمع نشود. این مرحله build تازه درworkflow-log-summary.json ثبت شده. privateSMS/XML/corpus هرگزGit/CI/delivery نشود؛accuracy بدونlabels ادعا نشود. PR45draft/main/merge/release/deploy بدونتغییر.
