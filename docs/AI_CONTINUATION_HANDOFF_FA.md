# مرحلهٔ۲۵ — بازگردانی امن دارایی، بدهی و طلب

وضعیت: در حال آزمون روی self-hosted؛ نتیجهٔ این ساخت هنوز تأیید نشده است.

دامنهٔ این مرحله WealthRepository و مسیر واقعی دارایی در رابط است. saveWithUndo با expected snapshot کامل و deleteWithUndo در transaction، before واقعی و after واقعی می‌گیرند؛ رسید فقط پس از commit بیرونی به caller برمی‌گردد. snapshot ناموجود/حذف‌شده یا تغییرکرده نمی‌تواند در مسیر UI مورد جدید بسازد یا حذف قدیمی را برگرداند. old restore(snapshot) حذف شده است. ساخت نیز با receipt به tombstone همان revision تبدیل می‌شود و حذف معمولیِ snapshot صفحه نیست.

WealthUndoReceipt در حافظه، دارای before/after immutable، متصل به همان DB و دارای Mutex/consumed است. undo فقط current==after را قبول می‌کند و fields متعلق به تغییر (kind/title/category/amount/note/includeInNetWorth/deletedAt) را بازمی‌گرداند؛ id/createdAt جاری حفظ می‌شوند و updatedAt تازه افزایشی است. مصرف رسید فقط پس از commit موفق است؛ marker failure داده و نشان را rollback می‌کند و receipt قابل retry باقی می‌ماند. caller outer خام/owned حتی با dispatcher متفاوت پیش از اثر رد می‌شود. revision محلی از قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. حذف تکراریِ tombstone اکنون بدون اثر/نشان تازه رد می‌شود. plain save/delete هنوز برای ترکیب Room باقی‌اند؛ plain save خارج قرارداد expected UI است.

FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi رسید واقعی و callback Boolean undo را ردوبدل می‌کنند. رد حذف، پیام موفقیت/undo نمی‌دهد؛ رد undo پیام تغییر نسخه دارد. رد ذخیره فرم را باز نگه می‌دارد و خطا داخل WealthEditorSheet دیده می‌شود. scheduling فقط برای mutation/undo موفق بعد از بازگشت repository است. receipt در RAM است و پس از restart یا DB instance تازه معتبر نیست؛ پایداری undo دارایی ادعا نشده. schema10/entity/payload/backup تغییر نمی‌کنند؛ سرور/بودجه/هدف نیز در این مرحله تغییر نمی‌کنند.

۲۴ آزمون host واقعی Room و ۲۴ معادل encrypted native، و۴ آزمون component صفحهٔ واقعی دارایی تعریف شده‌اند. شمارش و نتیجهٔ نهایی از XML و APK واقعی پس از workflow ثبت می‌شود؛ native کامپایل‌شده را pass اجرا ندانید.

مرحله بعد حفاظت هدف/حرکت هدف با روابط child و derived status است. device SQLCipher/kill/WorkManager/notification، install/upgrade، navigation/TalkBack و staging دوکلاینت باقی‌اند. Android build فقط self-hosted Linux/x64؛ corpus پیامک خصوصی خارج Git/CI/fixture/بسته؛ main/PRdraft/merge/release/deploy/runneradmin بدون تغییر.


---
# مرحلهٔ۲۴ — بازگردانی امن بودجه

وضعیت: host، رابط و ساخت موفق‌اند؛ native صرفاً کامپایل شده و به دلیل مجوز KVM اجرا نشده است. APK آزمایشی و PR45 باز/draft است.

دامنه: ساخت/ویرایش بودجه، روشن/خاموش‌کردن هشدار، حذف و بازگردانی همان تغییر. BudgetUndoReceipt در حافظه و به همان FinanceDatabase متصل است؛ before واقعی در transaction و after واقعی پس از mutation گرفته می‌شوند و رسید فقط پس از commit بیرونی به caller می‌رسد. API رسید و مصرف رسید، caller transaction خام/owned را پیش از mutation رد می‌کنند. عملیات معمولی budget همچنان transactionپذیرند. بازگردانی فقط با current == after، Mutex مشترک خود رسید و consumed=false انجام می‌شود؛ مصرف پس از commit موفق است. شکست نوشتن marker، داده و نشان را rollback می‌کند و رسید قابل retry می‌ماند. timestamp محلی از revision قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. API قدیمی restore(snapshot) حذف شده؛ ساخت نیز با همین undo به tombstone نسخهٔ جاری تبدیل می‌شود، نه حذف معمولیِ یک snapshot قدیمی. بازگردانیِ احیای بودجه، deletedAt قبلی را نگه می‌دارد.

خواندن و merge سرور بودجه اکنون یک transaction هستند؛ merge نشان محلی نمی‌سازد/مصرف نمی‌کند. echo برابر، undo را باطل نمی‌کند؛ هر تغییر واقعی یا revision جدیدتر محلی/سرور باعث رد می‌شود. دادهٔ کاربر، schema10، sync payload، backup و اقلام مالی جدید نداریم. receipt دادهٔ RAM است؛ بعد از restart/reopen معتبر نیست و دوام undo بودجه ادعا نشده. raw DAO و rollbackهای caller بیرون قرارداد رسید هستند.

ViewModel و صفحهٔ گزارش‌ها رسید واقعی را ردوبدل می‌کنند؛ ویرایش/فعال‌کردن/حذفِ snapshot قدیمی رد می‌شود. رد عملیات، پیام موفقیت/بازگردانی نمی‌سازد؛ رد undo پیام «بودجه تغییر کرده؛ بازگردانی انجام نشد.» دارد. scheduling فقط برای mutation/undo موفق پس از برگشت repository است. sync warning/monitorهای قبلی باقی‌اند.

۲۴ آزمون host واقعی Room، ۲۴ معادل encrypted native تعریف شده‌اند؛ چهار آزمون component روی صفحهٔ واقعی گزارش‌ها برای receipt/callback، رد حذف، رد undo و بازگردانیِ ساخت اضافه شده‌اند. شمارش و نتیجه باید از XML و APK واقعی پس از workflow خوانده شوند؛ کامپایل native جای اجرا نیست.

دارایی و هدف/حرکت هدف هنوز snapshot restore قبلی دارند و مرحلهٔ بعدند. پوشش سایر producers، device SQLCipher/kill/WorkManager، navigation/TalkBack، دو کلاینت staging و release acceptance باقی‌اند. main/PRdraft/merge/release/deploy/runner permissions تغییر نکند. Android build فقط self-hosted Linux/x64؛ corpus خصوصی پیامک هرگز Git/CI/fixture/delivery نشود.


## شواهد نهایی

ساخت 27b298c624d5080d7257af3e89fcc10da455911a، tree d503fdcaf95eed3cdf0c0174617779bc60f04969؛ [اجرای self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37218320731)، job 111483309344. ۴۶۸ host در۶۸کلاس،۴۸سرور،۹ابزارCI و۷۲رابط در۱۱کلاس با failure/error/skip صفر موفق‌اند. ۲۴ روش جدید واقعی Room به XML تطبیق یافت؛ ۲۴ body native معادل‌اند. ۹CI محلی و runner یک شمارش‌اند. چهار آزمون جدید رابط، صفحهٔ واقعی گزارش‌ها و callback/رسید/رد حذف/رد بازگردانی را می‌سنجند؛ داده مصنوعی و پذیرش کامل دستگاه نیستند.

Kotlin debug/release، lintRelease، KSP/Room و schema10 بدون تغییر، هر دو APK موفق. package مستقل com.personal.financemanager.experimental، version2.6.0-test/code27، min26/target36/compile37 و امضا برابر مرحله۲۳. APK 30239522بایت/SHA256 6dab0e2ff06c88b3d9526c22b8e74291fc2cb3dc681a8578f8d9f7614ac91781؛ instrumentation 622858بایت/SHA256 88374241b90b52bf78b2173e276d93946d4f881c7af4360f12434cd391dc7dd0. CRC، GitHub digest، همهٔ checksums، BUILD_ID، امضا/package و حضور APIهای رسید در DEX واقعی بررسی شد. نصب/ارتقا پذیرفته نشده.

کل workflow فقط در gate اجباری KVM(permission_denied/errno13) شکست خورد؛ ۱۸۱native در۱۷کلاس در DEX تأیید/صفر اجرا. gate و runner permission تغییر نکردند؛ APK آزمایشی طبق سیاست موجود پیش از gate آماده شد. ۵۱PNG؛ 47 برابر مرحله۲۳ و 4 متفاوت/تازه مستقیم دیده شدند؛ screenshot/semantics جای TalkBack/navigation واقعی نیست. شش benchmark۲۰هزاررکورد صرفاً host مصنوعی‌اند.

پس از build فقط همین سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تغییر می‌کنند؛ دیگر۴۰۶فایل از۴۰۹ با source ساخت برابرند. head/tree/ref نهایی و تمام blob/mode در git-push-verification.json و CURRENT کنار APK، سورس و patch واقعی روی مبنای مرحله۲۳ در بستهٔ ZIP با CRC/checksum ثبت می‌شوند. main/merge/release/deploy ثابت، PR45 draft. corpus SMS واقعی خارج Git/CI/fixture/بسته است.

## ادامهٔ کار با AI دیگر

سورس D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase24؛ خروجی D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase24-2026-10-04. مبنا مرحله۲۳/head e765c46b2d6645d1f7d1be249e52fb26a8e942f7/۴۰۴blob با GitHub تازه تطبیق یافت. مرحله۲۴ ۴۰۹فایل/۱۵مسیر تغییر؛ CURRENT و رسید Git مرجع head نهایی‌اند؛ buildmanifest و validation-status.json شواهد واقعی‌اند.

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
- مرحله۲۴: رسید RAM برای undo بودجه در ساخت/ویرایش/toggle/delete؛ revision محلی افزایشی، رد caller outer، مصرف پس از commit، rollback نشان و callback واقعی صفحهٔ گزارش؛۲۴host/۲۴native/۴component تازه.

مسیرهای جدید: BudgetUndoReceipt.kt با constructor داخلی، db reference، before/after immutable و Mutex/consumed داخلی؛ BudgetRepository.setWithUndo/setEnabledWithUndo/deleteWithUndo/undo؛ API قدیمی restore(snapshot) حذف شد. nextBudgetRevision جلوی same-millisecond/clock backwards/overflow را می‌گیرد. رسید را persist/export/sync نکنید. undo فقط current==after است و metadata جاری را حفظ می‌کند؛ missing row بازسازی نمی‌شود. APIهای رسید standalone هستند و raw/owned outer حتی با dispatcher تغییرکرده پیش از effect رد می‌شود. اصل set/setEnabled/delete هنوز برای ترکیب Room موجودند ولی UI از API رسید استفاده می‌کند. RAM مصرف پس از commit است؛ marker failure رسید را نمی‌سوزاند. هر receipt همزمان فقط یک undo دارد. با DB دیگر/reopen معتبر نیست؛ restart undo اضافه نشده. before واقعی از DB مهم است؛ snapshot صفحه را به جای before واقعی نگذارید. equal-revision server change با full-row match رد می‌شود؛ echo برابر مجاز است. این قرارداد تاریخچهٔ هر نوشتن SQL خارج repository را ثبت نمی‌کند.

FinanceViewModel/FinanceAnalyticsUi/FinanceManagerAppUi قرارداد جدید را استفاده می‌کنند؛ expected و receipt واقعی، callback Boolean undo و پیام changed دارند؛ creation undo دیگر delete معمولی نیست. scheduling پس از repository فقط برای موفقیت است. چهار UI test callback مصنوعی برای component دارند، نه backend یا full navigation. host تست‌ها DB واقعی دارند؛ native معادل SQLCipher فقط کامپایل شده.

مرحله بعد: همین حفاظت برای WealthRepository و FinancialGoalRepository/GoalMovement؛ هنوز restore(snapshot) قدیمی دارند. هدف/child باید before/after کل ارتباطات واقعی داخل transaction و derived status/withdrawal balance داشته باشد؛ stale undo یا snapshot صفحه حق بازنویسی ندارد. تصمیم receipt/RAM/پایداری و raw outer را صریح نگه دارید. native۱۸۱/۱۷، install/upgrade، kill/WorkManager/notifications، profile change/recovery، TalkBack/navigation، undo restart و staging دو کلاینت با conflict و انتخاب کاربر و release acceptance باقی‌اند. پوشش marker برای LearningRule/rule replace/اقساط دستی/synced suggestions، legacy PENDING، ترکیب RAM receipt/profile/lock order، blocking submit/listener و warning checkpoint پیش از IO نیز باقی‌اند؛ جزئیات مرحله۲۳ مرجع تاریخی است.

قراردادهای قبلی حفظ شوند: dedupe ملت/رسید فروشنده/tombstone؛ preview readonly/unknown encrypted purge؛ transfer principal خارج expense/income و fee یک‌بار؛ installment stable ID/full-pull guard؛ transaction delete undo پایدار hashed slot و edit receipt/revision/owned fields؛ conflict هر دو نسخه و انتخاب کاربر؛ outer financial owner/rollback-only/defer enqueue؛ scheduling monitor/retry admission/deadline/late-future guard/checkpoint۴بایت noBackup؛ intent نسل DB/HTTPS startup بدون replay/worker compare-delete پس از sync attempt، نه ACK همهٔ رکوردها. marker per-row outbox نیست؛ schema10/payload/backup خارج marker برقرار.

خطاها/ابزارها: snapshot .git ندارد؛ GitHub plugin با parent زنده/nonforce، ref readback و تمام blob/mode. UTF8/CRLF/schema بی‌newline دست‌نخورده حفظ شود. implement-phase24.py در Windows به خواندن cp1252 برای VM و سپس تعریف‌نشدن helper ui خورد؛ ادامه فقط tail ناتمام با UTF8 اجرا شد؛ اسکریپت‌ها را از اول روی modified source اجرا نکنید. prepare-tools/prepare-native هم یک‌بارند. Android build فقط self-hosted Linux/x64؛ Python review.venv/Java17/APKtools phase4. FetchArtifact۶۰ثانیه read timeout/no overwrite/no URL log؛ verify پس از download exit0/GitHub digest. KVM errno13 محدودیت محیط است؛ native pass اعلام نشود و ADMIN/runner permission تغییر نکند. نه آزمون CI محلی و runner با هم جمع نشوند؛ شمارش قدیمی Phase23 به نتیجهٔ تازه جمع نشود. privateSMS هرگز Git/CI/delivery؛ accuracy بدون label نداریم. main/PRdraft/merge/release/deploy بدون تغییر.
