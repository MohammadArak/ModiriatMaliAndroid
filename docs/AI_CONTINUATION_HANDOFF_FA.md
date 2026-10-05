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
