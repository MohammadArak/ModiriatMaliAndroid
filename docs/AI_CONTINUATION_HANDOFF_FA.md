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

## تاریخچه تا مرحله۲۷ — تاریخی

# مرحلهٔ۲۷ — ثبت پایدار همگام‌سازی قوانین و اقساط

وضعیت: host، سرور، ابزار، رابط و ساخت تازه موفق؛ native فقط کامپایل/صفر اجرا به دلیل KVMerrno13. APK آزمایشی و PR45 باز/draft.

مبنا: head 1ded802faf2598ce7b67096e26d472b3eb8cdfa6 و tree 0f7dffe438c477a33dc84bd1e1ff5d62640b1819؛ ۴۱۹ فایل GitHub با بایت و mode محلی تطبیق یافت. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main c45f1de10418d5e906d49f99e9a2562f3a86a6a7 ثابت.

مشکل: delete/restore/saveUserRule/learnFrom/setInstallmentTotal در LearningRuleRepository داده را بدون scheduling intent اتمی می‌نوشتند. manual save/assign/move نیز reconcileInstallmentsLocked را فراخوانی می‌کردند که نوشتن پنهان داشت؛ بازگشت false لزوماً به معنی صفر نوشتن نبود. ویرایش شرط در FinanceViewModel قانون جدید را ذخیره و سپس قدیمی را در عملیات جدا حذف می‌کرد؛ قطع بین دو مرحله می‌توانست هر دو قانون را فعال نگه دارد.

اصلاح: تمام نوشته‌های محلی learning_rules به persistRule یا retireRule ختم می‌شوند؛ داده و generation در همان Room transaction نوشته می‌شوند. plain delete/restore/saveUserRule/learnFrom/setInstallmentTotal مالک تراکنش خود هستند و در transaction بیرونی قابل ترکیب‌اند. bindPayment و تغییر review/migration در reconcile قفل‌دار هم marker دارند. upsertFromServer برای read/write اتمی است ولی marker محلی نمی‌سازد. intent شامل UUID عملیاتی و بدون SMS/شناسه رکورد/credential است؛ per-row ACK یا financial outbox نیست.

saveUserRule پارامتر optional replacingRuleId دارد؛ caller واقعی FinanceViewModel آن را در همان call می‌دهد و delete جدا حذف شده است. replaced missing/deleted/non-user رد می‌شود؛ همان شرط و همان id tombstone نمی‌شود؛ شرط موجود id/createdAt خود را حفظ می‌کند. rollback هنگام insert/retire/marker همه داده و intent را برمی‌گرداند. revision محلی از قبلی بزرگ‌تر است و clock rollback/same-ms را تحمل می‌کند؛ MAX پیش از عملیات مربوطه throw می‌کند و تراکنش بدون اثر می‌ماند. delete تکراری/missing و retirement total ناموجود/deleted marker تازه نمی‌سازند.

۳۴ تست تازه file-backed Room برای reopen، trigger شکست marker و retirement، replacement collision و هویت، concurrency learning، raw/owned rollback، total دستی، split/move، assignLegacy و rejected request با reconciliation واقعی تعریف شد؛۳۴ body native SQLCipher معادل، gate اجباری۲۷۵روش/۲۰کلاس. ۹ آزمون ابزار محلی و runner pass هستند؛ یک مجموعه‌اند و جمع نمی‌شوند. نتیجه تازه Android در شواهد زیر آمده است.

Scheduling callbackهای UI و رفتار عمومی retry تغییر نمی‌کند؛ ثبت marker مانع گم‌شدن درخواست پس از قطع process بین commit و enqueue است. manual rejection بعد از reconciliation هنوز می‌تواند membership/review را commit کند؛ این نوشته‌ها اکنون marker دارند، ولی callback فوری false درخواست enqueue نمی‌کند. reconcile standalone همچنان callback را بعد از commit و آزادکردن قفل profile می‌دهد. raw caller transaction را نمی‌توان به‌عنوان after-commit owner استفاده کرد.

مرزها و باقی‌مانده: restoreLearningRule هنوز API قدیمی snapshot است و حفاظت receipt/expected برای undo قوانین کار بعدی است؛ این مرحله undo قواعد را امنِ نسخه‌ای اعلام نمی‌کند. synced suggestion writes در TransactionRepository و legacy PENDING recovery هنوز پوشش جدا می‌خواهند؛ سپس scheduling blocking submit/listener/checkpoint، profile/lock order، persistent undo بودجه/دارایی/هدف/قانون و counters overflow. SQLCipher native/نصب و ارتقا/kill/WorkManager/notification/TalkBack/navigation/دوکلاینت staging/پذیرش release باقی‌اند. حفظ هر دو conflict و انتخاب کاربر برقرار. schema10/entities/server/backup/payload/UI layout تغییر نکرده؛ budget/wealth/goal byte-identical مرحله۲۶. Android build فقط self-hosted Linux/x64؛ KVM errno13 اجرای دستگاه نیست؛ runneradmin/merge/main/release/deploy تغییر نکند. private SMS خارج Git/CI/fixture/بسته.

ادامه با AI: سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase27 و خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase27-2026-10-05. setup/implement/prepare-native یک‌بار اجرا شده‌اند؛ روی سورس اصلاح‌شده دوباره اجرا نشوند. source-manifest و GitHub readback مرجع bytes/mode، current-build-identity/validation-status و XML artifact مرجع آزمون‌ها. artifact signed URL را ثبت نکنید؛ FetchArtifact exit0 سپس digest/CRC/checksum. Java17 و SDK phase4 برای کنترل امضا/package/DEX؛ Android local build ممنوع. final CURRENT کنار APK مراحل/خطاها/باقی‌مانده را دارد؛ تاریخچه پایین بر وضعیت بالا مقدم نیست.

## شواهد نهایی

ساخت 00578e1ccdbdf90323d950ea2a0ccd668a21190a/tree 7a5cfcfd0b5e61b7426593f8eacd7f4897a947a9؛ [self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37285638677) و job 111683745335. ۵۶۲ host/۷۱کلاس،۴۸سرور،۹CI و۸۴رابط/۱۳کلاس با failure/error/skip صفر. ۳۴ تست تازه Room واقعی از XML تطبیق یافت و bodyهای native معادل دقیق‌اند. Kotlin debug/release، KSP/Room/schema10 بدون تغییر، lintRelease و هر دو APK موفق. DEX واقعی وجود دو invoke marker در helperهای local rule و call واقعی FinanceViewModel saveUserRule بدون delete جدا را تأیید می‌کند؛ دو helper همه نوشته‌های محلی repository را پوشش می‌دهند.

APK 30255906بایت/SHA256 a126818ff842752a2b2f105a454d241df424641b4b5e9a250c0ed757fc3b4ffc؛ instrumentation 732502بایت/SHA256 778db9e1f014818d03d7ff9d1358316769c419c814cc717abbdbd458254d6161. GitHub digest/CRC/تمام checksums/BUILD_ID و package/امضا تأیید شدند؛ com.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37 و گواهی debug برابر مرحله۲۶. نصب/ارتقا واقعی تأیید نشده.

کل workflow فقط در gate اجباری KVM(permission_denied/errno13) شکست خورد. ۲۷۵native/۲۰کلاس در DEX تأیید/صفر اجرا؛ gate و runneradmin تغییر نکرده. شش benchmark۲۰هزاررکورد صرفاً host مصنوعی؛ ادعای دستگاه یا سرعت بیشتر نداریم. ۵۳PNG: 50 برابر مرحله۲۶،3 متفاوت/تازه مستقیم دیده شدند؛ چیدمان production تغییر ندارد و screenshot جای TalkBack/navigation نیست.

پس از build تنها۳سند PHASE27_LEARNING_INSTALLMENT_INTENT_FA.md، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md به‌روز می‌شوند؛۴۱۹ فایل دیگر از۴۲۲ source با build برابرند. head نهایی/remote readback و همه blob/mode در git-push-verification.json/CURRENT؛ sourceZIP/delivery digest/CRC/checksum و patch واقعی روی مبنای مرحله۲۶ کنترل می‌شوند. main/merge/release/deploy ثابت، PR45 draft و privateSMS خارج Git/CI/fixture/بسته است.

## خطاهای ابزار و اصلاح

ساخت runner در نخستین تلاش host/UI موفق شد؛ خطای تولیدی کامپایل/آزمون دیده نشد. verifier محلی ابتدا زیرپوشه testDebugUnitTest مسیر XML را در نظر نگرفت و FileNotFoundError داد؛ مسیر واقعی artifact اصلاح شد و همان۳۴ XML بدون تغییر آزمون تأیید شد. این خطای ابزار از شکست KVM و نتیجه محصول جدا است.

## تاریخچه تا مرحله۲۶ — تاریخی؛ وضعیت بالا مقدم است

# مرحلهٔ۲۶ — بازگردانی امن هدف و گردش‌های وابسته

وضعیت: host، رابط و ساخت موفق؛ native کامپایل/صفر اجرا به دلیل مجوز KVM. APK آزمایشی و PR45 باز/draft.

مبنا مرحله۲۵/head2c556d10147aaa81b8638222487e67f49d8125d0/tree dcc86d607253d1b307bb648c5850c87b516a766d/۴۱۴blob و mode از GitHub زنده تأیید شد. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main ثابت است.

دامنه: FinancialGoalRepository، یک query همه گردش‌های هدف با ترتیب id، رسید RAM GoalUndoReceipt و مسیر واقعی FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi/GoalEditorSheet/GoalMovementSheet/GoalDetailsSheet. schema10/entity/payload/backup/server تغییر نمی‌کنند؛ بودجه و دارایی مرحله۲۵ حفظ می‌شوند.

saveGoalWithUndo، setStatusWithUndo، deleteGoalWithUndo، addMovementWithUndo و deleteMovementWithUndo پیش از اثر raw/owned caller transaction را رد می‌کنند. snapshot هدف/گردش ورودی باید با رکورد فعلی برابر باشد؛ ذخیره goalId ناموجود/حذف‌شده دیگر UUID جدید یا resurrect نمی‌سازد. expected هدف، parent است؛ childهای فعلی زیر همان Room transaction ثبت می‌شوند، نه لیست فعال قدیمی صفحه. اگر server فقط child را تغییر داده باشد، عمل جدید روی مجموعهٔ فعلی انجام می‌شود؛ undo همان مجموعهٔ واقعی را کنترل می‌کند.

رسید شامل before/after واقعی هدف و همهٔ childهای فعال و حذف‌شده با ترتیب id است؛ فهرست‌ها کپی و unmodifiable، DB instance یکسان، Mutex/consumed داخلی و اعتبار صرفاً RAM. undo عضویت و همه fields parent/children را دقیق تطبیق می‌دهد؛ server/local تغییر جدید، tombstone اضافه یا hard-delete مانع است. فقط childهای متعلق به همان تغییر بازگردانده می‌شوند؛ child قدیمی حذف‌شده فعال نمی‌شود. movement جدید در undo tombstone می‌شود؛ hard-delete جدید نداریم. parent id/createdAt و child id/goalId/createdAt حفظ می‌شوند. status از مانده نهایی و target/status پیش از تغییر مشتق می‌شود. receipt فقط بعد از commit مصرف می‌شود؛ شکست marker همه نوشته‌ها را rollback می‌کند و امکان retry حفظ می‌شود.

revision parent در همه حرکت‌های محلی افزایش می‌یابد حتی بدون تغییر status؛ child تغییرکرده نیز revision افزایشی دارد. Long.MAX_VALUE بدون نوشتن و پیش از اثر رد می‌شود؛ child تغییرنکرده MAX حذف‌شده محفوظ است. حذف هدف فقط childهای فعال را tombstone می‌کند؛ preflight revision همه قبل از نوشتن انجام می‌شود. حذف واریزِ مصرف‌شده نمی‌تواند مانده منفی بسازد؛ واریز/برداشت Math.addExact و مانده BigInteger کل signed rows برای جلوگیری از overflow میانی/SQLite SUM دارد. مجموع منفی یا بیشتر از Long.MAX_VALUE رد می‌شود. APIهای قدیمی restoreGoalSnapshot/restoreDeletedGoal/restoreMovement حذف شده‌اند؛ plain saveGoal/setStatus/deleteGoal/addMovement/deleteMovement برای ترکیب Room باقی‌اند و بدون expected UI هستند.

رابط همه mutationها را با رسید واقعی به undo وصل می‌کند؛ creation/movement undo دیگر حذف معمولی snapshot صفحه نیست. نتیجه ناموفق ذخیره، فرم باز و خطای inline؛ رد حذف/تغییر وضعیت/حرکت پیام واقعی و بدون undo؛ حذف ردشده goal details را باز نگه می‌دارد. متن وضعیت از status واقعی receipt.after است. هدف و فرم واریز/برداشت پیمایش عمودی دارند. enqueue فقط پس از mutation/undo موفق؛ intent scheduling است نه per-row ACK.

۳۶ آزمون جدید host واقعی file-backed Room و ۳۶ body native معادل SQLCipher، به‌علاوه۸ آزمون component صفحه واقعی تعریف شده‌اند. callback در component مصنوعی است؛ full navigation/device پذیرش نشده. gate اجباری native انتظار۲۴۱روش/۱۹کلاس دارد. شمارش نهایی فقط از XML این ساخت و APK واقعی؛ native compile را اجرای موفق ندانید. private SMS خارج Git/CI/test fixture/بسته است.

باقی: native SQLCipher/دستگاه، نصب/ارتقا، kill/WorkManager/notification، profile change/recovery و lock-order، TalkBack/navigation، undo بودجه/دارایی/هدف بعد از restart، staging دوکلاینت با حفظ هر دو conflict و انتخاب کاربر، release acceptance. پوشش marker دیگر producerها LearningRule/rule replacement/اقساط دستی/synced suggestions و legacy PENDING؛ scheduling blocking submit/listener/checkpoint قبل از IO. همچنین تثبیت ساعت بعضی screenshot fixtureهای قبلی برای جلوگیری از تغییر نسبی امروز/دیروز باقی است. Android build فقط self-hosted Linux/x64؛ main/merge/release/deploy/runner admin تغییر نکند.
# خطای اجرای اولیه و اصلاح

اجرای 37278756381 هنگام کامپایل با named argument قدیمی id در اتصال FinanceManagerAppUi به saveGoal شکست خورد. نام به expected اصلاح شد؛ آزمون‌ها تغییر نکردند. نتیجه اجرای تازه مرجع پذیرش است.


## شواهد نهایی

ساخت 0913ff2beaf68a99abcbbd308eee2cb3f3f9df10/tree c8ff20e2684a19c3c1619b65127cda37af733cdf، [self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37279395680) و job 111663671045. ۵۲۸ host/۷۰کلاس،۴۸سرور،۹CI و۸۴رابط/۱۳کلاس با failure/error/skip صفر موفق‌اند. ۳۶ روش Room/file واقعی و body native معادل دقیق تطبیق یافت؛۸ component با callback مصنوعی روی صفحه واقعی‌اند. Kotlin debug/release، Room/KSP/schema10 بدون تغییر، lintRelease و APK/instrumentation موفق. package مستقل com.personal.financemanager.experimental، version2.6.0-test/code27، min26/target36/compile37 و امضا برابر مرحله۲۵؛ نصب/ارتقا واقعی تأیید نشده.

APK 30255906بایت/SHA256 122dd3f16f2e287bf79f2c0605a2b12a914211fae64ab5cd37c1c2089f8b5505؛ instrumentation 694326بایت/SHA256 99c3e29c1a4167b19b6d29b14240592529fe8c05fc0bd6471c24b8d273f8697a. GitHub digest/CRC، تمام checksums، BUILD_ID، امضا/package و DEX actual تأیید شدند؛ invoke marker در۶coroutine saveGoal/setStatus/deleteGoal/addMovement/deleteMovement/undo واقعی وجود دارد. marker per-row ACK نیست.

workflow فقط gate اجباری KVM(permission_denied/errno13) شکست دارد؛۲۴۱native/۱۹کلاس DEX تأیید/صفر اجرا. gate/runneradmin تغییر نکرد؛ APK آزمایشی طبق سیاست موجود قبل از پذیرش دستگاه ساخته شد. شش benchmark مصنوعی۲۰هزاررکورد فقط host.۵۳PNG: 49 برابر مرحله۲۵ و4 متفاوت/تازه مستقیم دیده شدند؛ screenshot جای TalkBack/navigation/device نیست.

بعد از build فقط۳سند PHASE26_GOAL_UNDO_FA.md، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تغییر می‌کنند؛۴۱۶فایل دیگر از۴۱۹ با source ساخت برابرند. head/ref/tree نهایی در git-push-verification.json و CURRENT کنار APK؛ raw byte/mode همه419 source، patch روی مبنای مرحله۲۵، sourceZIP/delivery CRC/checksums پس از push بازخوانی می‌شوند. private SMS در Git/CI/بسته نیست؛ main/merge/release/deploy ثابت و PR45 draft.

## ادامه با AI دیگر — مرجع جاری مرحله۲۶

سورس D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase26؛ خروجی D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase26-2026-10-05. مبنا مرحله۲۵/head2c556d10147aaa81b8638222487e67f49d8125d0. مرحله۲۶: رسید کامل هدف و همه گردش‌ها، تطبیق عضویت/fields، رد stale/مصرف پس از commit، revision افزایشی parent در هر child mutation، child تغییرکرده، مانده معتبر/overflow guard، UI callback truthful/inline/scroll،۳۶host/۳۶native/۸component جدید. ۴۱۹ source/۱۷ مسیر تغییر؛ buildmanifest و validation-status نتایج واقعی؛ CURRENT و رسید Git head نهایی دارند.

GoalUndoReceipt.database/before/after/beforeMovements/afterMovements با کپی unmodifiable و Mutex/consumed؛ APIها saveGoalWithUndo/setStatusWithUndo/deleteGoalWithUndo/addMovementWithUndo/deleteMovementWithUndo/undo. query getForGoal شامل فعال و tombstone با ترتیب id. undo نه hard-delete می‌کند نه child قدیمی حذف‌شده را فعال می‌کند؛ owned fields برگشت، id/createdAt/goalId محفوظ و status از balance نهایی محاسبه می‌شود. receipt RAM فقط همین DB instance؛ بعد از restart/reopen معتبر نیست. server echo کامل مجاز، server child membership یا fields حتی revision یکسان رد می‌شود. API plain composition باقی، ولی outside expected UI؛ parent ناموجود/حذف‌شده save نمی‌شود. مجموع BigInteger بدون overflow میانی و Math.addExact واریز/برداشت؛ حذف واریز مصرف‌شده رد می‌شود.

ادامه اولویت: پوشش marker LearningRule/rule replacement، اقساط دستی و synced suggestions و legacy PENDING با transaction owner؛ سپس scheduling blocking submit/listener و checkpoint پیش از IO، profile/lock order و ترکیب RAM receipt. پذیرش SQLCipher native، install/upgrade، kill/WorkManager/notification، TalkBack/navigation، persistent undo بودجه/دارایی/هدف، دو کلاینت staging با conflict حفظ هر دو نسخه/انتخاب کاربر، release acceptance باز است. ساعت fixture بعضی screenshotهای قدیمی نسبی است؛ clock ثابت کردن و آزمون امروز/دیروز جداگانه بهبود بعدی است.

خطاها و ابزارها: snapshot .git ندارد؛ GitHub plugin parent زنده/nonforce/refreadback/allblobmode. UTF8/CRLF و schema بدون newline حفظ شود. Android build فقط self-hosted Linux/x64؛ KVM errno13 را native pass ندانید و runneradmin تغییر ندهید. native gate۲۴۱/۱۹ الزامی حفظ شود. اسکریپت‌های setup/connect-ui/migrate-tests/prepare-native/prepare-docs را از ابتدا روی modified source اجرا نکنید. FetchArtifact download exit0، سپس digest/CRC/checksum؛ signed URL در گزارش نیست. prior-attempt و workflow summary هر اصلاح واقعی ساخت را ثبت می‌کنند. Python review venv، Java17/APKtools phase4. corpusSMS فقط محلی، هیچ accuracy ادعا بدون label. main/merge/release/deploy ثابت. Budget/Wealth production data source byte-identical مرحله۲۵؛ UI signature wealth test فقط migration callback هدف دارد.

## تاریخچه تا مرحله۲۵ — تاریخی؛ وضعیت بالا مقدم است

# مرحلهٔ۲۵ — بازگردانی امن دارایی، بدهی و طلب

وضعیت: host، رابط و ساخت موفق‌اند؛ native صرفاً کامپایل شده و به دلیل مجوز KVM اجرا نشده است. APK آزمایشی و PR45 باز/draft است.

دامنهٔ این مرحله WealthRepository و مسیر واقعی دارایی در رابط است. saveWithUndo با expected snapshot کامل و deleteWithUndo در transaction، before واقعی و after واقعی می‌گیرند؛ رسید فقط پس از commit بیرونی به caller برمی‌گردد. snapshot ناموجود/حذف‌شده یا تغییرکرده نمی‌تواند در مسیر UI مورد جدید بسازد یا حذف قدیمی را برگرداند. old restore(snapshot) حذف شده است. ساخت نیز با receipt به tombstone همان revision تبدیل می‌شود و حذف معمولیِ snapshot صفحه نیست.

WealthUndoReceipt در حافظه، دارای before/after immutable، متصل به همان DB و دارای Mutex/consumed است. undo فقط current==after را قبول می‌کند و fields متعلق به تغییر (kind/title/category/amount/note/includeInNetWorth/deletedAt) را بازمی‌گرداند؛ id/createdAt جاری حفظ می‌شوند و updatedAt تازه افزایشی است. مصرف رسید فقط پس از commit موفق است؛ marker failure داده و نشان را rollback می‌کند و receipt قابل retry باقی می‌ماند. caller outer خام/owned حتی با dispatcher متفاوت پیش از اثر رد می‌شود. revision محلی از قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. حذف تکراریِ tombstone اکنون بدون اثر/نشان تازه رد می‌شود. plain save/delete هنوز برای ترکیب Room باقی‌اند؛ plain save خارج قرارداد expected UI است.

FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi رسید واقعی و callback Boolean undo را ردوبدل می‌کنند. رد حذف، پیام موفقیت/undo نمی‌دهد؛ رد undo پیام تغییر نسخه دارد. رد ذخیره فرم را باز نگه می‌دارد و خطا داخل WealthEditorSheet دیده می‌شود. scheduling فقط برای mutation/undo موفق بعد از بازگشت repository است. receipt در RAM است و پس از restart یا DB instance تازه معتبر نیست؛ پایداری undo دارایی ادعا نشده. schema10/entity/payload/backup تغییر نمی‌کنند؛ سرور/بودجه/هدف نیز در این مرحله تغییر نمی‌کنند.

۲۴ آزمون host واقعی Room و ۲۴ معادل encrypted native، و۴ آزمون component صفحهٔ واقعی دارایی تعریف شده‌اند. شمارش و نتیجهٔ نهایی از XML و APK واقعی پس از workflow ثبت می‌شود؛ native کامپایل‌شده را pass اجرا ندانید.

مرحله بعد حفاظت هدف/حرکت هدف با روابط child و derived status است. device SQLCipher/kill/WorkManager/notification، install/upgrade، navigation/TalkBack و staging دوکلاینت باقی‌اند. Android build فقط self-hosted Linux/x64؛ corpus پیامک خصوصی خارج Git/CI/fixture/بسته؛ main/PRdraft/merge/release/deploy/runneradmin بدون تغییر.
# اصلاح پس از اولین اجرای runner

اجرای 37273345985 در ساخت APK موفق شد؛ ۲ آزمون ویرایش فرم با خطای Scroll SemanticsAction شکست خوردند. ستون فرم مورد مالی امکان پیمایش نداشت. پیمایش عمودی به همین فرم افزوده شد تا دکمه ذخیره و پیام خطا در فضای محدود قابل دسترسی باشند؛ آزمون‌ها حذف یا ضعیف نشدند. اجرای جدید ملاک تحویل است.



## شواهد نهایی

ساخت fc4c327557a542a5fe25f98d14f228e6ac7f6dc4، tree 8536a4cccc2a650db2919dfddf6b1fd1c3212478؛ [اجرای self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37274463151)، job 111648329420. ۴۹۲ host در۶۹کلاس،۴۸سرور،۹ابزارCI و۷۶رابط در۱۲کلاس با failure/error/skip صفر موفق‌اند. ۲۴ روش جدید واقعی Room به XML تطبیق یافت؛ ۲۴ body native معادل‌اند. ۹CI محلی و runner یک شمارش‌اند. چهار آزمون جدید component صفحهٔ واقعی دارایی، انتقال expected/رسید، رد حذف/undo و خطای درون فرم را می‌سنجند؛ callback در این چهار تست مصنوعی است و پذیرش کامل navigation/دستگاه نیست.

Kotlin debug/release، lintRelease، KSP/Room، schema10 بدون تغییر و هر دو APK موفق. package مستقل com.personal.financemanager.experimental، version2.6.0-test/code27، min26/target36/compile37 و امضا برابر مرحله۲۴. APK 30255906بایت/SHA256 fbdd53ab89918595d48e5b0c74336b3faba2083a970b350c4a413b3095844ea6؛ instrumentation 648082بایت/SHA256 40ab5fa8d6fcb04e18c08072559f1b751a8fee4be5d0b64941350224d4d60760. CRC، GitHub digest، همهٔ checksums، BUILD_ID، امضا/package بررسی شدند. DEX واقعی APK با مرحله۲۴ تفاوت دارد؛ invoke نوشتن marker در coroutineهای save/delete/undo دارایی با dexdump تأیید شد. نصب/ارتقا پذیرفته نشده.

کل workflow فقط در gate اجباری KVM(permission_denied/errno13) شکست خورد؛ ۲۰۵native در۱۸کلاس در DEX تأیید/صفر اجرا. gate و runner permission تغییر نکردند؛ APK آزمایشی طبق سیاست موجود پیش از gate آماده شد. ۵۲PNG؛ 42 برابر مرحله۲۴ و 10 متفاوت/تازه مستقیم دیده شدند. شش benchmark۲۰هزاررکورد صرفاً host مصنوعی‌اند. screenshot/semantics جای TalkBack/navigation واقعی نیست.

پس از build فقط همین سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تغییر می‌کنند؛ دیگر۴۱۱فایل از۴۱۴ با source ساخت برابرند. head/tree/ref نهایی و تمام blob/mode در git-push-verification.json و CURRENT کنار APK؛ source ZIP و patch واقعی روی مبنای مرحله۲۴ با تطبیق bytes/modes و CRC/checksum تأیید می‌شوند. main/merge/release/deploy ثابت و PR45 draft است. corpus SMS واقعی خارج Git/CI/fixture/بسته است.

## ادامهٔ کار با AI دیگر

سورس D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-fixes-phase25؛ خروجی D:\AI\Chatgpt\Farkha\ModiriatMaliAndroid-phase25-2026-10-05. مبنا مرحله۲۴/head70341dbb35bcdf329f087ee45e805f4569ba0298/۴۰۹blob با GitHub تازه تطبیق یافت. مرحله۲۵ ۴۱۴فایل/۱۵مسیر تغییر؛ CURRENT و رسید Git مرجع head نهایی‌اند؛ buildmanifest و validation-status.json شواهد واقعی‌اند.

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
- مرحله۲۵: رسید RAM برای undo دارایی/بدهی/طلب در ساخت/ویرایش/حذف؛ revision افزایشی، رد caller outer، مصرف پس از commit و rollback نشان؛ callback واقعی صفحه و خطای inline فرم؛۲۴host/۲۴native/۴component تازه.

مسیرها: WealthUndoReceipt.kt با constructor داخلی، DB reference، before/after immutable و Mutex/consumed داخلی؛ WealthRepository.saveWithUndo(expected,...)/deleteWithUndo/undo و nextWealthRevision. restore(snapshot) حذف شد. APIهای رسید standalone هستند و raw/owned outer حتی با dispatcher تغییرکرده پیش از effect رد می‌شود؛ plain save/delete همچنان برای ترکیب Room هستند ولی خارج قرارداد expected UI. plain save با id ناموجود هنوز رفتار قدیمی تولید UUID دارد؛ UI از saveWithUndo با expected کامل استفاده می‌کند و expected ناموجود/حذف‌شده را رد می‌کند. حذف tombstone بی‌اثر است؛ no-op همهٔ editها اضافه نشده. undo فقط current==after است و owned fields را از before واقعی بازمی‌گرداند؛ id/createdAt جاری حفظ می‌شوند. server تغییرکرده یا revision جدیدتر باعث رد می‌شود؛ echo کامل برابر مجاز است؛ تاریخچهٔ هر SQL خارج repository ثبت نمی‌شود.

رسید در RAM و فقط همان DB instance معتبر است. آن را persist/export/sync نکنید؛ بعد از restart/reopen از آن استفاده نکنید و undo پایدار ادعا نکنید. هر receipt همزمان فقط یک مصرف دارد؛ مصرف پس از commit است؛ شکست marker داده/intent را rollback می‌کند و receipt قابل retry می‌ماند. generation جدیدِ نشان sync بعد از undo معتبر ساخته می‌شود؛ رد undo داده و نسل نشان را دست نمی‌زند. DB marker scheduling intent است، نه per-row outbox/ACK همهٔ رکوردها. schema10 و financial entities/payload/backup بی‌تغییرند. BudgetRepository/BudgetUndoReceipt و FinancialGoalRepository کاملاً برابر مرحله۲۴اند.

FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi expected واقعی و receipt/callback Boolean undo را ردوبدل می‌کنند. creation undo دیگر delete معمولی نیست. رد حذف/undo پیام درست دارد؛ رد save فرم را باز نگه می‌دارد و WealthEditorSheet.errorMessage داخل همان فرم دیده می‌شود؛ خطا با بازکردن فرم تازه پاک می‌شود. wealth-list testTag صرفاً برای semantics آزمون است. scheduling بعد از repository فقط برای mutation/undo موفق. چهار component تست callback مصنوعی دارند؛ ۲۴ host، Room/file واقعی دارند؛ ۲۰۵native صرفاً کامپایل است.

اولویت مرحله بعد: حفاظت FinancialGoalRepository/GoalMovement با before/after واقعی همهٔ childها، status مشتق‌شده، balance و withdrawal، رد stale snapshot، RAM receipt/مصرف پس از commit و caller outer. هنوز restoreGoalSnapshot/restoreDeletedGoal/restoreMovement قدیمی‌اند. device SQLCipher۲۰۵/۱۸، install/upgrade، kill/WorkManager/notification، profile change/recovery، TalkBack/navigation، undo restart، staging دو کلاینت با حفظ هر دو conflict/انتخاب کاربر و release acceptance باقی‌اند. پوشش marker برای LearningRule/rule replace/اقساط دستی/synced suggestions، legacy PENDING، ترکیب RAM receipt/profile/lock order، blocking submit/listener و checkpoint هشدار پیش از IO نیز باقی‌اند.

حفاظت‌های قبلی حفظ شوند: dedupe ملت و رسید فروشنده/tombstone؛ preview readonly/unknown encrypted purge؛ transfer principal خارج expense/income و fee یک‌بار؛ installment stable ID/full-pull guard؛ transaction delete undo پایدار hashed slot، edit receipt/revision/owned fields و بودجه RAM receipt؛ conflict هر دو نسخه/انتخاب کاربر؛ outer financial owner/rollback-only/defer enqueue؛ scheduling monitor/retry admission/deadline/late-future guard/checkpoint۴بایت noBackup؛ intent نسل DB و HTTPS startup بدون replay و worker compare-delete بعد از تلاش sync موفق/نشست یکسان. اسناد مراحل قبلی مرجع تاریخی‌اند؛ آمار آنها به آزمون تازه جمع نشود.

خطاها/ابزارها: snapshot .git ندارد؛ GitHub plugin با parent زنده/nonforce، ref readback و تمام blob/mode. UTF8/CRLF/schema بی‌newline دست‌نخورده حفظ شود. implement-phase25.py در تطبیق دقیق indentation یک UI متوقف شد؛ continuation فقط tail ناتمام را انجام داد و reset خطای فرم جداگانه اضافه شد. این اسکریپت‌ها و prepare-native/prepare-tools را از اول روی modified source اجرا نکنید. Android build فقط self-hosted Linux/x64؛ Python review.venv/Java17/APKtools phase4. FetchArtifact۶۰ثانیه read timeout/no overwrite/no URL log؛ verify فقط پس از download exit0 و GitHub digest. KVM errno13 محدودیت محیط است؛ native pass اعلام نشود و runner admin تغییر نکند. نه آزمون CI محلی و runner یک شمارش‌اند. privateSMS هرگز Git/CI/delivery؛ accuracy بدون label نداریم. main/PRdraft/merge/release/deploy بدون تغییر.
