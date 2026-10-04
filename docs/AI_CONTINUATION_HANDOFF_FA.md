# مرحلهٔ۱۶ — نتیجهٔ غیرهم‌زمان ثبت درخواست همگام‌سازی، 2026-10-04

SyncScheduler.enqueueNow اکنون result واقعی Operation برگشتی از WorkManager.enqueueUniqueWork را با listener سبک دنبال می‌کند. تابع برای آماده‌شدن Future منتظر نمی‌ماند؛ get فقط در listenerِ Future تمام‌شده اجرا می‌شود. Exception عادی هنگام ساخت/ارسال درخواست و شکست/لغو Future به هشدار retry می‌رسد؛ CancellationException synchronous و Error synchronous دوباره پرتاب می‌شوند. موفقیت Operation ثبت درخواست است، نه اجرای worker، رسیدن داده به سرور یا حل تعارض. قرارداد API در [Android Operation](https://developer.android.com/reference/androidx/work/Operation) و [ListenableFuture](https://guava.dev/releases/33.4.8-jre/api/docs/com/google/common/util/concurrent/ListenableFuture.html) بررسی شده است.

SyncOperationMonitor فقط ticketهای opaque و Booleanهای retryNeeded/requesting در RAM دارد؛ کلید، SMS، مقدار مالی، snapshot یا متن exception در آن ذخیره نمی‌شود. نتیجهٔ تازه‌ترین درخواست فوری معتبر است؛ موفقیت قدیمی نمی‌تواند شکست جدید را پاک کند و شکست قدیمی نمی‌تواند موفقیت جدید را عوض کند. هنگام retry هشدار قبلی تا terminal نتیجه باقی و دکمه busy است. تکمیل درخواست قدیمی requesting درخواست جدید را عوض نمی‌کند. قفل کوتاه صرفاً وضعیت RAM را محافظت می‌کند و submit یا انتظار Future داخل قفل نیست.

monitor فوری در SyncScheduler singleton در کل process مشترک است. FinanceViewModel هشدار محلی phase15 و وضعیت global را ترکیب می‌کند؛ failure درخواست receiver،importer،conflict،restore و callerهای مستقیم فوری در VM/learning default به همان جریان مشترک می‌رسد. بازگشت callback دیگر هشدار غیرهم‌زمان global را زود پاک نمی‌کند. این اتصال compile و component تست شده، ولی اعلان واقعی و اتصال end-to-end گوشی هنوز پذیرش نشده‌اند.

سه callback مستقیم TransactionRepository در ingest/retryUnknown/context نیز از TransactionSyncDispatch امن می‌گذرند، پس Exception عادی تزریق‌شده هویت رکورد ثبت‌شده را به شکست ingestion تبدیل نمی‌کند. retry صرفاً scheduler را فراخوانی می‌کند؛ مالی،journal،receipt و learning دوباره اجرا نمی‌شوند. LOCAL_ONLY همچنان درخواست اضافی ندارد. همهٔ schedulerهای تزریق‌شده در repositories دیگر در این مرحله بازنویسی نشده‌اند؛ constructor واقعی آن‌ها به SyncScheduler مشترک فوری می‌رسد.

هشدار مشترک RAM/process-only است و پس از process death ماندگار نیست؛ PENDING و tombstone مالی و journal حذف در Room ماندگارند. schedulePeriodic در startup هنوز مستقل و بدون monitor است. context matching می‌تواند از transaction تو در تو درخواست scheduling بفرستد؛ انتقال تمام درخواست‌ها به بعد از commit بیرونی، scope آینده است. Operation که هرگز terminal نشود، درخواست تازه را busy نگه می‌دارد؛ timeout/recovery مستقل طراحی نشده است. پذیرش ثبت/اجرای WorkManager روی دستگاه، worker دوره‌ای و شبکه واقعی هنوز باز است. schema10، backup/sync format، انتخاب تعارض با حفظ دو نسخه، durable deletion undo و edit undo session-only تغییر نکرده‌اند. SMS/XML واقعی یا trainreport خصوصی در Git/CI/fixture/بسته نیست.

ساخت `18d3dd08d8d77e856d575e9fca10675695492161`؛ tree `6fa75253a529bb0ea4d485f754f0b580c71cfc6b`؛ [اجرای self-hosted](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37193275985) روی linux/x64.۲۹۳unit در۵۶کلاس،۴۸server،۸ابزارCI و۶۴تعامل/تصویر در۱۰کلاس failure/error/skip صفر دارند.۱۰monitor جدید شامل deferred failure/cancel، pending بدون block، retry موفق پس از terminal، ترتیب قدیمی/جدید، cancellation/Error synchronous و۱۶completion هم‌زمان است. Future آزمایشی از public AndroidX CallbackToFutureAdapter است، نه mock WorkManager یا اجرای واقعی scheduler روی گوشی.۶Room/host SQLite جدید حفظ edit/undo/delete/journal/reopen/learning/notification و ingestion identity را بررسی می‌کنند؛۱۶آزمون جدید زیرمجموعه۲۹۳هستند و SQLCipher نیستند. چهارUI جدید، busy تا completion، شکست با تأخیر، نتیجهٔ قدیمی و حالت تاریک۳۲۰/font۲/مبلغ مخفی را می‌سنجند.

KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دوAPK موفق‌اند. digest گیت‌هاب،CRC،checksum تمام اعضا،BUILD_ID،XML واقعی،package و امضای debugv2 کنترل شده‌اند. از۴۶PNG،41 با phase15 عیناً برابر و5 تازه/تغییرکرده مشاهده شدند. شش benchmark تازه۲۰هزار رکورد مصنوعی فقط شواهد الگوریتم میزبان‌اند؛ سرعت SQLCipher/import/UI/گوشی یا TalkBack/navigation واقعی را اثبات نمی‌کنند.

workflow کلی failure فقط در gate الزامی KVM است:permission_denied/errno13،mode0o660/gid993. تمام۷۰native در۱۰کلاس کامپایل و نام کلاس/متد در instrumentationDEX تطبیق شده‌اند؛صفر اجرا و deviceAcceptance=False. gate ضعیف و مجوز runner تغییر نکرده است. APK آزمایشی com.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37 با امضای برابر phase15 است. SHA256 `2467584208e12b0b0c9d8b8d5dbb919df2bf61a9d347a6b682f01ea695b1e452`؛instrumentation `62486d4a7dc51ab4612530a1d2f60aa6391c775e1cb6e7f02b038348f817b4c3`.

پس از ساخت فقط سه سند جاری کامل می‌شوند؛سایر۳۷۰ از۳۷۳فایل با سورس ساخت یکسان می‌مانند. head/tree نهایی،all-blob/mode و ref readback در git-push-verification.json کنار بسته ثبت می‌شوند. CURRENT کنار APK مرجع تازه است؛ اسناد artifact snapshot زمان ساخت‌اند. PR45 باز/draft و main/merge/release/deployment/runner-admin بدون تغییرند.

باقی‌مانده: مشاهدهٔ برنامه‌ریزی periodic در startup، رسیدگی به failure سایر callbackهای تزریق‌شده و زمان‌بندی بعد از commit بیرونیِ context، نیاز/طراحی هشدار ماندگار و Operation بدون terminal، اجرای۷۰native رمزگذاری/مهاجرت/هم‌زمانی، نصب/ارتقای واقعی،notification/WorkManager،delete/undo پس از process death،edit/undo کامل،TalkBack و sync دو دستگاه با انتخاب نسخه و پذیرش استقرار هماهنگ. edit undo ماندگار طراحی جدا لازم دارد.

## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase16`؛ خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase16-2026-10-04`. مبنا phase15 با head068f488936a3a359848bf9f517ab387a502e8d73،treee972d0c682de46b77a69f7e11b10f04ff436e102 و۳۶۷فایل بود؛همه blob/modeها از GitHub زنده تأیید و سپس کپی شدند. سورس جدید۳۷۳فایل دارد. head سند نهایی با commit ساخت فرق دارد؛ CURRENT و git-push-verification.json را بخوانید.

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

مسیرها: sync/SyncOperationMonitor.kt،SyncScheduler.enqueueNow/schedulingState،FinanceViewModel جریان‌های retry/busy و TransactionRepository سهcallback مستقیم.۱۰ SyncOperationMonitorTest،۶ SyncOperationRepositoryTest و معادل encrypted SyncOperationDatabaseTest؛۴ AsyncSyncTransactionsScreenshotTest/۲PNG. native gate۷۰/۱۰ و screenshot gate۲PNG phase16 را الزام می‌کنند. FinanceSyncRetryBanner قبلی حفظ شده و به busy واقعیِ ثبت درخواست وصل است.

ticketها Any و opaque هستند؛latest از overflow عددی مستقل و active فقط تا terminal هرlistener نگهداری می‌شود. finish دوباره active را کم نمی‌کند. با terminal قدیمی requesting از وجود latest در active محاسبه می‌شود. directExecutor فقط Future تمام‌شده و state را می‌خواند؛ هیچ DB/network در listener نیست. listener failure از جنس ExecutionException/CancellationException به retry تبدیل می‌شود؛ synchronous coroutine cancellation و JVM Error دوباره پرتاب می‌شوند. تمام producerها همان work name finance-sync-now/APPEND_OR_REPLACE/CONNECTED را دارند. نام/policy/constraints/نوعworker تغییر نکرده است. APIهای WorkManager واقعی compile شده‌اند، اما tests،Future outcome مصنوعی می‌سازند؛این را acceptance scheduler واقعی معرفی نکنید.

مرزهای گذشته محفوظ‌اند: dedupeKey/tombstone ملت،guard رسید فروشنده،import preview فقط‌خواندنی،unknown encrypted و purge متن،journalhash محلی آخرین حذف خارج sync/backup/export و پاک‌شدن آن در restore مالی،انتقال داخلی بدونincome/expense وfee یک بار،هویت صریح اقساط و تعارض با حفظ هر دو نسخه/انتخاب کاربر. raw SMS/XML و report واقعی به Git/CI/fixture/delivery افزوده نشود؛train/accuracy بدون labels انسانی ادعا نشود.

snapshotها.git ندارند؛ اتصال GitHub،parent زنده/non-force/ref readback،raw CRLF/schema بدونnewline و تمام blob/modeها حفظ شوند. Python درreview-2026-09-30/.venv،Java17 درC:/Program Files/Java/jdk-17 و ابزارهای APK درphase4/runtime موجودند؛Android build معتبر روی runner است. helper prepare-tools.py را دوباره کورکورانه اجرا نکنید؛فایل‌ها را بازنویسی می‌کند. بسته با strictpatch واقعی علیه کپیphase15 و تطبیق همه۳۷۳فایل ساخته می‌شود.

validation-status.json،XML واقعی،workflow-log-summary.json و APK/visual/native/monitor proofs در بسته‌اند؛DELIVERY_VERIFICATION.json کنارZIP هش/CRC/patch را ثبت می‌کند.۶Room+۱۰monitor در۲۹۳unit حساب شده‌اند؛۸CI محلی وrunner جمع نشوند؛۷۰native compiled ازصفرexecuted جداست. خطایKVM محیطی و مجوز میزبان بدون تغییر است. تاnative/گوشی/TalkBack/دو دستگاه PRdraft بماند. اسناد phase15 تاریخی‌اند؛ ادعای monitor نشده بودن Operation در آن‌ها با سند جاری phase16 رفع شده است.
