# مرحلهٔ۱۱ — انتخاب نمایش محلی، 2026-10-03

سورس جاری ModiriatMaliAndroid-fixes-phase11 و خروجی ModiriatMaliAndroid-phase11-2026-10-03 است. مبنا head=b64299e20cce52c5588a9f8216cb5428da06f1d3 و tree=7297c38ed98768edd3d54ae20645a8d39dcda671. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main=c45f1de10418d5e906d49f99e9a2562f3a86a6a7 تغییر نکند. پوش هر مرحله مجاز است، با parent زنده، nonforce و تطبیق همه blob/mode. merge/release/deploy مجاز نیست.

نمایش کامل پیش‌فرض است؛ انتخاب فشرده فقط ردیف‌های فهرست تراکنش‌ها را تغییر می‌دهد. مبلغ کامل، واحد، پنهان‌سازی، وضعیت منتظر تأیید، جزئیات، حذف و تأیید صریح حفظ می‌شوند. صفحه باریک، فونت درشت یا مبلغ طولانی چیدمان عمودی دارد. شش بخش حساب‌ها/بودجه/پرداخت‌های پیش رو/اقساط/اهداف/آخرین تراکنش‌ها مستقل جمع می‌شوند؛ اقدام جداگانه بخش در حالت جمع هم باقی است. هشدارها، بنر بررسی و محدودهٔ گزارش قابل جمع نیستند. ترجیحات finance_display فقط bool و نام بخش‌هاست، محلی و بدون داده مالی/متنSMS؛ خواندن نوع خراب یا نام ناشناخته به حالت امن برمی‌گردد. scope و محاسبات، DB/schema10/parser/sync/server تغییر نکرده‌اند.

این سند هنگام آماده‌سازی ثبت شده؛ اجرای جاری و APK هنوز تأیید نشده‌اند. پس از ساخت، فایل CURRENT کنار APK و مدارک validation-status/git-push-verification مرجع نتیجهٔ نهایی باشند. برنامهٔ بررسی: ۶ آزمون مستقل تنظیمات +۳ Robolectric ترجیحات، ۸ تصویر/تعامل تازه با داده مصنوعی، اجرای همه آزمون‌های پیشین و بررسی واقعی تصاویر. تعداد نهایی از XML خوانده شود. آزمون native نیازمند KVM runner است؛ مرحله۱۰ ۳۴ آزمون/۶کلاس کامپایل و اجرا۰ بود، نتیجهٔ جدید باید تازه خوانده شود. gate حذف نشود و تغییر میزبان از این نشست انجام نشود.

باقی‌مانده: رفع دسترسی KVM توسط مدیر میزبان و اجرای native؛ آزمون دوگوشی و پذیرش فونت/RTL/TalkBack/سوییپ/بازگشت برنامه؛ سنجش DB/import/UI واقعی؛ برچسب انسانی و ارزیابی جداگانه پیامک؛ backup و ارتقای هماهنگ server1.6.0/client پیش از تصمیم انتشار. corpus و گزارش خصوصی وارد Git/CI/fixture/بسته نشوند. خطاها و اصلاحات اجرای جاری در همین سند پس از بررسی تکمیل می‌شوند. بخش‌های پایین تاریخی‌اند.

# نتیجهٔ مرحلهٔ۱۰ — صف پایدار پیامک و بازگردانی حذف، 2026-10-03

سورس جاری `ModiriatMaliAndroid-fixes-phase10` و خروجی `ModiriatMaliAndroid-phase10-2026-10-03` است. commit ساخت `86d78e30dfbd1098717e75dcc6fd3a4be2f1f51e`، tree `6ef174ec229feff70badc55f6ba0adaf8a9a01e8`، شاخه `codex/financial-integrity-2026-09-30` و PR45. سورس۳۴۰فایل دارد؛ همهٔblob/mode با GitHub تطبیق شدند. پس از ساخت فقط سه سند نهایی تغییر می‌کنند؛ head/tree نهایی و برابری۳۳۷فایل دیگر با سورس ساخت در `git-push-verification.json` کنار بسته ثبت می‌شود. main `c45f1de10418d5e906d49f99e9a2562f3a86a6a7` تغییر نکند؛ PR باز/draft است، merge/release/deploy انجام نشده و مجوز ندارد. پوش هر مرحله مجوز کاربر دارد؛ parent زنده، nonforce، readback و تطبیق همهٔhash/mode لازم‌اند. فایل CURRENT کنارAPK و راهنمای TEST_APK_GUIDE_CURRENT از snapshotزمانساخت تازه‌تر و مرجع ادامه‌اند.

کار انجام‌شده: پیامک مالی ناشناختهٔ دریافت‌شده یا واردشده در صف محلی SQLCipher باقی می‌ماند؛ گزارش/پیش‌نمایش صف را تغییر نمی‌دهند. بخش «ذخیره‌شده‌ها» آزمایشگاه ابتدا۱۰۰مورد می‌خواند و امکان ساخت الگو، بررسی دوبارهٔ صریح با الگوی فعلی و حذف با تأیید دارد. ساخت الگو خودکار تراکنش نمی‌سازد. مسیر retry همان شناسهٔ اصلی/قدیمی و tombstone را بررسی می‌کند؛ پیام شناخته‌شده نیازمند تأیید کاربر است. حذف/حل مورد، متن صف را پاک و شناسه را برای جلوگیری از بازگشت نگه می‌دارد. نگهداری متن و انقضا رعایت شده، متن پاک‌شده با reimport دوباره ذخیره نمی‌شود و بدون متن retry/الگو غیرفعال است. صف و رسید وارد sync/CSV/پشتیبان نمی‌شوند؛ restore هر دو جدول را اتمیک پاک می‌کند.

آخرین حذف تکراری همراه هش همهٔmetadata و شناسهٔ حذف‌شده در همان تراکنش حذف ذخیره می‌شود؛ متن دیگری در رسید وجود ندارد. مشاهده‌گر Room پس از شروع مجدد هم رسید معتبر را می‌خواند. ACK تغییر syncStatus مجاز است؛ ویرایش مالی، زمان، هویت یا پاک‌شدن متن اجازهٔ undo نمی‌دهد. undo موفق رسید را اتمیک مصرف می‌کند؛ رسید قدیمی نمی‌تواند حذف جدید را بازگرداند. حفظ هر دو نسخهٔ هم‌زمان همچنان انتخاب کاربر است.

Room10 و migration9→10 فقط دو جدول و ایندکس محلی اضافه می‌کنند؛ هر هشت تعریف مالی schema9 در خروجی schema10 عیناً یکسان‌اند. فایل10.json دقیقاً از KSP self-hosted گرفته شد؛ SHA256 `8b7fa39e220d7999a3e1cd24a1743b4553df24eff55bcecb1350fc04e8b3f833` و identityHash `a39222ae13b19d0b7943c34825721e1e`. کنترل schema ثبت‌شده در اجرای نهایی گذشت؛ مهاجرت واقعی روی دستگاه هنوز تأیید نشده است. backup نسخه‌های۸تا۱۰ پشتیبانی می‌شود و متن ندارد. parser بانکی، قرارداد sync و سرور در مرحله۱۰ تغییر نکردند.

[run 37135754406](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37135754406) روی self-hosted[linux,x64]:۲۳۸unit در۴۹کلاس،۴۸server،۸ابزارCI و۲۶تصویر/تعامل در۴کلاس بدون failure/error/skip موفق‌اند.۱۳۰آزمون محلی زیرمجموعهٔ۲۳۸هستند، جمع نشوند. KotlinDebug/Release، Room/KSP، lintRelease، schema و app/testAPK موفق‌اند. digestهایGitHub، CRC/memberchecksums، BUILD_ID، package و امضایv2/debug/sharedcert تأیید شدند. نام تمام۳۴native در۶کلاس در DEX APKtest نیز تأیید شد؛ کامپایل به معنی اجرا نیست.۱۸PNG با بازبینی قبلی عیناً برابرند؛۸جدید/تغییریافته تازه بررسی بصری شدند. دادهٔ CI مصنوعی است؛ پذیرش کامل صفحهٔ آزمایشگاه/گوشی و TalkBack اثبات نشده است. شش benchmark۲۰هزاررکورد و گزارش تازهٔ KVM در artifact بررسی شدند؛ این‌ها اندازه‌گیری SQLCipher/ContentResolver/صف روی گوشی نیستند.

APK SHA256 `5fa99325d44216eb9107ae7ee1833faf453287ea9ab79dfe91b21e31bb628e04`؛ APKtest `fd60ed4f0809291329c6fbab5a02a4d747252ddb35c0ec4dc3b730d5815fa3ea`. package `com.personal.financemanager.experimental`،2.6.0-test/code27/min26/target36/compile37 و Room10؛ امضایdebugcert `1ef3491df1a3c78e9175968bdf44094d6e011aa50045d8d4bebe928b71094f75` با مرحله۹ یکسان است. APK کنار برنامهٔ اصلی فضای مستقل دارد. artifactهایAPK/visual/diagnostics به‌ترتیب11278092949/11278543574/11278082947؛ نسخهٔCURRENTکنارAPK و ZIPdelivery مرجع نهایی‌اند.

نتیجهٔ کلی workflow failure فقط به gateKVM مربوط است؛۳۴native/۶کلاس کامپایل اما اجرا۰و deviceAcceptance=False. گزارش تازه: permission_denied/errno13، deviceMode0660، gid993، CPUvirtualization و module موجود. مدیر میزبان باید دسترسی کاربر واقعی سرویس runner به `/dev/kvm` را اصلاح و سپس همهٔ۳۴native را اجرا کند. از این نشست تغییر گروه،chmod،sudo،module یاrestart میزبان انجام نشده است. gate را حذف/ضعیف نکنید؛ موفقیت probe جای اجرای native نیست.

خطاها/نکات ادامه: نمونهٔ مصنوعی اولیه با «پرداخت» توسط parser شناخته می‌شد؛ fixture به «شناسه پیگیری» اصلاح شد و دو آزمون مستقل حالت ناشناخته/الگوی صریح گذشتند، parser تغییر نکرد. اجرای37135146354 ساخت و۲۳۸unit را گذراند اما schema10 هنوز ثبت نبود؛ فایل خروجی همان run با digest/CRC استخراج و ثبت شد، اجرای نهایی schema را گذراند. محدودیتSDKمحلی را با ادعای اجرای native جبران نکنید. ابزار ارسال tree با `read_bytes().decode` CRLF را حفظ کند؛ read_text برای محتوای blob باعث تغییرhash می‌شود. snapshotداخلartifact ممکن است شمار آزمون/Room قدیمی داشته باشد؛ CURRENT مقدم است. benchmarkخروجی هرTesttask و fresh-timing مرحله۹ حفظ شده است.

مراحل باقی‌مانده:۱) اصلاح مجوزKVM توسط مدیر میزبان و اجرای واقعی۳۴native شامل SQLCipher، restart، retry، concurrency، migration و sync؛۲) پذیرش گوشی و دو دستگاه: reimportملت، توقف/لغو، unknownqueue، حذف/undo پس از restart/ACK/ویرایش، privacy/retention، restore،lostACK،paging،اقساط و تعارض با حفظ هر دو نسخه؛۳) برچسب انسانی و ارزیابی مستقل corpus محلی، بدون ادعایtrain یا accuracy تا داشتن groundtruth؛۴) اندازه‌گیری واقعی DB/واردکردن/UI و رشد صف/تاریخچه روی گوشی؛۵) داشبورد جمع‌شونده، نمایش فشردهٔفهرست، TalkBack،RTL/فونت بزرگ کامل و آزمون مسیر کل آزمایشگاه؛۶) بررسی هماهنگ server1.6.0/client و تصمیم انتشار/code جدید وbackup بعد از پذیرش. ورود چندکاربرهٔسرور، آرشیو تعارض و اتصال دستی context مراحل بعدند. فایلSMSواقعی/گزارش خصوصی محلی‌اند، در سورس/گیت/بسته/CI نیستند. بخش‌های پایین تاریخی‌اند؛ صف/undo و تعداد قدیمی مرحله۹ را وضعیت جاری ندانید.

---
# نتیجهٔ نهایی مرحلهٔ۹ — سرعت تاریخچهٔ بزرگ، 2026-10-03

سورس جاری `ModiriatMaliAndroid-fixes-phase9` و خروجی `ModiriatMaliAndroid-phase9-2026-10-03` است. commit ساخت `8075586a0bee6eb15279edd4e0bb899f40120c00`، tree `1ff0cc0967adfcc0d1c238b14ca396b6b556a1a0`، شاخه codex/financial-integrity-2026-09-30 و PR45. تمام۳۳۰blob/mode و ref پس از پوش تطبیق شدند؛ پس از ساخت فقط دو سند نهایی تغییر می‌کنند. head/tree نهایی و برابری۳۲۸فایل دیگر با سورس ساخت در git-push-verification.json کنار بسته ثبت می‌شود. main c45f1de10418d5e906d49f99e9a2562f3a86a6a7 تغییر نکرده؛ PR باز/draft است و merge/release/deploy انجام نشده‌اند. فایلCURRENT کنارAPK از snapshotداخلartifact جدیدتر است و مرجع ادامه است.

دو گلوگاه محاسباتی رفع شدند: هزینهٔ غیرعادی از حافظهٔ محدود۱۲مبلغ پذیرنده/۲۴مبلغ دسته با انتشار گروه زمان مساوی پس از بررسی استفاده می‌کند؛ تطبیق انتقال از پنجرهٔ مرتب ±۱۰دقیقه و مبلغ/حساب محاسبه‌شده استفاده می‌کند. رفتار مالی، میانه، ابهام و کارمزد با الگوریتم ثابت مرحله۸ مقایسه شد. در شش سناریوی۲۰هزاررکورد، SHA256 خروجی قبل/بعد یکسان است. محلی JVM: گزارش متراکم حدود29985→141ms،۱۰هزار انتقال7991→85ms، گزارش چهار سالهALL581→93ms وCONFIRMED302→80ms. پیش‌نمایشSMS وduplicate تغییر نکردند. این اعداد سنجش SQLCipher/ContentResolver/UI روی گوشی یا دقت corpus نیستند؛ دادهٔ همهٔ سناریوها مصنوعی است.

[run 37132346987](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37132346987) روی self-hosted[linux,x64]:۲۳۰unit در۴۷کلاس،۴۸server،۸meta ابزارCI و۲۲تصویر/تعامل در۳کلاس موفق‌اند.۱۲۲آزمون محلی زیرمجموعهٔunit هستند، با۲۳۰جمع نشوند. KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دوAPK موفق‌اند. XMLها، digestGitHub، CRC/memberchecksums، BUILD_ID، package و امضایdebug/sharedcert تأیید شدند. وضعیت تصاویر در visual-equivalence-verification-8075586a.json و validation-status.json ثبت است. این تصاویر پذیرش کامل گوشی نیستند. APKsha256=`2a5673536d4f16b5ba4c70f75dab8edf38e4cc8cab7f3d0d532ff226d7fe55f6`، package=com.personal.financemanager.experimental،2.6.0-test/code27/min26؛ APKtestsha256=`f41a6915aad69bece1e75f3c5bdeea8d654497ecb9a5e78e3a7c4367cbaa6d6f`.

نتیجهٔ کلی workflow failure، فقط gateKVM؛۲۱native در۵کلاس کامپایل شده اما اجرا۰وپذیرشFalse است. گزارش تازهٔ runner: `/dev/kvm` یک character device باmode0660وgid993 است؛ پشتیبانیCPU وmodule موجودند، اما بازکردن توسط کاربرسرویس errno13/permission_denied می‌دهد. API در این حالت بررسی‌پذیر نیست؛ برنامهٔ Android شکست ساخت ندارد. مدیر میزبان باید مجوز کاربرواقعی سرویس runner به گروه همانdevice و در صورت نیاز راه‌اندازی مجدد سرویس پس از اصلاح را بررسی کند. از این نشست تغییرگروه، chmod،sudo،module یاrestart روی میزبان انجام نشده است. gate را حذف نکنید؛ موفقیت probe نیز جای اجرای۲۱native را نمی‌گیرد.

خطاهای رفع‌شده: اجرای اول، پیام خطای شبیه‌سازی‌شدهٔ تستKVM را رویstdout می‌نوشت و بهannotation تبدیل می‌شد؛ خروجی آن تست اکنون captureمی‌شود. اجرای37131561636 تمامunit/build/schema را گذراند اما در بسته‌بندی گزارشsynthetic benchmark شکست خورد، چون testازcache برمی‌گشت و فایلJSON یک outputشناخته‌شده نبود. گزارش اکنون outputرسمی مستقل هرTesttask است و unitهای شاملbenchmark برای زمان‌گیری تازه ازcache/uptodate استفاده نمی‌کنند. اجرای نهایی فایل واقعی و checksum را همراهAPK دارد. اجراهای پیشین تاریخی‌اند؛ رسید نهایی مبنا باشد. برای Gitpayload ازread_bytes.decode استفاده کنید تاCRLF تغییر نکند؛CLIauth قدیمی نامعتبر است وGitHubplugin کارمی‌کند.

باقی‌مانده به ترتیب: اصلاح دسترسیKVM و۲۱native، پذیرش دوگوشی(reimportملت/توقف/concurrentedit/lostACK/restore/paging/اقساط/undoپس ازsync)، سنجشDB/import/UIواقعی وscope روی گوشی؛ صف دائمی ناشناخته‌ها وundoپس ازrestart، برچسب انسانی/ارزیابی مستقل، داشبورد جمع‌شونده/فهرست فشرده/TalkBack/RTL؛ سپسbackup و ارتقای هماهنگserver1.6.0/client و تصمیم انتشار. چندکاربری سرور، آرشیو تعارض، رشد تاریخچه و اتصال دستیcontext آینده‌اند. keep-both دستگاهی است؛undo/reportScope نشستVM وunknownsamples تا۱۶۰درحافظه‌اند. DB/schema/parser/sync/server/UI این مرحله تغییر نکردند. corpusخام/گزارش خصوصی واردGit/CI/fixture/بسته نشوند. سورس/ZIPهای مراحل۸وپیشین دست‌نخورده و تاریخی‌اند. پوش هرمرحله مجاز است، باparent/refزنده/non-force/تطبیقهمهblob/mode. بخش‌های پایین تاریخی‌اند.

---
# مرجع مرحلهٔ۹ — سرعت تاریخچهٔ بزرگ، 2026-10-03

سورس جاری `ModiriatMaliAndroid-fixes-phase9` و خروجی `ModiriatMaliAndroid-phase9-2026-10-03` است. شاخهٔ `codex/financial-integrity-2026-09-30` و PR45 ادامه یابد. base مرحله۸ head `24aa6e5a54d75c167936bb99263eb28f9fbfc146` و tree `909784667232aff859ad2a7e0de44a29808af137`؛ تمام ۳۲۴ blob/mode با GitHub زنده پیش از کپی تطبیق شدند. main `c45f1de10418d5e906d49f99e9a2562f3a86a6a7` تغییر نکند. پوش هر مرحله مجوز دارد؛ parent/ref زنده، non-force و بازخوانی تمام blob/mode لازم‌اند. CLI احراز هویت قابل اتکا نیست؛ GitHub plugin استفاده شود.

گلوگاه بازپیمایش کامل سابقهٔ هزینه‌های غیرعادی با حافظهٔ محدود ۱۲ مبلغ پذیرنده/۲۴ مبلغ دسته رفع شد؛ گروه هم‌زمان فقط پس از بررسی وارد سابقه می‌شود. تطبیق انتقال بین حساب‌ها از پنجرهٔ زمانی دو اشاره‌گر و مقدار/حساب از قبل محاسبه‌شده استفاده می‌کند. قواعد مالی و ابهام حفظ شده‌اند؛ داده، DB/schema/parser/sync/server/UI تغییر نکرده‌اند. سرور خصوصی یا پیامک واقعی دست نخورده است. PHASE9_LARGE_HISTORY_PERFORMANCE_FA.md رفتار، شواهد و حدود را توضیح می‌دهد.

شش سناریوی ۲۰هزار رکورد مصنوعی قبل/بعد: SHA256 تمام خروجی‌ها یکسان؛ گزارش متراکم حدود 29985→141ms و ۱۰هزار انتقال 7991→85ms روی JVM محلی. گزارش چهار ساله ALL حدود 581→93ms و CONFIRMED حدود 302→80ms. import preview حدود ۱s و duplicate حدود ۴۵ms؛ این دو تغییر نکرده‌اند. ۱۲۲ آزمون محلی موفق (زیرمجموعهٔ unit) و ۸ آزمون ابزار CI موفق‌اند. فایل‌های benchmark-baseline/optimized/comparison.json کنار خروجی شواهد محلی‌اند. این اعداد پذیرش گوشی، SQLCipher، درج DB یا دقت corpus واقعی نیستند.

CI همان [self-hosted, linux, x64] است؛ گزارش synthetic benchmark و KVM کنار artifact منتشر می‌شوند. تشخیص KVM فقط read-only، بدون sudo/module/chmod/group/VM، با تفکیک missing_device/permission_denied/kvm_api_failed/API است؛ موفقیت API آزمون native را تأیید نمی‌کند. gate الزامی ۲۱ آزمون در۵کلاس تضعیف نشده. ساخت جدید، APK/تصویر/XML و وضعیت واقعی KVM پس از پوش ثبت شوند؛ هنوز پذیرش دستگاهی تأیید نیست. برای ساخت authoritative سراغ runner دیگری نروید.

باقی‌مانده: رفع مانع KVM از گزارش تازه و اجرای۲۱native، پذیرش دوگوشی (ملت/تکرارimport/توقف/concurrent edit/lostACK/restore/paging/اقساط/undoپس ازsync)، سنجش import/DB/UI روی گوشی و scope با تاریخچهٔ بزرگ؛ صف دائمی ناشناخته‌ها و undoپس ازrestart، برچسب انسانی و ارزیابی مستقل، داشبورد جمع‌شونده/فهرست فشرده/TalkBack/RTL؛ سپس backup و ارتقای هماهنگ server1.6.0/client و تصمیم انتشار. merge/release/deploy مجوز و پذیرش جداگانه می‌خواهد و انجام نشده است. keep-both دستگاهی، undo و reportScope فعلاً نشست VM، نمونهٔ ناشناخته تا۱۶۰درحافظه‌اند. raw SMS/گزارش مالی هرگز Git/CI/fixture یا بستهٔ عمومی نشوند. وضعیت و شمار بخش‌های پایین تاریخی‌اند.

---
# نتیجهٔ نهایی مرحلهٔ۸ — وضوح اعداد و تحویل 2026-10-03

خالص جریان مالی ماه، آخرین ماندهٔ پیامک حساب‌ها با تاریخ/زمان کامل، و برآورد روزانه با مبنای محاسبه از هم جدا شدند. انتخاب مشترک همهٔ ثبت‌شده‌ها/فقط تأییدشده‌ها در خانه و گزارش‌ها فقط خواندنی است؛ تغییر داده/DB/schema/sync/server انجام نشده. مبنای اعداد گزارش، دسته‌ها، روند، پیش‌بینی و تطبیق انتقال داخلی همگی همان scope هستند. یک طرف تأییدنشده نمی‌تواند انتقال داخلی تازه در گزارش تأییدشده‌ها ایجاد کند. آخرین ماندهٔ حساب‌ها/دارایی/اهداف/اقساط/فهرست اصلی/ویجت مبنای قبلی دارند؛ انتخاب گزارش در نشست VM حفظ می‌شود، نه ترجیح دائمی. پیامک و گزارش خصوصی وارد Git/CI/fixture نشده‌اند؛ corpus واقعی دوباره تحلیل یا ML آموزش داده نشده است.

کارت خانه در عرض320dp/قلم1.5و2 اعداد کامل را می‌شکند؛ عنوان‌ها، فرض‌های برآورد و پرداخت‌های پیش‌بینی‌شده روشن‌اند. جمع آخرین مانده‌ها با هشدار زمان‌های متفاوت و موجودی غیرزنده آمده است. ویجت «برآورد روزانه از خالص ماه» را می‌گوید و در حالت مخفی، عنوان و footer وضعیت درآمد/کسری را افشا نمی‌کنند. هدف لمس همگام‌سازی48dp است. فهرست فشرده و داشبورد جمع‌شونده هنوز پیاده نشده‌اند.

codehead ساخت `2b5a72ceab274daa08109c8bf37c75a5746c6d99`، tree `161f9e2b0782cb6641dcf0b82ea6cd072ce9f56c`، شاخه codex/financial-integrity-2026-09-30؛324blob/mode و ref پس از پوش تطبیق شدند. پس از ساخت فقط دو سند نهایی تغییر می‌کنند؛ head/tree نهایی و برابری همهٔ فایل‌های غیرمستند با APK در git-push-verification.json ثبت می‌شود. mainc45f1de10418d5e906d49f99e9a2562f3a86a6a7 تغییر نکند و PR45 باز/draft است؛ merge/release/deploy انجام نشده‌اند.

[run37124821487](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37124821487):223unit در45کلاس،48server و2meta-gate موفق؛22screenshot/interaction در3کلاس و22PNG واقعی با دادهٔ مصنوعی بررسی شدند. KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دوAPK موفق‌اند. XMLها، digestGitHub، CRC/checksumها، BUILD_ID، package و امضایdebug/sharedcert کنترل شدند.115آزمون محلی زیرمجموعهٔunit هستند، با223جمع نشوند. تصاویر پذیرش کامل روی گوشی نیستند. native0از21 اجرا؛ نتیجهٔ کلی runfailure؛ Required native tests cannot run: /dev/kvm is not usable; device acceptance remains unverified..

APK برنامهSHA256=`f5301e338fb0e002265585caadba7eb7ab485ecae00a6856a0f4867b52e5cf8a`؛ package=com.personal.financemanager.experimental،2.6.0-test/code27/min26. APKinstrumentationSHA256=`f41a6915aad69bece1e75f3c5bdeea8d654497ecb9a5e78e3a7c4367cbaa6d6f`؛ فقط کامپایل‌شدن اجرای21native را اثبات نمی‌کند. APK و sourceZIP جدید،22PNG/نتایجXML/manifest/رسید/patch دقیق ازphase7 و این handoff در بستهٔphase8-delivery هستند. فایلCURRENTکنارAPK از snapshotزمانbuild تازه‌تر است؛ ZIPهای قبلی تاریخی و دست‌نخورده‌اند.

خطاهای رفع‌شده: اجرای اولیه37122607211 ساخت/unit را گذراند ولی سه تست تصویر شکست خوردند؛ دو assertion متن کامل را به‌اشتباه با مقدار جزئی مقایسه می‌کردند و به برابری کامل اصلاح شدند، محدودیت دوخطی مبلغ گزارش نیز در قلم بزرگ رفع شد و assertعدمoverflow حفظ شد. یک tree پیش از commit به علت تبدیل ناخواستهCRLF در read_text با hash رد شد؛ payload با read_bytes.decode ساخته و همهٔhash/mode دوباره تأیید شدند. دستورهای کوتاهPython با نقل‌قول تو‌در‌تو مناسبPowerShell نیستند؛ برای متن چندخطی فایلUTF8بسازید. KVMمانع محیطی باقی است، نه خطای ساختAPK؛ gate را تضعیف نکنید.

باقی‌مانده به ترتیب: KVM/اجرای21native و پذیرش دوگوشی (reimportملت، توقف، concurrent edit، lostACK، restore، paging، اقساط وundoپس ازsync)، benchmark20هزارSMS/چندسال و انتخاب scope، صف دائمی ناشناخته‌ها/undoپس ازبستن برنامه، برچسب انسانی/ارزیابی مستقل corpus، داشبورد جمع‌شونده/فهرست فشرده/TalkBack و RTL/device کامل؛ سپس تصمیم انتشار/code جدید،backup و ارتقای هماهنگserver1.6.0/client. ورود چندکاربرهٔسرور/آرشیو تعارض/مدیریت رشد تاریخچه/اتصال دستیcontext مراحل آینده‌اند. مجوزپوش هرمرحله موجود است؛ parent/ref زنده، nonforce و readback/تمامhash/mode الزامی‌اند. سورس جاری ModiriatMaliAndroid-fixes-phase8 و خروجی ModiriatMaliAndroid-phase8-2026-10-03 هستند. بخش‌های پایین تاریخی‌اند؛ وضعیت «درانتظار» و شمار قدیمی را جاری فرض نکنید.

---
# مرجع مرحلهٔ۸ — وضوح اعداد خانه و گزارش‌ها، 2026-10-03

سورس جاری ModiriatMaliAndroid-fixes-phase8 و خروجی ModiriatMaliAndroid-phase8-2026-10-03 هستند. شاخه codex/financial-integrity-2026-09-30 و PR45 ادامه یابد. base زنده head0ff269ef8b55358812d06d51372cd8af7047a338/tree2cd8181b5e047418f9a8c6802365c98fba4b057d؛ تمام319blob/mode پیش از کپی تأیید شدند. mainc45f1de10418d5e906d49f99e9a2562f3a86a6a7 تغییر نکند. پوش هر مرحله مجوز دارد؛ parent زنده/تمامhash/mode، nonforce/refreadback لازم‌اند. merge/release/deploy انجام نشود.

عنوان‌ها و توضیح‌های خالص ماه/آخرین ماندهٔ پیامک/برآورد روزانه، layout سازگار قلم بزرگ، scope مشترک گزارش تأییدشده‌ها و حفاظت عنوان ویجت پیاده‌اند. PHASE8_REPORT_CLARITY_FA.md جزئیات و حدود را دارد.۱۱۴ آزمون منطق محلی موفق است؛ نتیجه fullCI/APK/تصاویر و SHAها پس از پوش ثبت شوند.۱۲ screenshot/interaction جدید،۷ scope و۱ widgetprivacy اضافه شدند.۲۱native/۵کلاس لازم‌اند؛ KVMقبلی غیرقابل‌استفاده بود. native و دوگوشی هنوز تأیید نیستند.

انتخاب فقط خواندنی است؛ موجودی پیامک از همهٔ رکوردها حفظ می‌شود. ALL حالت پیش‌فرض و snapshot قبلی را reuse می‌کند؛ انتخاب CONFIRMED_ONLY یک محاسبهٔ اضافی روی Default است. داده، DB/schema/sync/server تغییر نکرده‌اند. فیلتر در نشست VM است، نه ترجیح دائمی؛ ویجت/دارایی/اهداف/اقساط و فهرست اصلی همچنان مبنای قبلی دارند. corpus واقعی و گزارش مالی خصوصی وارد سورس/Git/CI نشوند. snapshotها/ZIPهای قبلی دست‌نخورده بمانند.

پس از اعتبارسنجی این مرحله: KVM/۲۱native و دوگوشی، benchmark۲۰هزارSMS/چندسال، صف ناشناخته و undoپایدار، برچسب انسانی/ارزیابی مستقل، داشبورد جمع‌شونده/فهرست فشرده/TalkBack کامل و تصمیم انتشار هماهنگ باقی‌اند. چندکاربری سرور/آرشیو تعارض/مدیریت رشد تاریخچه/اتصال دستی context نقشهٔ آینده است. بخش‌های پایین تاریخی‌اند؛ وضعیت ساخت و عدد آزمون قبلی را جاری فرض نکنید.

---
# نتیجهٔ نهایی مرحلهٔ۷ — ساخت و تحویل 2026-10-03

ابزار بررسی تکراری‌های قدیمی، انتخاب حفظ هر دو، حذف صریح پس از تأیید دوم و بازگردانی محافظت‌شده، همراه با پیش‌نمایش تاریخچه، تأیید انتخاب ثابت، پیشرفت واقعی و توقف آماده‌اند. مسیر بررسی ناشناخته‌ها همان بازه و گزارش پیش‌نمایش را باز می‌کند و نمونه‌های ناشناخته اولویت دارند؛ حداکثر160نمونه در حافظه، نه صف دائمی همهٔ پیام‌ها. یادداشت‌ها/برچسب‌ها/تقسیم مبلغ در tombstone حفظ و ارتباط اقساط/context/کارمزد محافظت می‌شوند. اصل دادهٔ کاربر روی گوشی هنوز بررسی/پاک‌سازی نشده است؛ ابزار برای انتخاب او فراهم شده و هیچ حذف خودکاری صورت نمی‌گیرد.

codehead ساخت `7414e43b53c0fb35854c29f99f107953d61eb697` و tree `be4ed306a2109bc096528efc07355c9256dd0d6d` روی شاخه codex/financial-integrity-2026-09-30 با GitHubplugin پوش/readback و تمام319blob/mode تطبیق شدند. پس از ساخت فقط اسناد نهایی به‌روز می‌شوند؛ head/tree نهایی و برابری تمام فایل‌های غیرمستند با codehead در git-push-verification.json کنار تحویل ثبت می‌شود. main همچنانc45f1de10418d5e906d49f99e9a2562f3a86a6a7 و PR45 باز/draft است؛ هیچ merge/release/deploy انجام نشده است.

## شواهد آزمون و محدودیت محیط

[run37115557339](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37115557339)، self-hosted[linux,x64]: 214unit در44کلاس و48server، بدون failure/error/skipped از XMLartifact دانلودشده تأیید شدند.2meta-gate موفق است؛96منطق محلی زیرمجموعهٔunit است و با آن جمع نشود. KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دو APK موفق‌اند.10screenshot/interaction در دوکلاس، شامل6مورد جدید، موفق و ازXMLdiagnostic تأیید شدند؛ تمام10PNG/CRC/memberchecksums/BUILD_ID بررسی و تصاویر دستی بازبینی شدند. این تصاویر componentبا دادهٔ مصنوعی‌اند و پذیرش کامل برنامه روی گوشی نیستند.

native الزامی21 در5کلاس، اجرا0، پذیرشFalse. نتیجهٔ کلی run `failure`؛ علت: Required native tests cannot run: /dev/kvm is not usable; device acceptance remains unverified.. gateKVMتضعیف نشده است. APKبرنامهSHA256=`825e670ce05abd0c50d1937a491c99f73c216d12ce15aa4a530ba0b93b4c0d3e`، package=com.personal.financemanager.experimental، نسخه2.6.0-test/code27/min26؛ APKtestSHA256=`f41a6915aad69bece1e75f3c5bdeea8d654497ecb9a5e78e3a7c4367cbaa6d6f`. امضایdebug/package/گواهی مشترک تأیید شد؛ ZIPdigestGitHub=`e0a474dec7973cf1c79d8ac07ab8ee34f5e35de506e7f25e218790530689898e` و تمامchecksumهایartifact کنترل شدند.

اولین ساخت به importاشتباه assertExists/onAllNodes در تستCompose خورد؛ این‌ها member هستند و importهای نامعتبر حذف شدند. نمایش بازخورد در خودModalSheet اضافه و تست وجود پیام موفق است. مسیر ناشناخته‌ها نیز به بازهٔ انتخابی وصل شد؛ نمونهٔ receiptپس از شناخته‌شده‌ها در سقف نمونه اولویت دارد و آزمون منطق آن موفق است. اجراهای قبل از اصلاح تاریخی‌اند و رسید/کد نهایی فوق مرجع است. خطای اجرای مستقیمps1با اجرای همان اسکریپت محلی توسط powershell.exe -NoProfile -ExecutionPolicy Bypass رفع شد. authقدیمیCLIنامعتبر است؛ pluginکارمی‌کند.

## حدود رفتار و ادامه

keep-both فقط hash snapshotو تصمیم محلی این گوشی است؛ سقف5000تصمیم و بازبینی مجدد. حذف، هر دو snapshot را در Roomدوباره کنترل می‌کند؛ تغییر تازه باعث توقف انتخاب می‌شود. undoآخرین حذف فقط تا پایان نشستViewModel در دسترس است؛ ACK مجاز و ویرایش بعدی محافظت می‌شود. بازگردانی دائمی پس از بستن برنامه هنوز پیاده نشده است. بررسی احتمال تکرار حداکثر200زوج/100000مقایسه دارد و محدودشدن صریح نمایش داده می‌شود. تکرارهای واقعی که بانک/حساب/واحد/فرستنده متفاوت یا شاهد کافی ندارند ممکن است پیشنهاد نشوند؛ هیچ درصد دقت یا پوشش همهٔ تکراری‌ها ادعا نمی‌شود.

پیش‌نمایش7/30/90/365روز و سقف20000SMS فقط خواندنی است؛ لغو پیش از تأیید رکوردی نمی‌سازد. در تأیید، متن/شناسه/زمان‌ها/الگوها دوباره کنترل، سپس همان snapshotالگوها پردازش می‌شود. توقف، ردیف‌های انجام‌شده را حفظ و برایsyncصف می‌کند؛ نتیجهٔ زنده ممکن است تعداد جدید را کم کند. نمونه‌های ناشناخته فقط به آزمایشگاه موجود منتقل می‌شوند، نه صف دائمی. اطلاعاتrawپیش‌نمایش فقط حافظه/remember؛ دادهٔ واقعی یا گزارش مالی خصوصی درfixture/GitHub/CI/گزارش عمومی بارگذاری نشده‌اند. آموزشML و دقت مستقل هنوز انجام نشده‌اند.

تحویل: سورسModiriatMaliAndroid-fixes-phase7 و خروجیModiriatMaliAndroid-phase7-2026-10-03؛ بستهٔphase7-delivery شامل319فایل سورس، patchازphase6، APKبرنامه/تست،10PNG وXMLها، manifest/رسید/نتیجه و handoffاست. SHA/CRC/bytes/mode و patch-check در DELIVERY_VERIFICATION.json ثبت می‌شود. فایلCURRENT کنارAPK از handoffزمانbuildتازه‌تر است. سورس وZIPهایphase6 دست‌نخورده تاریخی‌اند.

باقی‌مانده: اجرای موفق21native و پذیرش دوگوشی (reimport، توقف، تعارض و undoپس ازsync)، benchmarkروی20000SMS/چندسال تراکنش، صف دائمی/برچسب انسانی corpus مستقل، وضوح موجودی/خالص/برآورد و کارت‌های خانه/فهرست فشرده/دسترس‌پذیری کامل، سپس تصمیم انتشار هماهنگserver1.6.0/client. merge/release/deployجزو مجوز این مرحله نیست. مجوزپوش هرمرحله موجوداست؛ پیش از ادامه parent/refزنده، تمامhash/mode و nonforce/readback کنترل شود. بخش‌های پایین تاریخچه‌اند؛ عدد15native یا عبارت درانتظار در آن‌ها وضعیت فعلی نیست.

---
# مرجع مرحلهٔ۷ — بررسی تکراری‌های قدیمی و پیش‌نمایش پیامک، 2026-10-03

کاربر ادامهٔ مرحلهٔ بعد را تأیید کرده و مجوز پوش هر مرحله پابرجاست. هدف این مرحله ابزار مقایسه/حفظ هر دو/حذف صریح و قابل بازگشت برای تکراری‌های موجود، همراه با پیش‌نمایش تاریخچه قبل از ثبت است. جزئیات رفتار و حدود در PHASE7_DUPLICATE_REVIEW_IMPORT_PREVIEW_FA.md ثبت شده‌اند. هیچ ادغام/حذف خودکار، تغییر اسکیما/sync/server، merge/release/deploy یا انتشار دادهٔ واقعی انجام نمی‌شود.

شاخهٔ codex/financial-integrity-2026-09-30 و PR45 ادامه یابد. base زندهٔ مرحلهٔ۶ head752420644ed9d7e3089ab825f1fdaf4760d47d50/tree2cc193899a1f79b3f92c34acca2828be3f22c996 است؛ تمام310blob/mode با فایل محلی تطبیق و سورس مستقل ModiriatMaliAndroid-fixes-phase7 کپی شد. خروجی مرحلهٔ۷ در ModiriatMaliAndroid-phase7-2026-10-03 است. mainc45f1de10418d5e906d49f99e9a2562f3a86a6a7 تغییر نکند. سورس قبلی و بسته‌های مرحله۶ تاریخی و دست‌نخورده‌اند.

اجرای محلی96 آزمون منطق، شامل16 آزمون جدید و7 آزمون رسید، موفق است؛2meta-gate نیز موفق است.6 آزمون جدید Room به مجموعه اضافه شد؛21native/5کلاس باید روی دستگاه اجرا شوند.6 تست جدید screenshot/interaction از dialogهای واقعی به CI اضافه شد؛4تصویر مرحله۵ حفظ شده‌اند. ساخت کامل مرحله۷ و تصاویر در انتظار self-hosted[linux,x64] است و نتیجه پس از پوش ثبت شود. مشکل KVM قبلی مانع پذیرش دستگاه بود؛ gate را دور نزنید. APK مرحله۶ در خروجی قبلی اصلاحات این مرحله را ندارد.

محافظ‌ها: پیشنهاد فقط با حساب/بانک/نوع/واحد/فرستندهٔ برابر، فاصله≤2دقیقه و شاهد اضافی؛ keep-both محلی و hash snapshot، ACK به‌تنهایی تصمیم را باز نمی‌کند؛ حذف هر دو snapshot را داخل Room دوباره کنترل و ارتباط اقساط/context/fee را محافظت می‌کند. دادهٔ نسخهٔ حذف‌شده در tombstone حفظ، بازگردانی آخرین حذف فقط در نشست ViewModel و با کنترل ویرایش بعدی است. بررسی سقف200زوج/100000مقایسه و5000تصمیم محلی دارد. کندی تاریخچهٔ بزرگ هنوز اندازه‌گیری نشده است.

پیش‌نمایش بازهٔ7/30/90/365روز و سقف20000SMS، بدون نوشتن؛ بعد از تأیید همان selection با سقف زمان ثابت و الگوها تطبیق می‌شود. تغییر selection/pattern پیش‌نمایش تازه می‌خواهد؛ الگوها حین پردازش همان snapshot تأییدشده‌اند. کنترل تکرار شامل canonical و کلید legacy موجود درDB/tombstone، و تکرار داخلbatch است. query با CancellationSignal و حلقه‌ها با coroutine cancellation لغو می‌شوند؛ توقف پس از تأیید رکوردهای تکمیل‌شده را حفظ/برایsyncصف می‌کند. هویت نمونه‌های آزمایشگاه از inbox_id استفاده می‌کند تا SMS یکسان کلیدUIرا برخورد ندهد. raw plan فقط حافظه و remember، هرگز rememberSaveable/گزارش/GitHub نیست.

باقی‌مانده این مرحله: نتیجه fullCI، بررسی PNGواقعی، رفع هر خطای build/UI، تأیید digest/member/APKidentity، ثبتSHA/treereadback و بسته‌سازی سورس/APK/handoff. سپس اجرای21native و دوگوشی، صف بررسی نامشخص و برچسب انسانی corpus مستقل، benchmark، وضوح موجودی/خالص/برآورد و بهبود کارت‌های خانه، و تصمیم انتشار هماهنگ server1.6.0/client. raw/privatecorpus و گزارش مالی محلی واردGitHub/CIنشوند. پیام‌های تاریخچهٔ پایین دربارهٔ6/15native یاAPKphase6و«در انتظار» مربوط به همان مرحله‌اند؛ بخش بالا مرجع فعلی است.

خطای محیط: اجرای مستقیمps1بهExecutionPolicyخورد؛ با powershell.exe -NoProfile -ExecutionPolicy Bypass برای همین اسکریپت محلی رفع شد. GitCLIauthقبلی نامعتبر است؛ GitHubpluginکارمی‌کند. هر پوش parent زنده/تمامhash/mode را کنترل، nonforce، سپسrefبازخوانی شود؛ نیازی به تأیید مجدد همین پوش نیست.

---
# مرجع جاری مرحلهٔ۶ — پوش و ساخت 2026-10-03

اصلاح جلوگیری از ثبت رسید فروشنده به‌عنوان پیام بانک با GitHub plugin و commit `b646ee50626716218e47c6d55f6a1919a471e1a1`، tree `dc2ba7809f214091ba194279f3bb0e4cf9c93770` روی شاخه `codex/financial-integrity-2026-09-30` پوش شد. ref از GitHub دوباره خوانده و تمام310 blob و mode تطبیق شدند؛ main همچنان `c45f1de10418d5e906d49f99e9a2562f3a86a6a7` و PR45 باز و draft است. پس از این commit فقط اسناد نهایی به‌روز می‌شوند؛ SHA/tree نهایی تحویل و برابری تمام فایل‌های غیرمستند با commit ساخت در `git-push-verification.json` ثبت می‌شود.

## رفتار اصلاح و داده

parser عمومی بانک را از فرستندهٔ شناخته‌شده یا سربرگ صریح ابتدای متن تعیین می‌کند؛ ذکر بانک در وسط رسید اپراتور/فروشنده یا URL کافی نیست. تشخیص نامزدها حفظ شده و رسید به‌صورت UNRECOGNIZED/BANK_NOT_FOUND قابل بررسی است؛ الگوی سفارشی صریح کاربر همچنان قابل استفاده است. parser اختصاصی ملت/مهر و context، هویت SMS مرحله۵، اسکیما و sync تغییری نکردند. هفت fixture جدید کاملاً مصنوعی‌اند و مجموع104 آزمون محلی موفق بود. تغییر غیرمستند نسبت به phase5 فقط BankDetector، GenericBankSmsParser و BankReceiptSafetyTest است.

گزارش خصوصی پیامک‌ها و داده‌های مالی ردیفی در خروجی محلیِ تحلیل باقی می‌مانند؛ raw XML، JSON/CSV تحلیل، اعداد/نام‌ها/فرستندهٔ واقعی در GitHub یا CI بارگذاری نشدند. آموزش ML یا دقت بدون ground-truth ادعا نمی‌شود. فایل ادامهٔ کارِ خصوصی در ModiriatMaliAndroid-sms-review-2026-10-03 برای مسیر داده مرجع است. عبارت‌های «اتصال خراب/پوش نشده/APK جدید ساخته نشده» در تحویل قبلی تاریخچه‌اند؛ اتصال GitHub plugin اکنون کار می‌کند. از CLI با اعتبار نامعتبر قبلی استفاده نشد.

## شواهد ساخت

[run37110243566](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37110243566)، self-hosted[linux,x64]، codehead همان commit بالا:

- 198 unit در42 کلاس و48server، بدون failure/error/skipped، از XML artifact دانلودشده تأیید شدند.2meta-gate نیز موفق است.104محلی بخشی از unit هستند و با آن جمع نشوند.
- KotlinDebug/Release، Room/KSP، lintRelease، schema و هر دو APK موفق.4تصویر کنترل‌شدهٔ فهرست با دادهٔ مصنوعی نیز موفق‌اند؛ کد UI این مرحله تغییر نکرده است و این تصاویر پذیرش دستگاه محسوب نمی‌شوند.
- native: 15 تست الزامی، 0 اجرا، پذیرش `False`. نتیجهٔ کلی run `failure`؛ علت یا محدودیت: Required native tests cannot run: /dev/kvm is not usable; device acceptance remains unverified..
- APK برنامه SHA256=`555f67ecb6b1360008204cb38b08b5b63b2f82340ea43973d24065618abf23ed`، package=com.personal.financemanager.experimental، نسخه2.6.0-test/code27/min26. APKinstrumentation SHA256=`76018ac13a3f6f754fb91fb38eadd349c4803e4e76cd9888087a66d20adc6b3b`. امضای debug، packageهای هر دو و گواهی مشترک بررسی شده‌اند. ZIP artifact SHA256=`9524ffdbc7b31e8bb7815e82ddb8d73d1d956a61f891f893aa1b1ea3d5da6559`؛ digestGitHub، CRC، تمام checksumها و BUILD_ID کنترل شدند.

## تحویل و ادامه

سورس جاری `ModiriatMaliAndroid-fixes-phase6`؛ خروجی به‌روز `ModiriatMaliAndroid-phase6-push-2026-10-03`. بستهٔ phase6-delivery شامل سورس310فایل، patchازphase5، manifest و رسیدGit، APKبرنامه/تست و XML نتایج، سند رفتار و handoff است. hash/CRC/bytes/mode و patch-check در DELIVERY_VERIFICATION.json ثبت می‌شوند. فایل CURRENT کنار APK تازه‌تر از handoff زمان ساخت داخل artifact است؛ فایل قبلی و بستهٔ تحلیل اولیه snapshots تاریخی‌اند.

باقی‌مانده: اجرای موفق15native و پذیرش دو گوشی؛ بررسی تکراری‌های قدیمی و context مبهم با حفظ هر دو؛ پیش‌نمایش import/صف بررسی و برچسب انسانیِ corpus مستقل؛ سپس benchmark و تصمیم انتشار هماهنگ سرور1.6.0/کلاینت. محدودیت بانک از سربرگ می‌تواند قالب ناشناخته با senderعددی و نام بانک در وسط متن را به review ببرد؛ این داده حذف نمی‌شود و برای پوشش دقیق fixture لازم است. تشخیص بانک اصالت قطعی پیام یا وقوع پرداخت را تضمین نمی‌کند. gateKVM را تضعیف نکنید؛ release/merge/deploy انجام نشده‌اند.

مجوز پوش هر مرحله موجود است؛ قبل از کار بعدی live ref و parent را بررسی، hash/mode/tree را تطبیق و pushnonforce را readback کنید. raw/privatecorpus وارد tree نشود؛ هیچ نیاز به تأیید دوبارهٔ همین پوش نیست. خطای قدیمی transportGitHub در این نوبت رفع شد؛ خطای محیط را از خطای محصول جدا نگه دارید.

---
# ادامهٔ مرحلهٔ۶ — 2026-10-03

گزارش خصوصی همهٔ پیامک‌های تحویل‌شده و فایل ادامهٔ تحلیل در خروجی محلی آماده شده‌اند. دادهٔ خام، داده‌های مالی ردیفی و گزارش مخصوص corpus وارد سورس یا گیت نشده‌اند. هیچ آموزش ML یا درصد دقتِ بدون برچسب انسانی ادعا نمی‌شود. بخش مرحلهٔ۵ و عبارت «corpus دریافت نشده» در تاریخچهٔ پایین، وضعیت زمان آن تحویل است و اکنون جاری نیست.

اصلاح آمادهٔ این مرحله: تعیین بانک در parser عمومی از فرستنده یا سربرگ ابتدای متن؛ ذکر بانک در وسط رسید فروشنده/اپراتور کافی نیست. detect نامزدها و الگوهای سفارشی حفظ شده‌اند و رسید مشکوک UNRECOGNIZED/BANK_NOT_FOUND می‌ماند. parser اختصاصی حساب ملت/مهر و context تغییر نکرده‌اند. سند عمومی PHASE6_BANK_RECEIPT_SAFETY_FA.md و هفت fixture کاملاً مصنوعی BankReceiptSafetyTest جزئیات را دارند. مجموع104 آزمون محلی parser/domain/identity/finance موفق است؛ full Gradle/native این مرحله اجرا نشده‌اند.

سورس جاری ModiriatMaliAndroid-fixes-phase6 و خروجی پوش ModiriatMaliAndroid-phase6-push-2026-10-03 است؛ گزارش خصوصی در ModiriatMaliAndroid-sms-review-2026-10-03 باقی می‌ماند. خطای transport افزونهٔ GitHub در این نوبت رفع شد؛ نیازی به CLI با اعتبار نامعتبر نوبت قبل نیست. مبنای head68a02962a890834e3583915e08d274a6d1b26b8f و treea78829d037be342deb78722055749a5aa00cd7ef از GitHub زنده بازخوانی و تمام308 blob/mode مبنا تطبیق شدند. SHA نهایی پوش و readback در git-push-verification.json کنار تحویل ثبت می‌شود. پیش از ادامهٔ بعدی live ref خوانده، parent و hash/mode/tree تطبیق و ref non-force بازخوانی شود. مجوز پوش هر مرحله از کاربر موجود است؛ بابت همین اقدام دوباره تأیید نگیرید. گزارش خصوصی، raw XML و JSON/CSV تحلیل وارد tree نشوند.

APK مرحلهٔ۵ هنوز همان codehead da144ebcec8abe040b860a46736302cc0c6e183a و بدون اصلاح رسید است. پس از پوش جدید، build فقط روی self-hosted[linux,x64] با unit/lint/schema/هر دو APK انجام شود.15 native به‌دلیل KVM در تحویل قبلی کامپایل ولی اجرا نشده بودند؛ gate را تضعیف نکنید. پذیرش دستگاه، تعارض sync و بررسی تکراری قدیمی باقی‌اند. نمونهٔ جدید عمومی با فرستندهٔ عددی و نام بانک در وسط متن ممکن است به بررسی دستی برود؛ پوشش همهٔ بانک‌ها بدون fixture و corpus مستقل ادعا نشود.

---
# مرجع جاری ادامهٔ کار — مرحلهٔ ۵، 2026-10-03

این بخش وضعیت نهایی مرحلهٔ ۵ است. متن پس از خط جداکننده تاریخچهٔ مراحل قبلی است؛ عدد 10 تست native، مسیر phase4 و عبارت‌های «در انتظار» در آن، وضعیت جاری نیستند. برای SHA نهایی تحویل، `git-push-verification.json` کنار بسته مرجع است؛ commit اسناد پس از commit ساخت قرار دارد و کد APK را تغییر نمی‌دهد.

## تصمیم کاربر و محیط

مخزن `MohammadArak/ModiriatMaliAndroid` با GitHub plugin بررسی شود؛ هر مرحله پوش شود. در تعارض هم‌زمان، هر دو نسخه حفظ و انتخاب با کاربر باشد. ساخت فقط با runner موجود `[self-hosted, linux, x64]` انجام شود. فعلاً APK آزمایشی و آزمون خودکار؛ merge، انتشار عمومی یا استقرار واقعی انجام نشده است. همراه خروجی، فایل ادامهٔ کار لازم است. پروژه‌های Farkha و Raviel مستقل‌اند و تغییر نکنند.

کاربر تکرار بانک ملت هنگام خواندن پیامک‌های قبلی را گزارش و پیشنهاد تحویل پیامک‌ها را داد. corpus واقعی هنوز دریافت نشده و هیچ آموزش مدل یا دقت واقعی ادعا نمی‌شود. برای مرحلهٔ بعد خروجی XML پیامک‌های بانکی کافی است؛ متن و دو زمان دریافت/ارسال برای تشخیص لازم‌اند. راهنمای خصوصی‌سازی و برچسب‌گذاری در `SMS_CORPUS_GUIDE_FA.md` است؛ دادهٔ خام وارد GitHub، Actions یا گزارش عمومی نشود. `SmsCorpusReportTest` موجود هنوز برای گزارش امن دادهٔ واقعی مناسب نیست؛ ابتدا ورودی/خروجی امن و مستقل از DB آن بازطراحی شود.

## نتیجهٔ اصلاح و Git

علت قابل بازتولید: receiver از زمان ارسال استفاده می‌کرد ولی importer/analyzer از `date` دریافت؛ همان فرستنده و متن دو کلید می‌گرفت. `SmsIdentity` سیاست مشترک زمان ارسال (`date_sent` مثبت، وگرنه `date`) را تعیین می‌کند. lookup کلید قبلی دریافت و کلید جدید ارسال، همراه درج در Room transaction انجام می‌شود. همان سیاست برای context و تحلیل صندوق اعمال شد. رکورد قدیمی، دسته/یادداشت/ویرایش، tombstone و دو خرید واقعاً مستقل حفظ می‌شوند؛ تکراری‌های قبلی خودکار حذف نشده‌اند. اسکیما و قرارداد سرور تغییر نکردند.

1. `383ec5202db735ce0b44581a07e63a7a73019623`: اصلاح هویت و پنج تست SQLCipher/Room واقعی. run37096017361 پیش از APK به انتظار قدیمی 10/4 کلاس در meta-test خورد؛ شمارش به 15/5 اصلاح شد، gate تضعیف نشد.
2. `382f75d6134ac65d71e485f27e38ae6e5f2e32d1`: فهرست خلوت‌تر، واحد تومان در جمع، بنر بررسی کوتاه‌تر، هدف لمس تأیید حداقل48dp، عنوان درست جلوگیری از ثبت دوباره؛ workflow تصاویر مستقل. run37096479474 ساخت و آزمون‌ها موفق، native به KVM خورد؛ دو ایراد تصویر در بازبینی یافت شد.
3. `da144ebcec8abe040b860a46736302cc0c6e183a`، tree `df4d73e78b687795727b89168c4eb40ccb7474b8`: متن جمع دوخطی برای عرض کم/قلم بزرگ و Surface زمینهٔ fixture تاریک. **مبنای APK و تصاویر نهایی همین commit است.** تمام 308 blob و mode با tree GitHub تطبیق شدند. پوش‌ها non-force و ref بازخوانی شدند.
4. اسناد نهایی همین مرحله پس از ساخت پوش می‌شوند؛ SHA دقیق در رسید کنار بسته ثبت است. تطبیق تمام308 فایل و برابری تمام فایل‌های غیرمستند با commit ساخت در همان رسید ثبت می‌شود.

شاخه `codex/financial-integrity-2026-09-30`؛ [PR45](https://github.com/MohammadArak/ModiriatMaliAndroid/pull/45) باز و draft. main مبنا `c45f1de10418d5e906d49f99e9a2562f3a86a6a7`؛ main ادغام نشده است. snapshot محلی `.git` ندارد؛ نوشتن remote با GitHub Git Data API. پیش از پوش بعدی live ref و parent بررسی، tree/hash/mode تطبیق و ref non-force بازخوانی شود.

## شواهد نهایی ساخت و تصاویر

[run37097111165](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37097111165)، job111129175640، روی self-hosted:

- 191 unit در41 کلاس، 48 server و2 meta-gate موفق؛ unit/server XML بدون failure/error/skipped از artifact بررسی شدند. 73 آزمون منطق محلی نیز موفق‌اند و بخشی از191 هستند، با آن جمع نشوند.
- compileDebug/ReleaseKotlin، Room/KSP، lintRelease، schema و هر دو APK موفق. 15 native در5 کلاس **کامپایل شدند، صفر اجرا شدند**.
- 4 تست تصویر روشن/تاریک/320dp قلم1.5/مخفی موفق؛ چهار PNG نهایی واقعاً بازبینی شدند. مبلغ جمع در نمونهٔ قلم بزرگ کامل است؛ زمینهٔ تاریک درست و مبلغ‌ها در نمای مخفی پوشیده‌اند. تصاویر از کامپوننت واقعی فهرست و دادهٔ مصنوعی‌اند، نه اجرای کامل روی گوشی؛ مجوزها، نوار پایین، TalkBack یا تمام حالات را اثبات نمی‌کنند.
- نتیجهٔ کلی run **failure** است: `/dev/kvm` غیرقابل‌استفاده، install emulator شکست و native اجرا نشد. APK آزمایشی پیش از این gate تحویل شد؛ پذیرش دستگاه/انتشار تأیید نشده است. gate را حذف یا موفق جعلی نکنید.

artifact نهایی APK11264522724، ZIP SHA256=`7227bf3d4fe8161713b6b92e40da09ba37aa6812528ff4a9adbde5b244eac48f`؛ همهٔ50 عضو، CRC، checksum و BUILD_ID تطبیق شدند. برنامه30,042,914bytes، SHA256=`f9d5f86a32011d79bbdae06e52a5a8fe481cfb22b4ef3970aacb266940b95259`، package=`com.personal.financemanager.experimental`، نسخه2.6.0-test/code27/min26. instrumentation433,105bytes، SHA256=`76018ac13a3f6f754fb91fb38eadd349c4803e4e76cd9888087a66d20adc6b3b`، package با پسوند `.test`. امضای debug هر دو بررسی و گواهی مشترک SHA256=`1ef3491df1a3c78e9175968bdf44094d6e011aa50045d8d4bebe928b71094f75` است. نصب/اجرای دستگاه انجام نشده.

artifact تصاویر11264777289، ZIP SHA256=`63819e697f8fc658b327ad4a528fb8a8e8817e824dbe49c5dd8ebfb4ba8b2f91`، 4PNG+BUILD_ID+SHA256SUMS؛ CRC/checksum/commit بررسی شدند. artifactهای GitHub تا2026-10-10 باقی می‌مانند؛ کپی محلی پایدار موجود است. فایل CURRENT کنار APK و این بخش تازه‌تر از handoff زمان ساخت داخل artifact هستند.

## فایل‌ها و تحویل

سورس جاری: `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase5`؛ خروجی: `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase5-2026-10-03`. سورس308 فایل tracked؛ 302 فایل phase4 پیش از کپی SHA256 شدند. سورس/خروجی مراحل قبل و ZIP/artifact اولیه تغییر نکنند. دو pyc قدیمی از قبل tracked هستند؛ cache/build/DB/secret جدید تحویل نشود.

بستهٔ `ModiriatMaliAndroid-phase5-delivery.zip` شامل سورس کامل، patch افزایشی ازphase4، manifest، رسید Git، APK برنامه/تست، XML آزمون‌ها، تصاویر نهایی، گزارش مقایسه و راهنمای corpus/handoff است. `DELIVERY_VERIFICATION.json` شامل SHA256/تعداد/CRC/تطبیق همهٔbytes و `git apply --check` روی phase4 است. جزئیات مقایسهٔ رسمی Realbyte، Wallet، Spendee و پارمیس و اولویت‌ها در `PHASE5_DUPLICATES_UX_REVIEW_FA.md`؛ نصب رقبای واقعی انجام نشده است.

## ادامهٔ اولویت‌دار و محدودیت‌ها

1. فراهم‌کردن KVM توسط مدیر runner یا اجرای APK instrumentation روی دستگاه؛ هر15 native باید XML موفق و بدون skip داشته باشند. سپس پذیرش دو دستگاه (concurrent edit، lost ACK، restore، paging، اقساط) و RTL/TalkBack/lock/notification/widget انجام شود.
2. دریافت corpus خصوصی ملت، طراحی تبدیل امن، برچسب رویداد و جداسازی آموزش/ارزیابی؛ reimport بدون افزایش تعداد و حفظ دو خرید برابر. تفاوت متن/فرستنده، ارسال مجدد بانک و date_sent نامعتبر نیازمند نمونه‌اند؛ ادغام بر اساس مبلغ/زمان نزدیک ممنوع.
3. بررسی دستی تکراری‌های قدیمی با نمایش هر دو، دلیل شباهت و بازگشت حذف؛ حفظ اطلاعات وابسته و sync tombstone. این UI در این مرحله پیاده نشده است.
4. روشن‌کردن خالص جریان ماه در برابر موجودی بانک/برآورد روزانه و وضعیت PENDING؛ درصد confidence فعلی heuristic است نه دقت corpus. داشبورد جمع‌شونده، فهرست فشردهٔ اختیاری، پیش‌نمایش import و اندازه‌گیری روی20,000 پیامک مراحل بعدی‌اند.
5. انتشار/code جدید، ارتقای هماهنگ سرور1.6.0 و کلاینت و backup واقعی تنها پس از پذیرش و اجازهٔ انتشار. auth چندمستاجری، archive تعارض، pruning و context مبهم همچنان باقی‌اند؛ گزارش را نقشهٔ کار بدانید، نه ادعای تکمیل همهٔ این پیشنهادها.

خطای محیط با خطای محصول مخلوط نشود: full build موفق است، KVMnative هنوز تأییدنشده. Python `ModiriatMaliAndroid-review-2026-09-30/.venv/Scripts/python.exe` و Java17 موجودند. دانلود امضاشدهٔ artifact با Java Fetch انجام شد چون Invoke-WebRequest TLS شکست خورد؛ signedURL/کلید در گزارش ثبت نشود.

---
# وضعیت جاری برای ادامه با AI دیگر — 2026-09-30

این فایل مرجع جاری است؛ handoffهای PHASE1/2/3 تاریخچه‌اند و جملهٔ «پوش نشده» در آن‌ها مربوط به زمان تهیهٔ همان مرحله است.

## درخواست و تصمیم‌های کاربر

مخزن MohammadArak/ModiriatMaliAndroid با GitHub plugin بررسی و اصلاح شود. هر مرحلهٔ تکمیل‌شده در Git پوش شود. در تعارض هم‌زمان، هر دو نسخه حفظ و انتخاب به کاربر سپرده شود. فعلاً آزمون خودکار و APK آزمایشی آماده شود؛ پذیرش دو گوشی و استقرار واقعی موکول به مرحلهٔ بعد است. برای خروجی‌ها فایل ادامهٔ کار همراهشان باشد. Farkha و Raviel پروژه‌های مستقل‌اند و نباید تغییر کنند.

## مراحل انجام‌شده و Git

مبنای main: `c45f1de10418d5e906d49f99e9a2562f3a86a6a7`. شاخهٔ کاری: `codex/financial-integrity-2026-09-30`.

1. `2fee35f68a0b9e5c132524840f3355f0cc398ed4`: مرحلهٔ اول، کلید/SQLCipher fail-closed و حفظ فایل و sidecar هنگام خطا، حریم خصوصی اعلان و ویجت.
2. `8bab2f4960a25c00607ee28903c86255037ebf7d`: مرحلهٔ دوم، sync v2 با revision/sequence سرور، receipt و ACK هر ردیف، حفظ تعارض و انتخاب قابل بازبینی، حفاظت restore/configuration، Upsert هدف و حفظ child. سرور1.6.0؛ sync v1 پیش‌فرض HTTP426.
3. `8716f512cb98452a96ebd3a399dd2102d32e86af`: مرحلهٔ سوم، شناسه و عضویت پایدار اقساط، تفکیک/انتقال وام‌های هم‌مبلغ، حفظ ابهام مهاجرت، حفاظت pull ناقص، محاسبهٔ یک‌بارهٔ کارمزد و اتصال یکتای context پیامک با rollback.

هر سه commit با GitHub Git Data API ایجاد، hash و mode تمام فایل‌های تغییرکرده با tree واقعی تطبیق، ref بدون force به‌روز و دوباره خوانده شد. main ادغام نشده است. snapshotهای محلی `.git` ندارند؛ clone احرازشدهٔ قبلی در محیط Windows شکست خورد. قبل از پوش بعدی ref جاری را بخوانید و parent را مقایسه کنید.

4. `8b912b4c4a18142e030849a2d06a6ba1c8eecacc`: تنظیم CI، APK debug مستقل، gate نتیجهٔ native، schema و مستندات پوش شد. اجرای اولیه روی GitHub-hosted در چهار ثانیه بدون هیچ step یا log شکست خورد؛ run36715035112 و artifact صفر است. کاربر سپس تصریح کرد build باید روی self-hosted runner تعریف‌شده انجام شود؛ workflow جداگانهٔ hosted حذف و push شاخهٔ کاری به workflow موجود خودمیزبان متصل شد. اجرای خودکار debug همهٔ nativeها را لازم دارد؛ merge/main/release خودکار نیست.

5. `1b209336ecdc4635934cd1e29c884c6f7e2ba8a2`: اتصال خودکار شاخه به runner تعریف‌شده پوش شد. run36716397573 روی همان self-hosted اجرا و checkout/JDK/Python/proxy/SDK موفق شد؛ نصب emulator به دلیل `/dev/kvm` غیرقابل‌استفاده شکست خورد. لاگ واقعی خطا خوانده شد و artifact صفر بود. برای اینکه ساخت APK آزمایشی معطل پذیرش دستگاه نماند، ساخت و server/unit/lint/schema قبل از gate native قرار گرفتند و artifact experimental با برچسب روشن native_acceptance=not_verified جداگانه آماده می‌شود. gate native همچنان job و انتشار را در نبود KVM متوقف می‌کند؛ تست skip یا نتیجهٔ سبز جعلی ایجاد نشده است.

مرحلهٔ چهارم همچنان در حال اعتبارسنجی است. CI و APK تا ثبت نتیجهٔ واقعی تأییدشده محسوب نمی‌شوند. runner همان `[self-hosted, linux, x64]` قبلی با proxy ورودی یا CI_HTTPS_PROXY و برای push پیش‌فرض127.0.0.1:40000 است. فعال‌کردن KVM یا دسترسی کاربر runner نیازمند بررسی مدیر سرور است؛ پرسش برای کاربر ارسال شده است.

6. `88c9066def21b7c4e10768c5d16553042ba08558`: ساخت experimental قبل از gate پوش شد. run36717230017 آزمون‌های سرور و دو آزمون gate را موفق اجرا کرد، ولی compileDebug/ReleaseKotlin چهار پارامتر نامعتبر در FinanceManagerAppUi گزارش کرد؛ پارامترهای عضویت/مهاجرت/انتقال اقساط اشتباهاً به FinanceHomeScreen داده شده بودند.
7. `3fc2f8f34d11e1c091950797246aed1b6f3eae67`: اتصال آن چهار پارامتر به FinanceWealthScreen اصلاح و hash فایل/remote ref بررسی و پوش شد. run36718012424 روی self-hosted موفق به اجرای server، unit، lintRelease، KSP/Room، compileDebug/Release و assembleDebug شد؛ schema نیز بدون تغییر تأیید شد. artifact experimental با ID11096509586 واقعاً بارگذاری، دانلود و SHA256 ZIP با digest GitHub تطبیق شد. APK30,042,914bytes و SHA256=`07a8b184f8b549e2d711cea63e46fed97fe38bf6217bfeb02a6463e8196394b8` است. ZIP25,534,963bytes و SHA256=`b529de2a2c872ca13fb6cc1ccadfcbdf79b1c159db851134a3cc7e01f1d51dcb` است. checksum داخلی و BUILD_ID باید همراه APK بمانند. artifact تا2026-10-07 در GitHub باقی می‌ماند؛ کپی محلی پایدار در خروجی مرحلهٔ چهارم است.

نتیجهٔ کل run36718012424 همچنان failure است، چون پس از تحویل experimental، gate native در نبود KVM شکست خورد. این failure خطای ساخت APK نیست؛ native اجرا نشده و پذیرش دستگاه/انتشار تأیید نشده است. source داخل APK handoff همان commit ساخت را دارد؛ handoff به‌روز کنار APK محلی، مرجع جدیدتر است. مرحلهٔ بعد assembleDebugAndroidTest را هم پیش از gate الزام می‌کند تا حتی در نبود KVM، کد native testها واقعاً کامپایل شود.

8. `36593f92aa1c290526ef779138f73ad9c91bd48d`: الزام assembleDebugAndroidTest و اسناد با hash/mode تمام۳۰۲ فایل کنترل و پوش شد. run36719840211 روی runner در36s تمام build/unit/lint/schema و Kotlin/KSP/native test APK را موفق ساخت؛ native همچنان به علت KVM اجرا نشد. بستهٔ experimental بعدی APK instrumentation کامپایل‌شده را هم همراه برنامه تحویل می‌دهد تا امکان اجرای همین۱۰ تست روی دستگاه فراهم باشد. PR draft45 ایجاد و به chat وصل شده است: https://github.com/MohammadArak/ModiriatMaliAndroid/pull/45 .

9. `99a5eb9f5ec1f0f6eb83260eee2b6f55e7db1ade`: APK instrumentation به بسته اضافه و پوش شد. run36720808339 ساخت19s، server48، unit185، lint/schema و هر دو APK را موفق آماده و artifact11099356218 را واقعاً بارگذاری کرد. ZIP25,955,230bytes، SHA256=`6c55050422d88f8b3e380bcbcde646417084a0bbc30cdaa478276168608314f3`، CRC و checksum همهٔ۴۹ عضو تأیید شدند. برنامه همان SHA مرحلهٔ قبلی را دارد؛ APK instrumentation426,353bytes با SHA256=`841c0d1070489cf82ca16619d93fcef6ea679e87a0114013b845c4d246764d1e` است. کپی پایدار محلی در `experimental-apk-99a5eb9f` است. کل job به دلیل KVM failure دارد؛ کد۱۰ native test کامپایل شده ولی اجرا نشده‌اند.

نام artifactهای بعدی پسوند attempt دارد تا خروجی تلاش‌های مختلف مستقل بماند. مستندات داخل ZIP snapshot زمان ساخت‌اند؛ فایل CURRENT کنار APK محلی و این فایل مرجع تازه‌ترند. شناسهٔ commit نهایی سورس و کنترل تمام blobها در git-push-verification.json کنار خروجی ثبت می‌شود.

## شواهد و خطاها

- مرحلهٔ سوم: ۶۷ JUnit اصلی domain/parser/sync، ۷ آزمون SQL استخراج‌شده از DAO روی SQLite/Room9، ۴۸ pytest واقعی server موفق بودند؛ جمع ۱۲۲. type probe با stub Android/Room و syntax۱۸۲ Kotlin نیز موفق بود، ولی build کامل یا native را اثبات نمی‌کرد.
- مرحلهٔ چهارم: دو آزمون gate گزارش native موفق؛ این gate نتیجهٔ missing/failure/error/skipped را رد می‌کند و تمام ۱۰ تست فعلی چهار کلاس را لازم می‌داند. داخل artifact واقعی runner، ۱۸۵ unit test در ۴۰ کلاس با صفر failure/error/skipped و آزمون‌های server موفق ثبت شده‌اند؛ native صفر اجرا شده است. نتایج XML همراه APK هستند.
- Google Maven این محیط حتی برای AGP8.9.2 پاسخ404 داد؛ POM AGP9.3.2 و markerهای AGP/Room از Aliyun پاسخ200 داشتند. mirror اختیاری و محدود به گروه‌های Android افزوده شد. تلاش اول Gradle در resolve شکست خورد؛ تلاش بعدی pluginها را resolve کرد ولی مسیر `C:\.android` خطا داشت. پس از تنظیم ANDROID_USER_HOME قابل‌نوشتن، `gradlew help` با AGP9.3.2/Kotlin2.4.10/Gradle9.7.1 موفق شد؛ assembleDebug سپس به دلیل SDK غایب متوقف شد. metadata و دو ZIP رسمی SDK از redirector.gvt1.com دریافت و SHA1 آن‌ها با metadata رسمی تطبیق و SHA256 ثبت شد؛ SDK Platform37.0 و BuildTools36.0.0 داخل runtime مرحلهٔ چهارم استخراج شدند. install-test-sdk.py قبل از نوشتن containment و CRC/hash را بررسی می‌کند. شواهد sdk-provenance.json است؛ ساخت واقعی محلی در حال بررسی است.
- ۴۸ آزمون server در سورس مرحلهٔ چهارم دوباره موفق شد (11.54s، XML در خروجی). یک اجرای اشتباه از cwd والد در import server شکست خورد؛ run-server-tests.py از ریشهٔ سورس و temp UUID امن اجرا و اصلاح شد.
- JDK17: `C:/Program Files/Java/jdk-17`. Python3.12: `ModiriatMaliAndroid-review-2026-09-30/.venv/Scripts/python.exe`. Gradle cache همان review/gradle-cache است؛ Python temp روی C قبلاً WinError5 داشت، از مسیر UUID تازه زیر خروجی استفاده کنید. خروجی PowerShell ممکن است UTF16 باشد.
- مسیر سورس جاری `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase4` و خروجی `D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase4-2026-09-30` است. سورس و خروجی مراحل قبلی تغییر نکنند. cache/build/DB/secret را در بسته یا Git قرار ندهید؛ دو pyc قدیمی واقعاً tracked هستند.

## کارهای باقی‌مانده

1. مدیر سرور باید KVM و دسترسی خواندن/نوشتن کاربر runner را فراهم کند؛ سپس workflow debug با run_migration_test=true یا push تغییر کد روی شاخه اجرا شود و هر۱۰ native test از XML به‌صورت موفق و بدون skip تأیید شوند. دستورهای بررسی خواندنی در SELF_HOSTED_RUNNER_UBUNTU_FA.md است. تا آن زمان release gate ناموفق می‌ماند.
2. ساخت، unit/lint/KSP/schema و تحویل هر دو APK انجام و بسته دانلود/تأیید شده‌اند؛ دوباره این مراحل را از صفر شروع نکنید. پس از هر تغییر جدید، BUILD_ID و SHA256 بستهٔ مربوط به همان commit را کنترل و handoff را همراه خروجی نگه دارید. APK instrumentation ابزار اجرای تست است و نصب آن اجرای موفق محسوب نمی‌شود.
3. پذیرش دو دستگاه واقعی: concurrent edit، lost ACK، clock برابر/عقب، restore/configuration حین درخواست، pull چندصفحه‌ای قطع‌شده، تعارض عضویت وام هم‌مبلغ. UI/RTL و قفل/پنهان‌کردن مبلغ/اعلان/ویجت نیز روی دستگاه بررسی شود.
4. پس از پذیرش، نسخهٔ انتشار/code جدید و release notes نهایی انتخاب، همهٔ کلاینت‌ها با سرور1.6.0 هماهنگ ارتقا و backup واقعی غیرمخرب تهیه شود. اکنون نسخهٔ پایهٔ انتشار همان2.6.0/code27 است؛ debug پسوند `-test` و applicationId مستقل دارد.
5. multitenant auth، archive UI تعارض، pruning و UI انتخاب دستی context مبهم هنوز طراحی نشده‌اند. در تاریخچهٔ مالی بزرگ کارایی reconcile/sync اندازه‌گیری شود.

اجازهٔ merge یا انتشار عمومی داده نشده است. اگر PR ایجاد شد، draft بماند و به chat وصل شود. توضیحات پروتکل و رفتار جزئی در `SYNC_V2_PROTOCOL_FA.md` و `PHASE3_FINANCIAL_BEHAVIOR_FA.md` است.
