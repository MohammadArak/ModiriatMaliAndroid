# مرحله۳۳ — زمان‌بندی همگام‌سازی بدون گیرکردن رابط

۲۰۲۶-۱۰-۰۵. مبنا مرحله۳۲/head fa9acf3e900a747c68618cf6bd7a724212ead726؛ PR45 باز/draft و main ثابت. سورس آماده است؛ تست‌های Kotlin/Android این مرحله هنوز اجرا نشده‌اند. کاربر رانر را آماده و Online/Idle با linux/x64/server اعلام کرده؛ workflow همان [self-hosted, linux, x64, server] است.

پیش از این، مهلت۶۰ثانیه‌ای فقط بعد از submit و addListener فعال می‌شد و checkpoint می‌توانست قبل از آن اجرا شود. بنابراین گیرکردن هر یک می‌توانست فراخواننده یا وضعیت requesting را نامحدود نگه دارد. اکنون مهلت پیش از dispatch checkpoint، صف، submit و addListener فعال می‌شود. همهٔ submit/listener/checkpoint روی executor پس‌زمینه‌اند؛ RAM admission کوتاه و بدون IO است. get برای listener با timeoutصفر انجام می‌شود تا listener زودرس انتظار نامحدود نسازد. callback قدیمی یا موفقیت دیررس مشاهدهٔ منقضی‌شده را دوباره فعال نمی‌کند.

سه pool محدود و daemon وجود دارد:۴worker برای submit/listener،۲worker برای callback checkpoint و۱owner سری برای IO checkpoint؛ هر صف۳۲ظرفیت و AbortPolicy دارد و CallerRunsPolicy ندارد. صف پر نمی‌تواند درخواست را به thread رابط منتقل کند. مهلت فقط مشاهده را پایان می‌دهد؛ WorkManager operation/کار ذخیره‌شده cancel یا interrupt نمی‌شود. queued submission منقضی‌شده اصلاً شروع نمی‌شود؛ عملیاتی که پیش‌تر وارد callback خارجی شده، ممکن است پس از مهلت تمام شود و به آن متکی نیستیم. deadline infrastructure و executor واقعی در تولید APIs استاندارد غیرمسدودکننده‌اند؛ این طرح executor/timer دلخواه و خراب که execute/schedule خودش گیر کند را تضمین نمی‌کند.

retry مشترک هم ticket و settlement دارد. فراخواننده سریع برمی‌گردد؛ callback owner زیر همان مهلت و در پس‌زمینه است. پایان مهلت admission را آزاد می‌کند؛ callback قدیمی نمی‌تواند admission تازه را آزاد کند. بعد از مرحلهٔ periodic، فعال‌بودن ticket دوباره بررسی می‌شود تا owner منقضی‌شده از آن مرحله عبور نکند. true از requestRetry یعنی پذیرش درخواست، نه تأیید ارسال مالی یا اتمام worker.

نتیجهٔ checkpointهای async با نسخه کنترل می‌شود؛ رد شدن callback/checkpoint مستقل از شکست operation هشدار دارد. موفقیت قدیمی هشدار جدید را پاک نمی‌کند و repair یک checkpoint تازه از وضعیت سالم ثبت می‌کند. Journal یک failureEpoch دارد: نوشتن‌های پذیرفته‌شده پیش از یک rejection/خطا، دیگر اجازهٔ پاک‌کردن failureFlow را ندارند؛ برای رفع هشدار یک admission تازه و write موفق لازم است. SyncScheduler از flow کنترل‌شده استفاده می‌کند؛ observer قدیمی فقط برای سازگاری تست است و منبع UI تولید نیست. ساختار فایل چهار بایت/noBackup و نسخهٔ آن تغییر نکرده است.

۳۰ روش آزمون host تازه تعریف شد:۲۵ async-effect با pool واقعی/latch و۵ failureEpoch؛ بدون sleep و دادهٔ خصوصی. گذارهای legacy با fake executor مستقیم همان production logic را کنترل می‌کنند؛ test-only fixture در source test وandroidTest جدا است. دو آزمون deadline اکنون تخصیص و cancel شدن timer پیش از submit را انتظار دارند؛ assertionهای حفاظت مالی حذف نشده‌اند. شمار روش native۳۷۳/۲۴کلاس و UI۹۶ و۵۵PNG همان مرحله۳۲ است؛ این‌ها انتظارند، نه اجرای موفق. آزمون‌های data/native موجود فقط به fixture کنترل‌شده منتقل شدند و مسیر entity/schema/financial mutation ثابت است.

شواهد محلی:۹ آزمون ابزارCI پاس؛ بازبینی ساختاری باید شمار روش‌ها، حفظ بدنه/assertionهای legacy، یکسانی fixtureهای host/native، حفاظت همهٔ source خارج whitelist و بایت/mode مبنا را تأیید کند. هیچ Kotlin/Android build محلی انجام نشده است و وجود test source مدرک pass آن نیست. corpusSMS خصوصی درGit/CI/fixture/بسته نیست.

گیت فوری باقی‌مانده: آزاد شدن صف runner، build آخرین SHA، رفع compile/test با log واقعی، تأیید APK/digest/XML/تصاویر و gate SQLCipher واقعی؛ اصلاحات۲۸تا۳۳ همگی باید در همان build آخرین source تأیید شوند. فایلCURRENT کنار بسته شماره run و head جاری را ثبت می‌کند. run قدیمی queued با runner_id0 مانع concurrency بود و connector امکان cancel و runner settings نداشت؛ Online/Idle گزارش کاربر است و علت صف هنوز معلوم نیست.

قدم بعدی کدنویسی: نظارت بر IO واقعاً گیرکردهٔ checkpoint (قبول شدن task به‌تنهایی تأیید write دیسک نیست)، coalescing/بازیابی صف و stress profile/session/DB switching و ترتیب قفل‌ها. owner سری IO اگر داخل فایل گیر کند تا برگشت آن نمی‌تواند write تازه را انجام دهد؛ ظرفیت صف و هشدار rejection محدودیت منابع می‌دهند ولی watchdog مستقل دیسک/پایداری پس از processkill هنوز لازم است. deadline async scheduling آزمون native/device، اتصال واقعی سرور یا پذیرش UI را جایگزین نمی‌کند.



## دستور ادامه و کارهای باقی‌مانده
این header جاری است؛ متن تاریخچه پایین مقدم نیست. مراحل۲۸تا۳۳ source-ready و Android-UNVERIFIED هستند. خواستهٔ کپی عین توضیح قبلی در مرحله29 محفوظ، پیشنهاد/marker اتمی مرحله30، counterbounds مرحله31 و guardedSMSpattern مرحله32 ثابت‌اند. conflict هر دو نسخه با انتخاب کاربر محفوظ است. هر phase با pluginGitHub/nonforce/freshparent و fullblob/mode/byte verify پوش شود؛ main/merge/release/deploy مجاز نشده و PR45draft است.

ترتیب باقی‌مانده:۱)latest-head build وAPK/تست/تصویر/native روی self-hosted/server پس از رفع صف؛۲)watchdog برای IOcheckpoint واقعاً گیرکرده و coalescing/backpressure/recovery؛۳)profile/DB/session switching، receipt/worker/recovery/reset و stress lock/cancellation/deadlock؛۴)nativeSQLCipher/schema10/installupgrade/processkill/WorkManager/اعلان و undo پایدار حذف مالی؛۵)navigation/TalkBack/RTL/font/keyboard/lightdark/error روی دستگاه؛۶)دوکلاینت staging با offline/conflict/deleteundo/backup/profile و حفظ هر دو نسخه/انتخاب کاربر؛۷)review/signing/release/rollback فقط با مجوز. دستگاه و staging معرفی نشده‌اند. persistence رسیدهای RAM بعد ازrestart و parseraccuracy با دادهٔ خصوصی برچسب انسانی بهبود جدا هستند.

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase33؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase33-2026-10-05. setup/implement/fix-checkpoint-health/add-journal-tests/prepare-docs یک‌بار اجرا شده‌اند؛ روی source تغییریافته دوباره اجرا نشوند. CURRENT کنار بسته، PUSH_VERIFICATION و SOURCE_REVIEW_VERIFICATION و WORKFLOW_STATUS وضعیت دقیق را دارند. baseline مرحله32 محفوظ است. UTF8خام/CRLF/schema بدونnewline/mode حفظ؛ privateSMS و فایل جدیدpyc ممنوع؛ دوpyc تاریخیtracked ثابت‌اند. Androidbuild محلی انجام نشود. کاربر توقفrunner را لغو کرده، اما صفGitHub را بدونrun/log زنده به offline یا buildpass تعبیر نکنید.

در این نوبت خواندن اولیه چند مسیر حدسیِ فایل پیدا نشد؛ با rg و خواندن مسیر واقعی اصلاح شد و source تغییر اشتباه نکرد. مهاجرت legacyfixture فقط dependency تزریق می‌کند؛ آن را اجرایKotlin ننامید. checkpointwarning نسخه‌بندی‌شده باdisk-persistenceconfirmed فرق دارد. اگر future/listener/callback قبلاً شروع شده، امکان توقف یا لغو مالی فرض نکنید؛ فقط stale observation نادیده گرفته می‌شود.


## History through Phase32

# مرحله۳۲ — تغییر و بازگردانی محافظت‌شدهٔ الگوهای شخصی پیامک

۲۰۲۶-۱۰-۰۵. سورس آماده؛ اجرای Android تا زمان نتیجهٔ واقعی GitHub تأیید نشده است. کاربر در همین نوبت اعلام کرد رانر آماده شده و لیبل آن server است. workflow روی [self-hosted, linux, x64, server] تنظیم شد؛ push این مرحله بدون skip ci برای debug آزمایشی انجام می‌شود. انتشار عمومی/merge/main مجاز نشده است.

ذخیره، ویرایش، فعال/غیرفعال‌کردن و حذف اکنون رسید پس از commit دارند. نسخهٔ کامل الگوی دیده‌شده باید هنوز همان نسخه باشد؛ ورودی نامعتبر، نسخهٔ قدیمی، الگوی مفقود یا revision اشباع‌شده پذیرفته نمی‌شود. بازگردانی فقط با همان پایگاه داده، همان وضعیت پس از عمل و همان token تغییر مجاز است. رسید یک‌بار مصرف و RAM است؛ پس از بازکردن دوباره DB/راه‌اندازی دوباره قابل استفاده نیست.

sms_patterns در schema10 deletedAt ندارد. حذف این تنظیم محلی همچنان فیزیکی است؛ تراکنش مالی حذف یا بازپردازش نمی‌شود. جدول عملیاتی local_sms_pattern_changes فقط patternId و generation تصادفی دارد؛ INSERT/UPDATE/DELETE trigger با نوشتن setting در همان transaction token را عوض می‌کند. نوشتن DAO/import، حتی بازنویسی عیناً مشابه و چرخهٔ حذف/ساخت مجدد/حذف، undo قدیمی را باطل می‌کند. ردیف token بعد از حذف باقی می‌ماند و فعلاً retention/cleanup ندارد. اسناد قبلی پیشنهاد tombstone داشتند؛ پیاده‌سازی حاضر بدون تغییر entity/schema از token تغییر استفاده می‌کند. snapshot یا پیامک در journal نیست. خروجی portability این جدول را صادر نمی‌کند؛ backup خام رمز‌شده می‌تواند جدول و trigger را حمل کند. تعویض DB رسید RAM را باطل می‌کند.

UI فقط پس از موفقیت فرم/دیالوگ را می‌بندد و امکان بازگردانی می‌دهد. حین ذخیره/حذف/تغییر وضعیت کنترل مربوط غیرفعال است. رد شدن ذخیره/حذف فرم را حفظ و خطای فارسی نشان می‌دهد. بازگردانی ناموفق بازخورد دارد؛ callback دیررس از scope والد snackbar استفاده می‌کند. عملیات DB در ViewModel روی IO است، callback روی scope اصلی؛ cancellation دوباره پرتاب می‌شود.

شواهد محلی: ۱۰ آزمون SQL استخراج‌شده از journal واقعی و CREATE واقعی schema10 با fixture مصنوعی، و ۹ آزمون ابزار CI پاس شدند. این شواهد Kotlin/Room/SQLCipher/Compose را تأیید نمی‌کنند. ۲۸ آزمون file-backed Room، ۲۸ بدنهٔ دقیقاً متناظر SQLCipher و ۶ آزمون component UI اضافه شده‌اند؛ نتیجهٔ آن‌ها تا اجرای رانر نامشخص است. انتظار native اکنون۳۷۳ روش/۲۴ کلاس، host۶۶۸ و UI۹۶ است؛ این اعداد تعریف‌اند، نه اجرای موفق. fixture جدید هیچ SMS خصوصی ندارد.

آزمون‌ها: identity/createdAt/تنظیمات و revision، یک‌بارمصرف/هم‌زمانی، invalid/stale/missing/MAX، raw echo/same-revision و delete/recreate/delete، rollback و خطای token، retry undo، DB reopen و caller transaction/dispatcher، الگوی نامرتبط و عدم sync مالی. screenshot تازه برای خطای undo تعریف شده ولی هنوز تولید/بازبینی نشده است.

قدم بعد: اجرای همین SHA روی server، خواندن log و رفع خطا، کنترل XML واقعی و APK/artifact/digest و محتوای بسته، بررسی تصاویر واقعی و gate native؛ /dev/kvm تاریخی errno13 داشت، رفع آن صرفاً با نتیجهٔ جاری معلوم می‌شود. تغییر setting آزمایش جای پذیرش navigation/TalkBack/دو دستگاه نیست.



## کارهای باقی‌مانده و دستور ادامه
اولویت اول build و آزمون همین source روی self-hosted با لیبل server است. کاربر توقف runner را در همین نوبت لغو کرده است. صف/اجرای قدیمی مرحله۲۸ مدرک آخرین کد نیست؛ آخرین SHA و run ثبت شود. merge/release/deploy خودکار ممنوع؛ PR45 باز/draft بماند. تمام مراحل28–31 هم در همین build تازه اعتبارسنجی شوند؛ APK مرحله27 معیار آخرین کد نیست.

پس از این gate: مقاومت scheduling در submit/addListener/checkpoint گیرکرده و خطای storage/callback دیررس؛ تعویض profile/DB و lock order با stress cancellation/deadlock؛ نصب/ارتقا schema10 و SQLCipher، kill/restart و WorkManager/اعلان/حذف و undo پایدار تراکنش؛ navigation/TalkBack/RTL/font/keyboard/light-dark روی دستگاه؛ staging دوکلاینت با offline/conflict/backup/profile و حفظ هر دو نسخه با انتخاب کاربر؛ سپس release/review/signing/rollback فقط با مجوز. محیط staging و دستگاه فیزیکی هنوز معرفی نشده است. امکان undo سایر تنظیمات پس از restart طراحی جدا می‌خواهد. corpus خصوصی SMS فقط محلی است؛ accuracy نیاز به برچسب انسانی دارد.

توضیح پیشنهادی تراکنش عین توضیح قبلی کپی می‌شود (مرحله29) و یادداشت دستی حفظ می‌شود. پیشنهادهای batch/marker و بازیابی pending قدیمی مرحله30 اتمیک؛ شمارنده یادگیری مرحله31 در MAX اشباع و منفی فقط هنگام یادگیری بعدی اصلاح می‌شود. این‌ها source-ready هستند تا نتیجهٔ جاری runner برسد.

سورس: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase32. خروجی: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase32-2026-10-05. setup/connect-ui/prepare-tests یک‌بار اجرا شده‌اند؛ روی source تغییرکرده دوباره اجرا نشوند. raw UTF8/CRLF و blob/mode همهٔ فایل‌ها را حفظ و verify کنید. دو pyc تاریخی tracked عین baseline هستند؛ فایل جدید pyc/private ممنوع. Android محلی build نشود. خطای ساخت ابتدایی helper فقط JS interpolation بود و قبل از تغییر فایل رخ داد؛ اصلاح شد. فایل handoff CURRENT کنار بسته و proofهای JSON مرجع وضعیت تازه‌اند. متن زیر تاریخچه است و در تعارض وضعیت بالای این سند مقدم است.


## History through Phase31

# نسخهٔ آزمایشی — وضعیت مرحله۳۱

برای مراحل۲۸تا۳۱ APK تازهٔ تأییدشده نداریم؛ runner به درخواست کاربر فعلاً پیگیری نمی‌شود. کد جاری توضیح قبلی را عیناً کپی و note دستی را حفظ می‌کند؛ پیشنهاد و نیاز به ارسال با هم ذخیره می‌شوند، ارسال قدیمی بدون تکرار مالی بازیابی می‌شود، و شمارندهٔ یادگیری در سقف عدد منفی نمی‌شود.

۹CI محلی مرحله۳۱ pass؛۱۴actualSQL محلی مرحله۳۰ pass با query/schema ثابت، اما Kotlin/Room/SQLCipher/UI/device تغییرهای جاری هنوز اجرا نشده‌اند. بعد از آماده‌شدن runner، آخرین head شاخه باید ساخته و APK/امضا/تصاویر/نصب و آزمون‌ها تأیید شود. PR45draft؛ release انجام نشده. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنار sourceZIP کارهای انجام‌شده، باقی‌مانده، هویت گیت و خطاها را دارد؛ privateSMS در خروجی نیست.
