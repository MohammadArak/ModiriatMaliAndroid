# ادامهٔ کار مرحلهٔ۲۲ — در حال ساخت

بازیابی یک‌بارهٔ درخواست ارسال commit‌شده پس از راه‌اندازی، با نشان عملیاتی در همان پایگاه دادهٔ رمزگذاری‌شده، اضافه شده است. تغییرات فعلاً برای آزمون self-hosted آماده‌اند؛ نتایج و APK پایین متعلق به مرحلهٔ۲۱ هستند و رسیدِ این مرحله نیستند. پس از آزمون تازه، این سربرگ با نتیجهٔ واقعی جایگزین خواهد شد. محدودیت دستگاه، KVM، TalkBack و آزمون دو کلاینت همچنان باز است. پیامک خصوصی هرگز در سورس و artifact قرار نگیرد.

سورس جاری `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase22`؛ خروجی `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase22-2026-10-04`. ابتدا فایل PHASE22_DURABLE_SYNC_DISPATCH_FA.md خوانده شود.

---

# مرحلهٔ ۲۱ — تراکنش بیرونی و ارسال پس از ذخیرهٔ موفق

در API قبلی، خروج از تراکنش داخلی repository ممکن بود هنوز در تراکنش caller باشد. enqueue پیش از commit بیرونی می‌توانست درخواست برای اطلاعاتی بسازد که بعداً rollback می‌شوند.

مسیر جدید عمومی `FinanceDatabase.withFinancialTransaction { ... }` مالک تراکنش بیرونی است. repositoryهای TransactionRepository و nesting همین مسیر، درخواست‌های scheduling را در context همان database نگه می‌دارند؛ پس از بازگشت موفق Room و بیرون از قفل/context، هر درخواست مستقل ارسال می‌شود. coalescing یا تغییر سیاست WorkManager اضافه نشده است. ordinary scheduling exception همچنان نتیجهٔ مالی commit‌شده را تغییر نمی‌دهد؛ cancellation و Error پنهان نمی‌شوند. بعد از commit، توقف process یا cancellation پیش از dispatch ممکن است درخواست را از دست بدهد؛ رکوردهای PENDING جداگانه پایدارند. این hook outbox پایدار نیست.

مثال:
```kotlin
database.withFinancialTransaction {
    repository.ingestSmsDetailed(sender, body, time)
    database.withFinancialTransaction {
        repository.ingestSmsDetailed(otherSender, otherBody, otherTime)
    }
}
```

در هر سطح از همین مالک استفاده شود. raw Room.withTransaction، beginTransaction، DAO مستقیم و raw nesting داخل مالک، قرارداد hook را ندارند. ورود از raw transaction به عملیات حفاظت‌شده روی thread اصلی تراکنش پیش از write رد می‌شود؛ برای dispatcher جابه‌جاشده probe عمومی SELECT 1 روی IO، guard داخلی Room را از طریق API عمومی فعال می‌کند. از API restricted، reflection یا thread-local داخلی Room استفاده نمی‌شود. probe دادهٔ مالی/کاربر نمی‌خواند ولی یک query سبک به شروع مالک مستقل اضافه می‌کند. schema10، SQLCipher configuration و API server تغییر نکرده‌اند.

مالک context یک‌بارمصرف و مخصوص همان FinanceDatabase instance است. owner بسته‌شده یا database متفاوت، پیش از نوشتن رد می‌شود. failure/cancellation/Error مالک nested، حتی اگر caller آن را catch کند، outer را rollback-only می‌کند. صف درخواست‌ها در failure پاک می‌شود؛ lock فقط وضعیت کوچک RAM را می‌گیرد، scheduling بیرون آن است. context در coroutine ساختاریافته به فرزندان منتقل می‌شود؛ caller نباید job/context را از محدودهٔ مالک فراری دهد یا تراکنش raw را با این مسیر مخلوط کند.

ingestion/context enrichment/unknown retry، edit، deletion/reviewed deletion و durable deletion undo این مسیر را دارند. scheduleSync=false، duplicate/unmatched و LOCAL_ONLY درخواست تولید نمی‌کنند. عملیات standalone و callbacks موجود به کار ادامه می‌دهند.

محدودیت عمدی: undoTransactionEdit، learnFromConfirmedEdit و confirmSuggestion، به علت مصرف receipt RAM و یادگیری پس از تأیید، داخل caller transaction رد می‌شوند؛ باید بعد از commit بیرونی اجرا شوند. installment reconciliation نیز پیش از گرفتن profile lock داخل caller transaction رد می‌شود تا ترتیب lock/Room وارونه نشود. این ردشدن پیش از mutation است؛ پشتیبانی rollback رسید RAM یا جابه‌جایی profile lock ادعا نمی‌شود. retrySyncScheduling هم API synchronous و مخصوص بیرون تراکنش است؛ آن را با عملیات ترکیبی استفاده نکنید.

۲۲ آزمون تازهٔ host روی Room/SQLite واقعی Robolectric و ۲۲ معادل native روی database مصنوعی SQLCipher آماده‌اند: commit visibility، independent producers، rollback identity/context/unknown/journal، لغو/fatal، nested failure caught، dispatcher switch، رد raw outer، suppression/dedupe، scheduling failure پس از commit، receipt/profile boundaries، owner بسته‌شده/database دیگر. native gate همهٔ ۱۱۵ روش در ۱۴ کلاس را لازم می‌داند. آزمون‌های host این مرحله طبق شواهد زیر موفق‌اند؛ native صرفاً کامپایل شده و اجرا نشده است.

منابع رفتار Room: [withTransaction](https://developer.android.com/reference/kotlin/androidx/room/RoomDatabase) و [پیاده‌سازی رسمی context/guard](https://android.googlesource.com/platform/frameworks/support/+/d61daf26f130a5a5d64f79737e674fb051ecf580/room/room-runtime/src/androidMain/kotlin/androidx/room/RoomDatabase.android.kt). probe و رفتار dispatcher با dependency واقعی پروژه 2.8.4 باید در آزمون همین build تأیید شود.

ادامه و محدودیت‌های پیشین: checkpoint مرحلهٔ ۲۰ فقط پس از IO تکمیل‌شده پایدار است؛ بستن ناگهانی پیش از IO، blocking synchronous submit/listener، device/KVM، coldstart، installation/upgrade، notifications/WorkManager، TalkBack/navigation و sync دو دستگاه هنوز gateهای جدا هستند. raw SMS/XML خصوصی وارد Git/CI/fixture/تحویل نشود. main، release/deploy و runner permission تغییر نکنند؛ PR45 تا پذیرش واقعی draft بماند.


## شواهد نهایی

اجرای نخست e8c8be6a/run37208358753 در یک assertion آزمون خطای جدی شکست خورد: coroutine stack recovery شیء AssertionError را کپی کرده بود و assertSame بیش از قرارداد موردنظر بود. ۳۹۲ از۳۹۳ host موفق بودند؛ XML/ZIPdigest اولیه نگه داشته شد. آزمون host و معادل native با Error دارای field اختصاصی که قابل‌کپی نیست اصلاح شدند؛ کد production در اصلاح تغییر نکرد. آمار زیر فقط اجرای نهایی است، با اجرای نخست جمع نشده است.

ساخت `4287a9d9c9e9ebf6c29ecf93009e6e4581a25403` و tree `a44650a321ea76540362051f40f73da677b128bc`؛ [اجرای خودمیزبان](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37209023018) روی linux/x64. ۳۹۳ آزمون برنامه در ۶۴ کلاس، ۴۸ سرور، ۹ ابزار CI و ۶۸ رابط در ۱۰ کلاس با failure/error/skip صفر موفق‌اند. هر ۲۲ روش جدید با source و XML واقعی موفق تطبیق یافت؛ dependency واقعی Room2.8.4، رد dispatcher جابه‌جاشده پیش از write، commit visibility و rollback واقعی host تأیید شدند. native SQLCipher جداست و این host evidence معادل اجرای encrypted Android نیست.

debug/release Kotlin، Room/KSP، lintRelease، schema10 بدون تغییر و هر دو APK موفق‌اند. package مستقل com.personal.financemanager.experimental، نسخهٔ 2.6.0-test/code27 و min26/target36/compile37 است. امضای debug با مرحلهٔ۲۰ برابر است. digest GitHub، CRC/checksum تمام artifact members، BUILD_ID، XML و APK identity کنترل شد. SHA256 APK `098c6fca7e9f535d7d0c02952146b37ee4eb509bd37f45d8b6e5d79ba9070b46` و instrumentation `32597a09e776657d3160e0395e7b3a271bc6742cd50735067a8e569923daa0b9` است. نصب/ارتقا هنوز آزموده نشده است.

۵۰ PNG: 47 تصویر با مرحلهٔ۲۰ بایت‌به‌بایت برابر و 3 تصویر تغییرکرده مستقیماً مشاهده شد. source UI در این مرحله تغییر نکرده؛ تصاویر تغییرکرده از fixture مصنوعی زمان‌دارند. این شواهد component/semantics هستند؛ TalkBack و navigation گوشی نیستند. شش benchmark تازهٔ ۲۰هزاررکورد مصنوعی صرفاً الگوریتم host را می‌سنجند؛ عملکرد واقعی SQLCipher/import/UI دستگاه اثبات نشده است.

کل workflow فقط در gate اجباری KVM با permission_denied/errno13 شکست خورد. ۱۱۵ native در ۱۴ کلاس کامپایل و نام همهٔ class/methodها در instrumentation DEX یافت شد؛ صفر اجرا و deviceAcceptance=False. ۲۲ native جدید فایل database خصوصی synthetic دارند؛ production DB/corpus استفاده نمی‌شود. gate یا runner permission تغییر نکرده؛ ۹ CI محلی و ۹ runner یک شمارش هستند، جمع نمی‌شوند.

پس از build فقط سه سند جاری تکمیل می‌شوند؛ سایر ۳۹۲ فایل از ۳۹۵ با source آزموده‌شده برابرند. head/tree/ref نهایی در git-push-verification.json و فایل CURRENT کنار APK ثبت می‌شود. بسته با patch واقعی روی کپی مرحلهٔ۲۰ و تطبیق همهٔ bytes/modes کنترل می‌شود. PR45 باز/draft است؛ main، merge، release/deploy و runner admin تغییر نکرده‌اند. raw SMS/XML خصوصی وارد Git/CI/fixture/بسته نشده است.


## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase21`؛ خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase21-2026-10-04`. مبنای مرحلهٔ۲۰ head40bc4c2/۳۹۱ فایل با گیت زنده تطبیق یافت؛ مرحلهٔ۲۱ ۳۹۵ فایل دارد. build و head نهایی به علت سه سند متفاوت‌اند؛ CURRENT و git-push-verification.json مرجع‌اند.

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

مسیرها: FinancialTransactionBoundary.kt: withFinancialTransaction/requireNoCallerTransaction/afterCommit؛ TransactionRepository تمام ingestion/context/retryUnknown/edit/delete/DB undo؛ LearningRuleRepository.reconcileInstallments guard پیش از profile lock. TransactionSyncDispatch unchanged برای ordinary callback failure/cancellation/Error. invoke هر producer بیرون قفل و context پس از outer return است. queryprobe فقط SELECT1 روی IO، هر مالک standalone یک probe دارد؛ dispatcher داخل مالک از آن عبور می‌کند. wrapper هر سطح باید همان FinanceDatabase instance باشد؛ context بسته‌شده دوباره استفاده نشود. raw Room nested در owner، direct DAO/rawSQL تغییرات بیرون repo، detached coroutine/context و retry synchronous داخل transaction قرارداد بعدcommit ندارند. helper را به outbox/fsync تضمین‌شده تعبیر نکنید.

receipt-consuming undo/learning و confirmSuggestion بیرون caller transaction هستند؛ قبل از mutation رد می‌شوند. installment reconciliation نیز caller transaction را پیش از profile lock رد می‌کند. برای پشتیبانی آیندهٔ آن‌ها باید rollback وضعیت RAM و ترتیب profileLock→Room طراحی/آزمایش شود؛ guard را صرفاً حذف نکنید. cancelled continuation پس از commit یا process death پیش از dispatch می‌تواند درخواست را از دست بدهد؛ PENDING مالی جدا دوام دارد. هیچ retry خودکار مالی، coalescing، تغییر schema یا WorkManager policy اضافه نشده است.

باقی‌مانده: (۱) پشتیبانی بیشتر از ترکیب مصرف receipt/profile همراه rollback/lock-order در صورت نیاز محصول؛ (۲) window پس از commit پیش از dispatch و durabilitywindow checkpoint پیش از IO؛ (۳) blocking synchronous submit/listener؛ (۴) اجرای همهٔ۱۱۵ native/۱۴کلاس، SQLCipher migration/concurrency/persistence، نصب/ارتقا/اعلان/WorkManager واقعی، coldstart/processkill/deletionundo، TalkBack/navigation؛ (۵) sync دو دستگاه با حفظ هر دو نسخهٔ conflict و انتخاب کاربر، release acceptance هماهنگ. native compiled را pass دستگاه حساب نکنید؛ KVM errno13 همان مانع محیطی است و runnerpermission تغییر نکند.

حفاظت‌های پیشین: dedupe/tombstone ملت و merchant receipt guard، preview readonly، unknown review encrypted و purge در resolve/dismiss، transfer principal خارج درآمد/هزینه و fee یک‌بار، installment ID مستقل، deletionundo journal hashed durable آخرین slot خارجsync/export/backup، editundo session-only/review-owned-fields، strict edit/delete receipt revision، sync conflict هر دو نسخه/userchoice، commit پیش از dispatch و profile lock release، manual retry admission مشترک و channel isolation، deadline۶۰ثانیه پس از submit/listener و latefuture guard. checkpoint مرحلهٔ۲۰ فایل۴بایتی app-global/noBackup بدون اطلاعات مالی است و فقط پس از IO کامل پایدار می‌شود؛ injected repository warning همچنان RAM است.

snapshotها .git ندارند؛ GitHub plugin با parent زنده/nonforce/ref readback و تمام blob/mode استفاده شود. rawUTF8/CRLF/schema بدون newline حفظ شود. Pythonreview.venv، Java17 و APKtoolsphase4 موجودند؛ Androidbuild فقط GitHubself-hostedlinux/x64. prepare-tools.py پس از اصلاح helperها دوباره اجرا نشود. دادهٔ privateSMS/XML هرگز commit/CI/delivery نشود؛ trainaccuracy بدون labels ادعا نشود. PR45 draft/main/merge/release/deploy بدون تغییر. فایل‌های پیشین تاریخی‌اند؛ گزارش و CURRENT این مرحله مقدم‌اند.
