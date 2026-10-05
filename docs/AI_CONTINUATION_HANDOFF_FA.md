# مرحلهٔ ۳۵ — کاهش فشار صف وضعیت همگام‌سازی

تاریخ: ۲۰۲۶-۱۰-۰۵. مبنا: مرحلهٔ ۳۴، commit 8cfcff01d76623a6142ec7db12ccbb22989a8033 و tree c532f8e5ad5ac058965a0c41a3446796a3453ca8. کار روی codex/financial-integrity-2026-09-30 و PR45 باز و draft ادامه دارد.

## تغییر آماده‌شده

قبلاً هر checkpoint یک task و timer مستقل می‌ساخت؛ حتی درخواست‌های پشت‌سرهمِ یک کانال می‌توانستند صف محدود ۳۲ را پر کنند. اکنون هر کانال IMMEDIATE و PERIODIC تنها یک رکورد pending از بالاترین نسخهٔ پذیرفته‌شده دارد. نسخهٔ قدیمی یا برابر، پیش از ورود به صف کنار گذاشته می‌شود؛ شمارهٔ نسخهٔ یک کانال، دیگری را حذف نمی‌کند. رکورد در حال نوشتن snapshot ثابت دارد و تغییر نمی‌کند؛ فقط رکورد منتظر با آخرین مقدار همان کانال جایگزین می‌شود.

برای هر کانال یک ticket مالکِ queued/running وجود دارد. هنگام اجرای task، رکورد منتظر از RAM گرفته می‌شود؛ پس از پایان، اگر رکورد تازه‌ای رسیده باشد، یک task جانشین به انتهای همان executor سری می‌رود. هیچ drain loop، writer دوم یا cancel/interrupt/replay وجود ندارد. برای این journal، task اولیه و حداکثر یک task هر کانال در executor وجود دارد؛ افزایش تعداد نسخه‌های منتظر این تعداد را زیاد نمی‌کند. تولید همچنان یک journal و executor سری با AbortPolicy دارد.

مهلت هر پنجرهٔ pending از نخستین پذیرش ثابت است؛ ادغام هزاران نسخه آن را عقب نمی‌اندازد. اگر همان پنجره منقضی شد، یک نسخهٔ واقعاً تازه می‌تواند پنجره و timer تازه بسازد و timer قبلی را آزاد کند، بدون ساخت task executor اضافی. یک رکورد تازه پس از خطای کانال دیگر می‌تواند epoch جدید را در همان پنجرهٔ معتبر بپذیرد؛ رکورد برابر یا قدیمی اجازهٔ چنین اصلاحی ندارد.

سلامت storage فقط برای مشاهدهٔ دارای timer معتبر، تمام‌نشده و منقضی‌نشده، در epoch جاری و وقتی هیچ رکورد pending باقی نمانده منتشر می‌شود. این شرط آخر مهم است: نسخهٔ تازهٔ کانالِ زودتر در صف نمی‌تواند هشدار را پاک کند در حالی که کانال دیگر هنوز وضعیت ذخیره‌نشدهٔ منقضی دارد. ممکن است پس از تخلیهٔ رکوردهای قدیمی هنوز یک درخواست تازه برای رفع هشدار لازم باشد؛ این رفتار محافظه‌کارانه است.

IO ممکن است رکورد را پیش از برگشت schedule در thread پذیرش تمام کند. نصب timer، finished را زیر lock بررسی می‌کند و timer دیررس را بیرون lock آزاد می‌کند؛ در نتیجه callback لغوشده نمی‌تواند هشدار تازه بسازد یا نشت timer ایجاد کند. اگر ساخت timer خطای معمول بدهد، پنجره نامعتبر می‌ماند و نسخه‌های ادغام‌شده نمی‌توانند سلامتِ بدون مشاهده ادعا کنند. Cancellation/Error دوباره پرتاب می‌شوند؛ رکوردی که قبلاً در RAM پذیرفته شده، در finally مالک executor خود را آزاد/ارسال می‌کند تا کانال قفل نشود.

همچنین initialized فقط در مالک IO ثبت می‌شود. اگر task اولیه به دلیل rejection اصلاً شروع نشده باشد، اولین نوشتنِ پذیرفته‌شده ابتدا فایل قبلی را می‌خواند و restore می‌کند تا پرچمِ کانال دیگر با مقدار پیش‌فرض از بین نرود. read معمولی ناموفق همچنان دو هشدار محافظه‌کارانه را restore می‌کند؛ callback موفق startup یک بار اجرا می‌شود.

## حد تضمین

صف و IO واقعاً سری در تولید شرط طراحی است. RAM lock فقط نقشه‌ها/epoch/flow را محافظت می‌کند؛ read/write، callback، timer schedule/cancel و executor.execute خارج از آن هستند. coalescing فقط وضعیت مشاهدهٔ scheduling را ترکیب می‌کند؛ رکورد مالی، WorkManager یا پیامک را ادغام یا بازپردازش نمی‌کند. فایل چهار بایتی noBackup، schema10، دادهٔ مالی و sync-conflict تغییری ندارند.

اگر مالک فایل هرگز برنگردد، درخواست‌ها نمی‌توانند به طور امن از آن جلو بزنند؛ هشدار timeout باقی می‌ماند. هشدار RAM پس از مرگ process تضمین دوام ندارد. پذیرش در RAM تأیید ذخیرهٔ فایل یا اجرای worker نیست. rejection رکورد pending همان ticket را کنار می‌گذارد و هشدار می‌دهد؛ نسخهٔ برابر/قدیمی آن را احیا نمی‌کند و نسخهٔ تازه لازم است. deadline غیرمسدودکنندهٔ واقعی استفاده می‌شود؛ schedule/execute دلخواهِ خراب و مسدودکننده زیر تضمین تولید نیست.

## آزمون و شواهد

۲۳ روش آزمون Kotlin جدید در SyncCheckpointCoalescingTest تعریف شده‌اند، هنوز اجرا نشده‌اند: burst ده‌هزار نسخه، دو کانال، نسخهٔ stale/equal/MAX، ثابت‌بودن deadline، جایگزینی پنجرهٔ expired، pending کانال دیگر، epoch تازه، rejection، خطای write، cancellation/Error و آزادشدن مالک، fairness، خرابی timer، retry خواندن startup، چهار producer هم‌زمان، صف واقعی محدود با read گیرکرده، write ثابت با هزاران مقدار تازه، race نصب دیررس timer و آزادسازی timer بیرون lock. fixtures مصنوعی و بدون پیامک واقعی‌اند؛ pool/latch دارند و sleep ندارند.

فقط یک آزمون قدیمی setup متفاوت دارد: برای امتحان rejection واقعی، پس از pending کانال فوری، کانال دوره‌ای را به executor ردکننده می‌فرستد؛ درخواست دوم همان کانال اکنون باید coalesce شود و اصلاً به executor نمی‌رود. نام روش با این trigger هماهنگ شد. همهٔ assertionها و باقی بایت‌های آن فایل ثابت‌اند. ۱۷ آزمون deadline مرحلهٔ ۳۴ و سایر آزمون‌های قدیمی تغییر نکرده‌اند.

۹ آزمون ابزار CI پایتون محلی پاس شدند. بازبینی ساختاری حفظ ۴۴۶ فایل مبنا خارج از چهار فایل موجود تغییرکرده را بررسی می‌کند؛ هیچ build محلی Kotlin/Android، اجرای native، APK یا screenshot جدید ادعا نمی‌شود. تعداد تعریف‌های UI/native همان مرحلهٔ ۳۴ است. corpus خصوصی SMS در Git/CI/fixture/بسته نیست.

## ادامهٔ کار

هنگام آغاز این مرحله، run مرحلهٔ ۳۴ (37355406277) pending بود و run قدیمی 37326990514 با job 111820154653 هنوز queued، runner_id=0 و steps=[] بود. کاربر server را Online/Idle با linux/x64/server اعلام کرده؛ workflow همان [self-hosted, linux, x64, server] را می‌خواهد و cancel-in-progress=false دارد. اتصال GitHub این محیط cancel/dispatch/admin runner ندارد. run تازهٔ همین SHA و وضعیت نهایی در CURRENT کنار بسته ثبت شود.

۱. اولویت اجرایی: رفع انتظار runner، build همین آخرین SHA، بررسی compile/test logs، XML، APK/digest/artifact، تصاویر و gate واقعی SQLCipher/native. مراحل ۲۸ تا ۳۵ هنوز باید با آخرین build تأیید شوند؛ APK تاریخی مرحلهٔ ۲۷ مدرک کد جاری نیست.
۲. قدم بعدی کدنویسی: ممیزی profile/DB/session، تعویض و بستن DB، lock order و worker/startup recovery/undo receipt هنگام cancellation یا تعویض حساب؛ تست هم‌زمانی واقعی و جلوگیری از نوشتن در DB/session قدیمی.
۳. پذیرش نصب/ارتقای schema10 و kill/restart، WorkManager/اعلان، حذف و undo پایدار؛ روی دستگاه navigation/TalkBack/RTL/font/keyboard/تم‌ها.
۴. دو کلاینت staging برای offline/conflict/backup/profile با حفظ هر دو نسخه و انتخاب کاربر. محیط staging و گوشی هنوز معرفی نشده‌اند.
۵. release/signing/rollback و merge فقط پس از پذیرش و مجوز جداگانه. PR45 باز و draft و main ثابت بماند.

یادداشت پیشنهادی عین توضیح قبلی کپی و یادداشت دستی حفظ می‌شود (مرحلهٔ ۲۹). corpus خصوصی فقط محلی است و accuracy بدون برچسب انسانی ادعا نشود.


سورس: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase35. خروجی: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase35-2026-10-05. CURRENT کنار بسته وضعیت دقیق source/run/proof و محدودیت‌ها را دارد. setup.py، implement.py و prepare-docs.py یک بار اجرا شده‌اند؛ روی سورس تغییرکرده دوباره اجرا نشوند. اسنپ‌شات .git ندارد و از GitHub plugin با تطابق کامل raw bytes/blob/mode استفاده شود. دو pyc تاریخی مبنا حفظ و pyc یا دادهٔ خصوصی جدید ممنوع است. Android محلی build نشود. متن پایین تاریخچه است و در تعارض، متن بالا مقدم است.

## History through Phase34

# مرحلهٔ ۳۴ — تشخیص توقف ذخیرهٔ وضعیت همگام‌سازی

تاریخ: ۲۰۲۶-۱۰-۰۵. مبنا: مرحلهٔ ۳۳، commit d28c40184acb3ba7c1ab41b560c04481d1d762a4 و tree 25bd2e592d825837c9ee2576530c3ed10e4f74d7. شاخهٔ کار codex/financial-integrity-2026-09-30 و PR45 باز و draft است.

## مشکل و تغییر

مرحلهٔ ۳۳ فراخوانی‌های زمان‌بندی را از رابط جدا کرد، اما خود خواندن/نوشتن checkpoint هنوز ممکن بود در صف یا داخل سیستم فایل بی‌نهایت منتظر بماند؛ تا پر شدن صف یا بروز استثنا، حتی هشدار ذخیره‌سازی هم فعال نمی‌شد. اکنون هر مشاهدهٔ IO از پیش از ورود به executor، مهلت ۶۰ ثانیه‌ای دارد. مهلت شامل ساخت store، انتظار صف، read/write و callbackهای داخل همان task است؛ مهلت اجرای worker یا شبکه نیست.

پایان مهلت مستقیماً در flow اصلی checkpointFailure هشدار می‌گذارد. این همان flow است که SyncScheduler از قبل با وضعیت رابط ترکیب می‌کند. callback قدیمی onStorageFailure در thread مشترک timer اجرا نمی‌شود؛ فقط برای سازگاری آزمون‌های قبلی باقی مانده و منبع وضعیت تولید نیست. در نتیجه observer یا onRestore گیرکرده نمی‌تواند خود callbackهای timeout را مسدود کند.

هر مشاهده epoch پذیرش، expired، finished و cancellation مخصوص خود را دارد. سلامت فقط زیر healthLock و برای همان epoch و مشاهدهٔ هنوز معتبر منتشر می‌شود. timer تکراری فقط یک بار هشدار تولید می‌کند و timer لغوشده، حتی اگر قبلاً dispatch شده باشد، پس از پایان task اثر ندارد. موفقیت IO منقضی‌شده و همهٔ درخواست‌های پذیرفته‌شده پیش از آن خطا، هشدار را پاک نمی‌کنند. برای رفع هشدار یک نسخهٔ تازه پس از خطا و ثبت موفق لازم است؛ اگر persisted دقیقاً همان flags تأییدشده باشد، همان نسخهٔ تازه بدون جایگزینی اضافی فایل می‌تواند سلامت را تأیید کند.

مالک IO همچنان واحد و سری است. درخواست پذیرفته‌شده بعد از timeout دور انداخته نمی‌شود: پس از بازگشت مالک، با همان ترتیب اجرا می‌شود. فقط timer با cancel(false) آزاد می‌شود؛ فایل، WorkManager، عملیات مالی و thread مالک cancel/interrupt/replay نمی‌شوند. executor ردشده timer خود را آزاد و هشدار مستقل تولید می‌کند. استثنای معمول ساخت timer هشدار می‌دهد ولی read/write را از بین نمی‌برد؛ cancellation و Error دوباره پرتاب می‌شوند. خطای معمول آزادسازی timer هم هشدار را حفظ می‌کند.

## حد تضمین

اگر سیستم فایل هرگز برنگردد، IO بعدی نمی‌تواند به طور امن از مالک اول جلو بزند و هشدار باقی می‌ماند. هشدار timeout در RAM است؛ هنگام گیرکردن همان فایل نمی‌توان دوام این هشدار پس از مرگ process را تضمین کرد. فایل checkpoint فقط چهار بایت در noBackup است و قالب آن تغییر نکرده است. نسخهٔ ردشده در صف ذخیره نمی‌شود و برای اصلاح آن درخواست تازه لازم است.

این مرحله coalescing انجام نمی‌دهد: صف محدود ۳۲ و AbortPolicy مرحلهٔ ۳۳ ثابت است. ترکیب checkpointهای پشت سر هم، با حفظ نسخهٔ مستقل دو کانال و epoch خطا، مرحلهٔ بعدی مستقلی است و باید همراه آزمون سازگاری انجام شود. همچنین executor/timer تولید، API استاندارد غیرمسدودکننده دارند؛ یک executor تزریق‌شده که خود execute را مسدود کند زیر تضمین این طراحی نیست.

## آزمون و شواهد

۱۷ روش آزمون تازه در SyncCheckpointIoDeadlineTest تعریف شد: انتظار صف read/write، درخواست‌های پیش از خطا، اصلاح با نسخهٔ تازه و مقدار یکسان، callback تکراری و لغوشده، rejection، expiry هم‌زمان با schedule، timer ناموجود، cancellation/Error، خطای cleanup، factory/read/write واقعاً گیرکرده، observer و restore callback گیرکرده. سناریوهای هم‌زمان با pool واقعی و latch کنترل می‌شوند و sleep ندارند. آزمون writer بررسی می‌کند فقط یک مالک وجود دارد، thread قطع نمی‌شود، دو کانال حفظ می‌شوند و موفقیت قدیمی نمی‌تواند هشدار را زود پاک کند.

این ۱۷ آزمون Kotlin هنوز اجرا نشده‌اند. ۹ آزمون ابزار CI پایتون محلی موفق شدند؛ این نتیجه build یا Android/Kotlin/SQLCipher را تأیید نمی‌کند. بازبینی ساختاری باید حفظ بایت‌های همهٔ ۴۴۴ فایل قدیمی خارج از چهار فایل قدیمی تغییرکرده (دو فایل production و دو سند)، همهٔ آزمون‌های قبلی، workflow، schema و مسیر مالی را تأیید کند. تعداد تعریف‌های native و UI همان مرحلهٔ ۳۳ است و هیچ تصویر یا پذیرش دستگاه تازه‌ای ادعا نمی‌شود.

## ادامهٔ کار و وضعیت اجرا

کاربر runner را آماده با linux/x64/server و Online/Idle اعلام کرده است. workflow فقط [self-hosted, linux, x64, server] را درخواست می‌کند. هنگام شروع این مرحله run 37353339639 مربوط به مرحلهٔ ۳۳ pending بود و run قدیمی 37326990514 با job 111820154653 هنوز queued، runner_id=0 و بدون step بود. علت انتخاب نشدن runner معلوم نیست؛ اتصال GitHub مجوز cancel/dispatch/admin runner ندارد. متن زندهٔ run آخر و SHA در فایل CURRENT کنار خروجی ثبت شود؛ وضعیت قدیمی معیار build این کد نیست.

۱. اجرای آخرین SHA روی server، بررسی log و رفع compile/test، تأیید XML و APK/digest/artifact و تصاویر، اجرای واقعی gate native و SQLCipher. مراحل ۲۸ تا ۳۴ باید در همین build نهایی بررسی شوند؛ APK قدیمی مرحلهٔ ۲۷ تأیید این کد نیست.
۲. بررسی coalescing و فشار صف checkpoint با حفظ هشدار rejection/timeout و تازه‌ترین نسخهٔ دو کانال؛ سپس ممیزی تعویض profile/DB/session و ترتیب lock با cancellation و هم‌زمانی واقعی.
۳. نصب/ارتقای schema10، kill/restart، WorkManager/اعلان و حذف/undo پایدار روی دستگاه؛ پذیرش navigation، TalkBack، RTL، اندازهٔ قلم، صفحه‌کلید و تم‌ها.
۴. آزمون دو کلاینت روی staging برای offline/conflict/backup/profile با حفظ هر دو نسخه و انتخاب کاربر. محیط staging یا دستگاه فیزیکی هنوز معرفی نشده است.
۵. بررسی انتشار، امضا و بازگشت نسخه؛ merge/release/deploy فقط پس از پذیرش و مجوز جداگانه.

توضیحات پیشنهادی تراکنش عین یادداشت قبلی کپی می‌شود و یادداشت دستی حفظ می‌شود (مرحلهٔ ۲۹). corpus خصوصی SMS فقط محلی است؛ در Git، fixture، CI یا بسته قرار نگیرد و accuracy بدون برچسب انسانی ادعا نشود. هیچ متن پیامک واقعی برای این آزمون‌ها استفاده نشده است.



سورس: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase34. خروجی: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase34-2026-10-05. فایل CURRENT کنار بسته، head/tree/run دقیق و proofهای JSON را دارد. setup.py و prepare-docs.py یک بار اجرا شده‌اند و روی سورس تغییرکرده دوباره اجرا نشوند. اسنپ‌شات .git ندارد؛ از اتصال GitHub و مقایسهٔ همهٔ blob/mode/bytes استفاده شود. دو pyc تاریخی tracked عین مبنا حفظ و pyc جدید ممنوع است. Android محلی build نشود. متن زیر تاریخچه است و در تعارض، وضعیت بالای این سند مقدم است.

## History through Phase33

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


## تاریخچهٔ مرحله۳۰ — وضعیت جاری بالا مقدم است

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


## تاریخچهٔ مرحله۲۹ — وضعیت جاری بالا مقدم است

# مرحله۲۹ — کپی دقیق توضیح از سابقه

وضعیت: پیاده‌سازی و ثبت سورس؛ آزمون Android/Room/SQLCipher/UI و ساخت APK به درخواست کاربر معلق است. هیچ نتیجه مرحله۲۷ یا تعداد تست‌های تعریف‌شده، تأیید مرحله۲۸/۲۹ نیست.

مبنا e3497f11ce461cbdd8b9f158a911145ea44bc6f6/tree cee0decc6ff356d17d3514c96582c2db25a2ce7c؛۴۲۸blob/mode/بایت از GitHub تأیید و snapshot مرحله۲۸ محفوظ است. کاربر خواسته توضیح قبلی عیناً کپی شود، بدون «مثل تراکنش قبلی»/پیشوند/پسوند.

PersonalCategoryModel اکنون خود تراکنشِ هر رأی را حفظ می‌کند. از نمونه‌های مؤثر دستهٔ برنده که تاریخشان پس از هدف نیست و note غیرخالی دارند، بالاترین وزن انتخاب می‌شود؛ تساوی به‌ترتیب transactionAt جدیدتر، updatedAt جدیدتر و id مرتب‌شده شکسته می‌شود. متن note بدون trim، تغییر فاصله، خط جدید یا پسوند به suggestedReason می‌رود. اگر توضیح معتبر نیست، دسته و confidence باقی می‌مانند و reason خالی است؛ reason قدیمی یا پیشنهادی نمونه به‌جای note کپی نمی‌شود. دسته‌بندی/وزن/آستانه اعتماد تغییر ندارند؛ نمونه‌های آینده فقط برای متن توضیح کنار گذاشته می‌شوند، سیاست موجود رأی دسته تغییر نکرده است.

فرم فعلی note موجود یا suggestedReason را در توضیحات می‌گذارد. updateTransaction اکنون متن برابر با note موجود یا suggestedReason فعلی را عیناً حفظ می‌کند؛ پاکسازی متن تازهٔ واردشده رفتار قبلی دارد. تأیید از اعلان note موجود را مقدم می‌داند؛ حتی note خالیِ صریح را با پیشنهاد جایگزین نمی‌کند. اعتبارسنجی revision و receipt قبلی محفوظ است. این تغییر فقط متن ظاهری نیست؛ suggestedReason ذخیره/ارسال و note تأییدشده همان متن هستند.

۸ آزمون جدید مدل برای متن دقیق/فاصله/خط جدید، وزن، ترتیب پایدار، note خالی، دستهٔ دیگر، آینده/deleted/pending و تفاوت note/reason تعریف شد.۴ آزمون واقعی Room برای تأیید اعلان و ذخیرهٔ فرم و حفظ متن دستی/خالی و۴ معادل دقیق SQLCipher تعریف شدند. assertion قدیمی متن «ماهانه» با assertion دقیق note روی fixture دارای note جایگزین شد؛ assertion دسته/اعتماد حفظ شده است.۹ آزمون ابزار CI محلی pass؛ gate native تمام۳۱۱روش/۲۱کلاس را الزام می‌کند.۸+۴ آزمون تازه Kotlin اجرا نشده‌اند؛ انتظار۶۰۶host و۹۰UI صرفاً تعداد بر اساس مبناست، نه نتیجه build.

schema10/entity/server/sync/backup/payload/پارسر پیامک و main ثابت؛ privateSMS خارج Git/CI/fixtures/ZIP. build فقط self-hosted؛ رانر به درخواست کاربر فعلاً پیگیری نمی‌شود. commit سورس با [skip ci] برای تعویق ساخت ثبت می‌شود؛ بعد از اعلام آمادگی رانر، workflow باید روی آخرین head اجرا و همه مراحل۲۸به‌بعد یکجا تأیید شود. PR45 باز/draft بماند، merge/release/deploy انجام نشده.

## قدم بعدی و باقی‌مانده

قدم بعدی: data+revision+PENDING+intent برای تغییر پیشنهاد اتمی؛ LOCAL_ONLY محفوظ؛ recovery برای transactions با syncStatus=PENDING فاقد marker، بدون replay مالی؛ reopen/rollback/cancellation/no-op/ACK-stale tests. سپس سرریز counters یادگیری، نسخه‌دارکردن الگوی شخصی SMS، submit/listener/checkpoint، profile/lock ordering. پذیرش native/device، install/upgrade/kill/WorkManager/اعلان، navigation/TalkBack/RTL/font/keyboard/theme، staging دوکلاینت با حفظ هر دو نسخه و انتخاب کاربر و release همچنان باقی‌اند. undo پس از restart و parser با corpus برچسب‌خورده بهبودهای مستقل‌اند.

## ادامه برای AI دیگر

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase29؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase29-2026-10-05. setup/implement فقط یک‌بار؛ byte/rawUTF8/CRLF حفظ شود. snapshot مرحله۲۸ را برای build صف‌شده37293403579 تغییر ندهید. عدم وجود kotlinc محلی مانع آزمون Kotlin است؛ Android build محلی انجام نشود. فایل‌های source-manifest/base-manifest/base-tree و PUSH_VERIFICATION مرجع بایت/هویت، CURRENT کنار بسته مرجع وضعیت جدید است. درخواست کپی توضیح پیاده شد ولی هنوز تأیید Android نشده. جدول تفصیلی مراحل پیشین در تاریخچه، با وضعیت جاری این سند خوانده شود.


## تاریخچهٔ مرحله۲۸ — وضعیت جاری بالا مقدم است

# درخواست کاربر — کپی دقیق توضیح تراکنش قبلی

در ModiriatMaliAndroid، وقتی برنامه بر اساس تراکنش قبلی توضیح پیشنهاد می‌کند، متن توضیح همان تراکنش مبنا عیناً کپی شود؛ عبارت عمومی «مثل تراکنش قبلی» یا «مثل N تراکنش تأییدشده قبلی…» جایگزین توضیح نشود و پیشوند/پسوند به متن کپی‌شده افزوده نشود. مثال: توضیح قبلی «قسط مهر» باید همان «قسط مهر» باشد.

این خواسته ثبت شده و هنوز پیاده‌سازی نشده است. همراه قدم بعدی پیشنهادهای مبتنی بر سابقه انجام شود؛ متن واردشدهٔ کاربر بدون مجوز بازنویسی نشود. برای چند نمونهٔ مشابه با توضیح متفاوت، انتخاب تراکنش مبنا باید مشخص و آزموده شود؛ توضیح جدید ساخته نشود. مسیر فعلی تولید عبارت عمومی: app/src/main/java/com/personal/financemanager/data/PersonalCategoryModel.kt، تابع reason. مسیر اعمال suggestion در TransactionRepository.kt نیز بررسی شود تا کپی واقعی فیلد توضیح، صرفاً تغییر برچسب ظاهری نباشد.

ساخت روی runner به درخواست کاربر فعلاً پیگیری نشود. آخرین کد مرحله۲۸ e3497f11ce461cbdd8b9f158a911145ea44bc6f6 است؛ این یادداشت سورس آن build را تغییر نمی‌دهد.


ساخت مرحله۲۸ به درخواست کاربر متوقف در پیگیری است: کاربر اعلام کرد رانر فعلاً متوقف است و خودش آن را درست می‌کند. اجرای37293403579 در آخرین بررسی queued بود؛ اجرای صف لغو نشده است و ممکن است با روشن‌شدن رانر شروع شود. تا درخواست ادامه، وضعیت runner را poll نکنید و آن را تغییر ندهید. کدe3497f11 روی GitHub و۴۲۸blob/mode تأیید شده‌اند؛ نتیجه Android/APK این مرحله هنوز نداریم. بسته source-PENDING-BUILD و هویت آن تاریخیِ همین سورس‌اند؛ این یادداشت جدیدترین تصمیم کاربر است. جدول قدم‌های باقی‌مانده در AI_CONTINUATION_HANDOFF_PENDING_FA.md معتبر است.


# مرحله۲۸ — بازگردانی امن قوانین دسته‌بندی و یادگیری

وضعیت: در انتظار آزمون و ساخت تازه روی self-hosted؛ نتیجه مراحل قبلی پذیرش این تغییر نیست.

مبنا b18dcab77c2fbb472f0698d82a76c26dca03f99b/tree ae056c114387fac28771706ff99227284f69b2f0؛۴۲۲blob/mode از GitHub و بایت محلی تأیید شد. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main c45f1de10418d5e906d49f99e9a2562f3a86a6a7 ثابت.

مشکل: restore(snapshot) قانون می‌توانست بعد از یادگیری/ویرایش/ادغام جدید، نسخه قدیمی را بنویسد. فرم rule قبل از نتیجه بسته می‌شد و حذف قدیمی همیشه پیام موفقیت داشت. scope پیام undo نیز باید callback واقعیِ دیررس ViewModel را پس از پایان coroutine نمایش اول پشتیبانی کند.

اصلاح: LearningRuleUndoReceipt شامل لیست before/after واقعی یک یا دو ردیف با کپی unmodifiable، DB instance، Mutex/consumed داخلی و صرفاً RAM است. saveUserRuleWithUndo(expected full row) و deleteWithUndo(expected) فقط پس از standalone commit رسید می‌دهند؛ raw/owned caller transaction حتی تغییر dispatcher پیش از اثر رد می‌شود. undo همه fields و id و مالکیت natural key را در تمام ردیف‌های همان تغییر کنترل می‌کند؛ server echo کامل مجاز، تغییر جدید/حذف/ادغام ID حتی revision یکسان رد می‌شود. replacement هر دو row را حفظ می‌کند؛ target موجود یا tombstone قبلی در before واقعی ثبت می‌شود. creation undo tombstone می‌کند؛ hard-delete یا resurrect missing نداریم. id/createdAt/matchType/matchValue محفوظ و fields متعلق به تغییر از before برمی‌گردند؛ updatedAt افزایشی تازه و MAX بدون اثر رد می‌شود. consumption فقط پس از commit؛ marker failure rollback کامل و retry ممکن. restore(snapshot) حذف شده؛ plain save/delete/learn/installment برای ترکیب Room باقی‌اند.

رابط واقعی FinanceViewModel، FinanceSmsLabUi و FinanceManagerAppUi به رسید متصل‌اند. helper مشترک LearningRuleEditorDialog و LearningRuleDeletionDialog فرم را تا موفقیت نگه می‌دارند و پیام خطای inline دارند؛ creation/edit/delete همه undo همان receipt می‌دهند. callback دیررس undo در scope زندهٔ parent پیام رد را نمایش می‌دهد. UserRuleDialog scroll قبلی دارد؛ saving دکمه را غیرفعال می‌کند. refresh/scheduling خطادار پس از commit نتیجه مالی را به failed save تبدیل نمی‌کند؛ intent پایدار باقی است و مالی دوباره اجرا نمی‌شود.

۳۲ تست جدید واقعی file-backed Room،۳۲ body SQLCipher native دقیق و۶component helper مشترکِ واقعی تعریف شدند. component callback مصنوعی است و full navigation/ViewModel runtime/TalkBack/device را ثابت نمی‌کند. ۳ قرارداد restore قدیمی مرحله۲۷ در host/native به receipt مهاجرت کردند؛ contractهای rollback حفظ شدند. gate native اجباری۳۰۷/۲۱؛۹CI محلی pass شده، نتیجه Android این ساخت هنوز در انتظار runner. schema10/entity/server/sync/backup/payload/budget/wealth/goal تغییر ندارد. privateSMS خارج Git/CI/fixture/بسته؛ main/merge/release/deploy/runneradmin تغییر نکند.

## قدم‌های دقیق باقی‌مانده پس از این مرحله

این فهرست معیار تکمیل دارد؛ شمارش قدم‌ها وعده تعداد commit یا زمان نیست. اجرای device/staging بدون محیط مناسب پذیرفته نمی‌شود.

| اولویت | کار باقی‌مانده | معیار تمام‌شدن / وابستگی |
|---|---|---|
|۱|Suggestion writes و legacy PENDING|refreshPendingSuggestions/suggestFromHistoryIfUnpaired: data+revision+PENDING+intent در transaction، LOCAL_ONLY محفوظ؛ startup برای داده قدیمی فاقد marker، بدون replay مالی. تست reopen/rollback/قطع عملیات و عدم تکرار.|
|۲|حدود شمارنده‌های یادگیری|confirmations/corrections از Int.MAX_VALUE سرریز نکنند؛ policy رد/اشباع مشخص و تست boundary با intent اتمی.|
|۳|ویرایش/حذف/undo الگوهای شخصی SMS|SmsPatternRepository هنوز save بدون expected، hard-delete و restore snapshot دارد؛ guard نسخه/رسید، جلوگیری از resurrect و رابط truthful با تست. الگوها local-only هستند.|
|۴|زمان‌بندی مقاوم به گیرکردن|submit/addListener و checkpoint قبل از IO ممکن است blocking باشند؛ deadline و خروجی فوری بدون قفل/UI طولانی، eventهای قدیمی رد، تست callback دیررس و شکست storage.|
|۵|تعویض profile و ترتیب قفل‌ها|startup recovery/receipt/worker در تغییر profile و DB، reset/session/lock order؛ stress cancellation/deadlock و marker نسل جاری حفظ شود.|
|۶|اجرای native و پذیرش دستگاه|رفع KVM توسط مدیر محیط یا دستگاه آزمایشی؛۳۰۷ روش فعلی باید واقعاً اجرا شوند. سپس نصب/ارتقا schema10 و SQLCipher، kill/restart، WorkManager/اعلان و undo پایدار حذف تراکنش. دسترسی runneradmin در این کار نداریم.|
|۷|پذیرش رابط واقعی|navigation کامل، TalkBack، RTL،فونت بزرگ،کیبورد،dark/light و خطا/undo روی دستگاه؛ screenshot به تنهایی پذیرش نیست.|
|۸|آزمون دوکلاینت و سرور آزمایشی|تغییر هم‌زمان،offline/reconnect،delete/undo/conflict و حفظ هر دو نسخه با انتخاب کاربر؛ backup/restore و تغییر profile در staging. فعلاً دستگاه/آدرس staging نداریم.|
|۹|بستن انتشار|پس از gates بالا: PR45 از draft، review/merge با مجوز، signing/release/rollback و گزارش پذیرش؛ main/deploy در مراحل فعلی انجام نشده.|
|بهبود مستقل|Undo پس از restart|رسید edit تراکنش/بودجه/دارایی/هدف/قانون RAM است؛ persistence جدا با طراحی retention و سازگاری schema/backup لازم است. حذف تراکنش journal پایدار دارد؛ بقیه را پایدار ننامید.|
|بهبود مستقل|ارزیابی parser و ثبات شواهد بصری|corpusSMS خصوصی با برچسب انسانی برای precision/recall بانک‌ها؛ accuracy بی‌برچسب ممنوع. clock ثابت screenshotهای نسبی امروز/دیروز و تست مستقل date labels.|

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase28؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase28-2026-10-05. setup/implement/connect-ui/migrate-tests/prepare-native یک‌بار اجرا شده‌اند و روی modified source دوباره اجرا نشوند. GitHub plugin/nonforce/fresh parent/refreadback/allblobmode؛ UTF8/CRLF/schema بدون newline حفظ شود. Android build فقط self-hosted Linux/x64؛ KVM errno13 را اجرای native ندانید. FetchArtifact exit0 سپس digest/CRC/checksum؛ signed URL ثبت نشود. XML و APK واقعی و CURRENT مرجع نتایج جاری‌اند؛ تاریخچه زیر مقدم نیست.

## وضعیت زندهٔ تحویل مرحله۲۸ — در انتظار runner

کد push شده: e3497f11ce461cbdd8b9f158a911145ea44bc6f6؛ tree cee0decc6ff356d17d3514c96582c2db25a2ce7c. fresh ref و همه۴۲۸ blob/mode/بایت تأیید شدند؛ main ثابت و PR45 باز/draft. build https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37293403579 و job111708900316 هنوز queued است و step/log ندارد. APK مرحله۲۸ ساخته/تحویل نشده؛ انتظار۵۹۴host/۹۰UI/۳۰۷native تعریف آزمون است، نتیجه نیست. ۹CI محلی pass؛ مراحل۲۷ معیار پذیرش این تغییر نیستند. وضعیت online/offline runner از connector قابل خواندن نبود (endpoint runners پشتیبانی نمی‌شود)؛ queued را offline قطعی ننامید.

برای ادامه ابتدا وضعیت همین run را بخوانید. اگر build خطا داشت، log واقعی، اصلاح و push غیر force با parent تازه، و run تازه ثبت شود. اگر build/UI موفق و فقط KVMerrno13 بود، artifactها را پس از exit0 downloader کنترل کنید؛ prepare/delivery helpers آماده‌اند. current-build-identity.json هویت جاری، build-source-manifest.json بایت مبنا و github-build-source-tree.json درخت تأییدشده‌اند. verify-apk-artifact/identities/performance/native-compiled/diagnostics/visual/contract/production-dex سپس equivalence و بازبینی مستقیم تصاویر؛ finalize-docs فقط پس از proof واقعی، push۳سند نهایی، fulltree readback، make-final-proof/package-phase28/verify-delivery/finish-delivery. finalize-docs.py برای مسیر فعلیِ KVMerrno13 gated است؛ اگر native واقعاً اجرا شد، شواهد آن را بخوانید و gate/doc را مطابق نتیجه واقعی اصلاح کنید، نتیجه را به صفر مجبور نکنید. helperهای setup/implement/connect-ui/migrate-tests دوباره اجرا نشوند. فایل pending sourceZIP صرفاً سورس فعلی است و تحویل تأییدشده APK نیست.

خطاهای ابزار این نوبت: خواندن اولیه یک متن با encoding پیش‌فرض Windows و نام اشتباه android.yml؛ فقط مسیر/UTF8 اصلاح شد. workflow صحیح android-self-hosted.yml است؛ سورس فارسی آسیب ندیده. admin runner/مجوز KVM تغییر داده نشده.


GitHub source head 3d3781c07d1531c153d8279ea313402e97a1e53b/tree b6e9e483af5f07043d5b9462c724dac4f165f298; all 429 blobs/modes/bytes verified. Android build/tests deferred; source delivery only. No APK for this phase.


GitHub source head 929a4bbdcd331af5c1551324852bee636d03f587/tree 200edc8d1d367b6a311290a4a6dc04c2e462eb15; all 433 blobs/modes/bytes verified. Android build/tests deferred; source delivery only. No APK for this phase.
