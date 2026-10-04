# مرحلهٔ۱۷ — commit کامل پیامک و scheduling دوره‌ای

مبنا مرحله۱۶/head0d352b3a042213f886dd3915435522b48bb3a56d و treeb5df8dc38954733aefcf44c25e81120cba23e20a است؛ تمام373blob/mode پیش از کپی از GitHub تأیید شدند. ساخت و آزمون‌های میزبان این مرحله طبق شواهد زیر تأیید شدند؛ پذیرش native/گوشی همچنان باز است.

ingestSmsDetailed یک transaction مالک برای درج هویت، اتصال context، پیشنهاد محلی و بستن صف unknown دارد. helperها بدون scheduler هستند؛ فقط پس از بازگشت transaction و با scheduleSync=true یک درخواست ارسال می‌شود. retryUnknownSms همان helper بدون dispatch را داخل transaction خودش استفاده و پس از commit تغییرات مالی/context درخواست می‌دهد. شکست اتصال تمام تغییرات همان ورود را rollback می‌کند و درخواست نمی‌فرستد. duplicate و context بدون اتصال درخواست اضافه ندارند. scheduleSync=false واردکننده برای هر دو ترتیب ورود context/financial رعایت می‌شود. این ضمانت در transactionهای متعلق به repository است؛ caller خارجی که این API عمومی را داخل transaction خودش قرار دهد نیازمند قرارداد after-commit مستقل است. callers تولیدی فعلی چنین wrapperی ندارند.

SyncSchedulingCoordinator دو monitor مستقل فوری/دوره‌ای دارد. موفقیت یکی failure دیگری را پاک نمی‌کند. aggregate retry/busy در VM دیده می‌شود. برنامه‌ریزی startup دوره‌ای اکنون synchronous و asynchronous نتیجه Operation را مشاهده می‌کند. retry دستی اگر دوره‌ای failed و idle باشد دوباره آن را ثبت می‌کند، سپس درخواست فوری از dispatcher قبلی می‌فرستد. healthy periodic با retry دستی به‌روز نمی‌شود. policyها، نام کارها، محدودیت اینترنت و interval6ساعت تغییری نکرده‌اند. retryPeriodicIfNeeded در مسیر ورودی VM با guard/busy سری می‌شود؛ contract برای callerهای هم‌زمان مستقل طراحی نشده است. state در RAM/process است؛ success ثبت درخواست، worker/network success نیست. Operation بدون terminal/recovery پایدار هنوز محدودهٔ جداست.

۸ آزمون coordinator با public AndroidX Future،۸Room/host SQLite و۸معادل encryptednative اضافه شده‌اند. ۱۶آزمون جدید میزبان موفق‌اند و زیرمجموعهٔ۳۰۹unit هستند. UI presentation تغییر ندارد؛۶۴آزمون/۴۶PNG قبلی دوباره بررسی شدند. nativegate اکنون۷۸آزمون/۱۱کلاس می‌خواهد؛ compile اجرا محسوب نمی‌شود. schema10،backup/sync/journal/conflict user-choice بدون تغییرند. SQL trigger شکست مصنوعی contextclaim را تزریق می‌کند؛ corpus واقعی واردGit/CI/fixture/بسته نیست.

API بررسی‌شده: [WorkManager](https://developer.android.com/reference/androidx/work/WorkManager) و [Room withTransaction](https://developer.android.com/reference/androidx/room/RoomDatabaseKt). KVM/گوشی/TalkBack/notification/WorkManager واقعی/syncدو‌دستگاه هنوز باز؛PR45draft وmain/release/deploy/runner-admin بدون تغییر.


## شواهد نهایی مرحله۱۷

ساخت `ff7a8e8ac66547ce1aa41f8f23b55d6d8f30d73e`، tree `229a6a069fdaa2682a8aa6035f76aa9ca3bdff44` و [اجرای self-hosted](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37194873324) روی linux/x64:۳۰۹unit در۵۸کلاس،۴۸server،۸ابزارCI و۶۴UI در۱۰کلاس همگی failure/error/skip صفر دارند.۸Roomhost بررسی می‌کنند درخواست پس از commit است، هر دو ترتیب ورود financial/context یک درخواست دارند، scheduleSync=false درخواست‌های داخلی را مهار می‌کند، reimport تکرار نمی‌کند، unknown پس از closure درخواست می‌دهد، شکست SQLtrigger درج/اتصال را rollback می‌کند و scheduling failure نتیجهٔ committed را حفظ می‌کند.۸coordinator، استقلال failure فوری/دوره‌ای، pending retry، عدم update دوره‌ای سالم، failure/cancel و نتیجهٔ قدیمی را می‌سنجند. Source/methodname با XML واقعی تطبیق شد؛ Futureها public AndroidX CallbackToFutureAdapter و مصنوعی‌اند، نه اجرای WorkManager واقعی.

Debug/release Kotlin،Room/KSP،lintRelease،schema10 و هر دوAPK موفق‌اند. schema و امضای debug با phase16 یکسان‌اند. digest GitHub،CRC،checksum تمام اعضایartifact،BUILD_ID،package و امضا کنترل شدند. APK مستقل com.personal.financemanager.experimental،2.6.0-test/code27,min26/target36/compile37 است؛ upgrade روی گوشی هنوز اجرا نشده. SHA256APK `c0029c53aeebc9739f56bbb9e0374894012657a31b946474316734e41ccd31d8`؛instrumentation `04f9caadd33457616a1614056f421190a1ef9aaab0029ba6203cc113322b0457`.

۴۶PNG: 43 با phase16 عیناً برابر و3 تغییرکرده مشاهده شد. این‌ها component/semantics هستند؛TalkBack/navigation/گوشی واقعی نیستند.۶benchmark۲۰هزار رکورد مصنوعی الگوریتم میزبان را می‌سنجند؛ performanceSQLCipher/import/گوشی را اثبات نمی‌کنند.

workflow کلی فقط gate اجباری KVM را شکست داده:permission_denied/errno13.۷۸native در۱۱کلاس کامپایل و class/methodها در instrumentationDEX حاضرند؛صفر اجرا وdeviceAcceptance=False. gate ضعیف و مجوز میزبان تغییر نکرده است. PR45 باز/draft؛main/merge/release/deploy بدون تغییر.

پس از ساخت فقط۳سند جاری تکمیل شدند؛ سایر۳۷۵از۳۷۸فایل با buildsource برابرند. head/tree نهایی در git-push-verification.json و CURRENT کنارAPK ثبت می‌شود. اسناد artifact snapshot زمانbuild هستند. package با patch واقعی روی کپیphase16 و تطبیق تمام۳۷۸فایل و mode ساخته می‌شود. corpusSMS/XML خصوصی درGit/CI/fixture/بسته نیست.

باقی‌مانده: audit callbackهای تزریقی سایرrepositories، قرارداد caller عمومی داخل transaction خارجی، هشدار پایدار و Operation بدونterminal، native encryption/migration/concurrency execution، نصب/upgrade،notification/WorkManager واقعی،undo پس ازprocessdeath،TalkBack/navigation،دو دستگاه با انتخاب تعارض و پذیرش استقرار هماهنگ. editundo همان‌نشست است؛ deletionundo آخرین حذف درjournal ماندگار. پذیرش واقعی عملکرد و ادعایtrain/accuracy باlabels انسانی جداست.


## ادامه با AI دیگر

سورس `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase17`؛خروجی `D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase17-2026-10-04`. مبنا۳۷۳فایلphase16 ازGitHub زنده تطبیق شد؛ این مرحله۳۷۸فایل دارد. APK buildcommit با head سه سند نهایی متفاوت است؛ CURRENT وgit-push-verification.json مرجع‌اند.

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

مسیرها: TransactionRepository.ingestSmsDetailed/ingestSmsLocked/IngestionCommit/retryUnknownSms؛saveContextAndTryMatch/tryMatchContext بدونscheduler. SyncSchedulingCoordinator،SyncScheduler.schedulePeriodic/retryPeriodicIfNeeded وFinanceViewModel.retrySyncScheduling. monitorمرحله16 حفظ شده و برای دو کانال استفاده می‌شود.۸IngestionCommitRepositoryTest و۸SyncSchedulingCoordinatorTest اجرا شده‌اند؛۸IngestionCommitDatabaseTest معادل encrypted فقطکامپایل است. SQLtriggerمصنوعی نقش claimfailure دارد و درproduction نیست. UI کدpresentation تغییر ندارد.

قرارداد repository-ownedcommit به external transaction caller تعمیم داده نشود؛ callerهای production کنونی API را درtransactionخارجی نمی‌پیچند. retryPeriodicIfNeeded فقط مسیرVM سری باbusy دارد؛ هماهنگی callers هم‌زمان مستقل scopeجداست. healthyperiodic manualretry بازثبت نمی‌کند؛ interval/policy/workname حفظ شده. stateRAM/process؛ موفقیتenqueue worker/networksuccess نیست و Opبدونterminal می‌تواندbusy بماند. SQLCipher testexecution صفر را با۱۶hostجدید یا۷۸nativecompiled جمع نکنید.۸CIمحلی/runner جمع نشوند.

dedupe/tombstone ملت،merchantguard،importpreview readonly،unknown encrypted/purge،journalhashآخرینحذف خارجsync/backup/export،atomicreviewedit،safeundo،transferfee یک‌بار،installmentidentity و conflictbothversions/userchoice محفوظ‌اند. دادهSMSواقعی یاtrainreport خصوصی واردGit/CI/delivery نشود. هیچ releaseacceptance یا deploy انجام نشده.

snapshotها.gitندارند؛ GitHubplugin باparentزنده/nonforce/refreadback وتمامblob/mode استفاده شود. rawbytes/CRLF/schemaبدونnewline حفظ شود. Pythonreview.venv،Java17 وAPKtoolsphase4 موجودند. prepare-tools.py را دوباره کورکورانه اجرا نکنید؛فایل‌هایnative/helpers را بازنویسی می‌کند. فعلاً runnerself-hosted معتبر وKVMerrno13 مانع اجراست؛ مجوزrunner را تغییر ندهید وhardwareتأییدنشده فرض شود. helperها،XMLواقعی،validation-status،scheduling-contracts-proof وDELIVERY_VERIFICATION درخروجی‌اند. اسنادphase16 تاریخی‌اند؛ گفتهٔ periodic/context-followup آن‌ها بامرحله17 در محدودهٔ مشخص‌شده رفع شده است.
