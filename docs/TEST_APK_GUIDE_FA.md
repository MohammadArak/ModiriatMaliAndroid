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

# نسخهٔ آزمایشی — وضعیت مرحله۳۱

برای مراحل۲۸تا۳۱ APK تازهٔ تأییدشده نداریم؛ runner به درخواست کاربر فعلاً پیگیری نمی‌شود. کد جاری توضیح قبلی را عیناً کپی و note دستی را حفظ می‌کند؛ پیشنهاد و نیاز به ارسال با هم ذخیره می‌شوند، ارسال قدیمی بدون تکرار مالی بازیابی می‌شود، و شمارندهٔ یادگیری در سقف عدد منفی نمی‌شود.

۹CI محلی مرحله۳۱ pass؛۱۴actualSQL محلی مرحله۳۰ pass با query/schema ثابت، اما Kotlin/Room/SQLCipher/UI/device تغییرهای جاری هنوز اجرا نشده‌اند. بعد از آماده‌شدن runner، آخرین head شاخه باید ساخته و APK/امضا/تصاویر/نصب و آزمون‌ها تأیید شود. PR45draft؛ release انجام نشده. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنار sourceZIP کارهای انجام‌شده، باقی‌مانده، هویت گیت و خطاها را دارد؛ privateSMS در خروجی نیست.
