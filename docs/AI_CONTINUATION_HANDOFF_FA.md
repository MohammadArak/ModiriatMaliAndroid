# مرحلهٔ۱۸ — پذیرش اتمی retry و حفظ نتیجهٔ اقساط

مبنا head064a5ff37e588b55d56c550afea2a25df67a8c86 وtreeb758243703773dadca30d45c64619ad2fd3c254d مرحله۱۷ است؛تمام378blob/mode ازGitHub زنده تأیید شدند. ساخت و آزمون‌های میزبان این مرحله طبق شواهد زیر تأیید شدند؛ Android build فقط روی GitHub self-hosted linux/x64 انجام شد. پذیرش native/گوشی هنوز باز است.

SyncOperationMonitor.retryIfNeeded بررسی failed/idle و reservation را زیر یک قفل کوتاه RAM انجام می‌دهد. submit/listener بیرون قفل‌اند. periodicretry ازاین API اتمی استفاده می‌کند. SyncSchedulingCoordinator.requestRetry پذیرش retry دستی را درکلprocess سری می‌کند؛ حتی فاصلهٔ قبل ازenqueue نیز busy است و caller هم‌زمان/reentrant نمی‌تواند درخواست دوم بفرستد. finally در cancellation/Error/Exception reservation را آزاد می‌کند؛ busy مربوط بهFuture همچنان تاterminal باقی است. retryVM اکنون ازهمین مسیرshared می‌گذرد و تنها callback requestScheduling repository را اجرا می‌کند. producerهای تغییر واقعی مالی به‌صورت عادی مستقل enqueue می‌شوند؛ coalescing آن‌ها برای جلوگیری ازازدست‌رفتن تغییرات انجام نشده است. بلافاصله پس ازتمام‌شدن retry، درخواست دستی تازه مجاز است؛debounce زمانی طراحی نشده.

LearningRuleRepository.reconcileInstallments پس ازcommit و release قفل stableprofile ازTransactionSyncDispatch امن عبور می‌کند. Exception عادی scheduling نتیجهٔ سری اقساط وmembership ذخیره‌شده را به شکست ذخیره تبدیل نمی‌کند. retrySyncScheduling فقطcallback را تکرار می‌کند و reconciliation/learning/financialwrites دوباره اجرا نمی‌شوند. هشدار injectedcallback متعلق به همانrepository است؛constructor واقعی ازSyncScheduler مشترک استفاده وfailure آن درVM global دیده می‌شود. coroutineCancellation وJVMError پنهان نمی‌شوند. درdata فقطLearningRuleRepository یکcallback مستقیم باقی داشت؛ اکنون محافظت شد. Budget/Goal/Wealth/Pattern مسیرinjectedscheduler ندارند وcallerهایVM ازSyncScheduler محافظت‌شده استفاده می‌کنند. contract عمومی externaltransaction مستقل وبدون aftercommit hook باقی است.

۱۲آزمون جدید retry باpublicAndroidX Future شامل۱۶caller هم‌زمان،reservationgap،reentrant،حفظproducerهای مالی،cancellation/Error و استقلال نتیجه‌ها آماده‌اند.۷Roomhost و۷nativeencrypted معادل،حفظmembership،retryبدونتکرار،releaseقفل،reopen،partialprofile وSQLtriggerrollback را می‌سنجند. ۱۹آزمون جدید میزبان موفق‌اند و زیرمجموعهٔ۳۲۸unit هستند؛۷native جدید فقط کامپایل‌اند. schema10/journal/backup/syncwire/conflictchoice وUIpresentation تغییر ندارند؛ nativegate85/12 است. warningRAM،Operationبدونterminal،nativeexecution،گوشی/TalkBack/navigation/دو‌دستگاه وreleaseacceptance باقی‌اند. corpusSMSواقعی واردGit/CI/fixture/بسته نشده.

API بررسی‌شده: [Android Operation](https://developer.android.com/reference/androidx/work/Operation) و [Kotlin StateFlow](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/). stateflow thread-safe به‌تنهایی بررسی‌و‌ارسال چندمرحله‌ای را اتمی نمی‌کند؛ reservation صریح برای همین شکاف است. PR45draft؛main/merge/release/deploy/runner-admin بدون تغییر.


## شواهد نهایی مرحله۱۸

ساخت `32c3c12eef0963e0ae72ce1da194c0bc2e2712bc` و tree `a27fda656017df484d987dfc7ef5c37fc781b76d`؛ [اجرای self-hosted](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37197303985) روی linux/x64.۳۲۸unit در۶۰کلاس،۴۸server،۹ابزارCI و۶۴UI در۱۰کلاس failure/error/skip صفر دارند.۱۲retryAdmission شامل دو آزمون۱۶caller هم‌زمان،reservationgap/reentrant،pendingproducer،حفظproducerهای مستقل وcancellation/Error است.۷Roomhost حفظbinding/scheduling-onlyretry/partialprofile/rollback/reopen وreleaseRoom/profilelock را می‌سنجند. نام تمام۱۹method باsource وXML واقعی تطبیق شد؛ FutureهاpublicAndroidX و مصنوعی‌اند. اجرا/قبول واقعی WorkManager یا SQLCipher میزبان ادعا نمی‌شود.

کنترلnative discovery ابتدا آزمونtimeoutدار جدید را نمی‌دید و۸۴آزمون پیدا کرد؛regex gate اصلاح و آزمون جدید الزام این حالت اضافه شد. اکنون۸۵آزمون در۱۲کلاس required‌اند وmissingexecution همچنان رد می‌شود.۹CI محلی و۹runner جمع نشده‌اند. Debug/releaseKotlin،Room/KSP،lintRelease،schema10 وهر دوAPK موفق‌اند. schema و امضایdebug باphase17 برابرند. digestGitHub،CRC/checksum همهٔartifactmembers،BUILD_ID،package و امضا کنترل شدند. APK مستقلcom.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37؛نصب/upgrade واقعی هنوز پذیرفته نشده است. SHA256APK `0e2a9df2fcffc5d5b18eb9c1ee58660820d07043ec982af79f5edf83a9cf1616`؛ instrumentation `80dc363b6b98346ba7b53a533779f473d8554048c4804d60511e139255930e58`.

۴۶PNG: 43 باphase17 عیناً برابر و3 تغییرکرده مشاهده شدند. UI presentation تغییر ندارد؛ این‌هاcomponent/semantics هستند، نهTalkBack/navigation/device.۶benchmark تازه۲۰هزار رکورد مصنوعی فقط الگوریتم میزبان را می‌سنجند؛ performanceSQLCipher/import/UIگوشی تأیید نیست.

workflow کلی فقط درgate اجباریKVM شکست خورد:permission_denied/errno13.۸۵native/۱۲کلاس کامپایل ونامclass/methodها درinstrumentationDEX حاضرند؛صفر اجرا وdeviceAcceptance=False. gate ضعیف وhostpermission تغییر نکرده است. PR45باز/draft؛main/merge/release/deploy بدون تغییر.

پس ازbuild فقط۳سند جاری تکمیل می‌شوند؛سایر۳۷۹از۳۸۲فایل باbuildsource برابرند. head/tree نهایی وref readback درgit-push-verification.json؛CURRENT کنارAPK مرجع تازه است و اسنادartifact snapshotزمانbuild‌اند. بسته باpatch واقعی روی کپیphase17 و تطبیق تمام۳۸۲فایل/mode ساخته می‌شود. corpusSMS/XML واقعی یاprivate trainreport واردGit/CI/fixture/delivery نشده.

باقی‌مانده: طراحی/recovery درخواست بدونterminal و warningماندگار،aftercommit contract برایcaller عمومی داخلtransactionخارجی،native encryption/migration/concurrencyexecution،نصب/upgrade/notification/WorkManagerواقعی،حذف/undo پس ازprocessdeath،TalkBack/navigation،syncدو دستگاه باانتخابتعارض وreleaseacceptance هماهنگ. editundo همان‌نشست است؛deletionundoآخرینحذف درjournal ماندگار. debounceزمانی manualretry یاcoalescing تغییرمالی انجام نشده است. APIrepository.retrySyncScheduling مستقیم/injected تابعsharedadmission نیست؛ مسیرUI مشترک است. accuracy/train باSMSواقعی نیازمندlabels انسانی وscope مستقل است.


## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase18`؛خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase18-2026-10-04`. مبنا۳۷۸فایلphase17 ازGitHubزنده تأیید شد؛مرحله18۳۸۲فایل دارد. APKbuildcommit باheadسه سند نهایی فرق دارد؛CURRENT/git-push-verification.json مرجع‌اند.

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

مسیرها: SyncOperationMonitor.admit/retryIfNeeded/submitOperation؛ SyncSchedulingCoordinator.retryAdmission/requestRetry؛ SyncScheduler.retryScheduling وFinanceViewModel.retrySyncScheduling. قفل‌های پذیرش جدید صرفاً stateRAM را رزرو می‌کنند؛ callback/Future/listener/DB/network بیرون آن‌هاست. finally همیشهreservation را آزاد می‌کند؛Futurepending خودشbusy را نگه می‌دارد. normalproducer enqueue مستقل می‌ماند و نتیجهٔ latest معتبر است. LearningRuleRepository ازTransactionSyncDispatch وretryسcheduling-only استفاده می‌کند. constructor واقعی failure را درSyncSchedulerglobal بهVM می‌رساند؛ warning تزریقی instance-local است. directrepositoryretry producer primitive است و جای مسیرsharedUI را نمی‌گیرد.

۱۲SyncRetryAdmissionTest و۷LearningSchedulingRepositoryTest XMLقبول دارند؛۷LearningSchedulingDatabaseTest همانcontractها باSQLCipher صرفاًکامپایل است. fixturekey مصنوعیByteArray32+89 است؛ هیچکلید واقعی نیست. gateci-check-native-results.py اکنون@Test(timeout...) را الزامی می‌داند؛۹CI/۸۵native/۱۲کلاس فعلی را حفظ کنید. CIمحلی/runner جمع نشوند و۸۵compile ازصفرexecution جداست. فایلprepare-tools.py را دوباره اجرا نکنید؛native/helpers را بازنویسی می‌کند.

قراردادهای dedupe/tombstoneملت،merchantguard،importpreview readonly،unknown encrypted/purge،journalhashآخرینحذف خارجsync/backup/export،atomicedit/safeundo،transferfeeیکبار،installmentidentity وconflictbothversions/userchoice محفوظ‌اند. rawSMS/XML/private report واردGit/CI/delivery نشود وtrain/accuracy بدونlabels ادعا نشود. warningRAM/Opبدونterminal/externaltransaction وrealdevice gates همچنان بازند. PR45draft/main/release/deploy/runneradmin دست‌نخورده‌اند.

snapshotها.gitندارند؛GitHubplugin باparentزنده/nonforce/refreadback وتمامblob/mode استفاده شود. rawbytes/CRLF/schemaبدونnewline حفظ شود. Pythonreview.venv،Java17 وAPKtoolsphase4 موجودند؛ Android build فقطGitHubself-hosted. KVMerrno13 مانع اجرایnative است؛permission میزبان تغییر نکند. helperها/XMLواقعی/validation-status/scheduling-contracts-proof/DELIVERY_VERIFICATION درخروجی‌اند. اسنادphase17تاریخی‌اند؛گفتهٔ gapretryconcurrency و callbackaudit آن‌ها درمحدودهٔ اینمرحله رفع شده‌اند، نه تمام پذیرش‌های انتشار.
