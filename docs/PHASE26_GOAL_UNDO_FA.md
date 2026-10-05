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
