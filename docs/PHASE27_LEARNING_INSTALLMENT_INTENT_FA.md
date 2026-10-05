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
