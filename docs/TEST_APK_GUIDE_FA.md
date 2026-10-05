# مرحلهٔ۲۶ — بازگردانی امن هدف و گردش‌های وابسته

وضعیت: در حال آزمون روی self-hosted؛ نتیجه این ساخت هنوز تأیید نشده است.

مبنا مرحله۲۵/head2c556d10147aaa81b8638222487e67f49d8125d0/tree dcc86d607253d1b307bb648c5850c87b516a766d/۴۱۴blob و mode از GitHub زنده تأیید شد. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main ثابت است.

دامنه: FinancialGoalRepository، یک query همه گردش‌های هدف با ترتیب id، رسید RAM GoalUndoReceipt و مسیر واقعی FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi/GoalEditorSheet/GoalMovementSheet/GoalDetailsSheet. schema10/entity/payload/backup/server تغییر نمی‌کنند؛ بودجه و دارایی مرحله۲۵ حفظ می‌شوند.

saveGoalWithUndo، setStatusWithUndo، deleteGoalWithUndo، addMovementWithUndo و deleteMovementWithUndo پیش از اثر raw/owned caller transaction را رد می‌کنند. snapshot هدف/گردش ورودی باید با رکورد فعلی برابر باشد؛ ذخیره goalId ناموجود/حذف‌شده دیگر UUID جدید یا resurrect نمی‌سازد. expected هدف، parent است؛ childهای فعلی زیر همان Room transaction ثبت می‌شوند، نه لیست فعال قدیمی صفحه. اگر server فقط child را تغییر داده باشد، عمل جدید روی مجموعهٔ فعلی انجام می‌شود؛ undo همان مجموعهٔ واقعی را کنترل می‌کند.

رسید شامل before/after واقعی هدف و همهٔ childهای فعال و حذف‌شده با ترتیب id است؛ فهرست‌ها کپی و unmodifiable، DB instance یکسان، Mutex/consumed داخلی و اعتبار صرفاً RAM. undo عضویت و همه fields parent/children را دقیق تطبیق می‌دهد؛ server/local تغییر جدید، tombstone اضافه یا hard-delete مانع است. فقط childهای متعلق به همان تغییر بازگردانده می‌شوند؛ child قدیمی حذف‌شده فعال نمی‌شود. movement جدید در undo tombstone می‌شود؛ hard-delete جدید نداریم. parent id/createdAt و child id/goalId/createdAt حفظ می‌شوند. status از مانده نهایی و target/status پیش از تغییر مشتق می‌شود. receipt فقط بعد از commit مصرف می‌شود؛ شکست marker همه نوشته‌ها را rollback می‌کند و امکان retry حفظ می‌شود.

revision parent در همه حرکت‌های محلی افزایش می‌یابد حتی بدون تغییر status؛ child تغییرکرده نیز revision افزایشی دارد. Long.MAX_VALUE بدون نوشتن و پیش از اثر رد می‌شود؛ child تغییرنکرده MAX حذف‌شده محفوظ است. حذف هدف فقط childهای فعال را tombstone می‌کند؛ preflight revision همه قبل از نوشتن انجام می‌شود. حذف واریزِ مصرف‌شده نمی‌تواند مانده منفی بسازد؛ واریز/برداشت Math.addExact و مانده BigInteger کل signed rows برای جلوگیری از overflow میانی/SQLite SUM دارد. مجموع منفی یا بیشتر از Long.MAX_VALUE رد می‌شود. APIهای قدیمی restoreGoalSnapshot/restoreDeletedGoal/restoreMovement حذف شده‌اند؛ plain saveGoal/setStatus/deleteGoal/addMovement/deleteMovement برای ترکیب Room باقی‌اند و بدون expected UI هستند.

رابط همه mutationها را با رسید واقعی به undo وصل می‌کند؛ creation/movement undo دیگر حذف معمولی snapshot صفحه نیست. نتیجه ناموفق ذخیره، فرم باز و خطای inline؛ رد حذف/تغییر وضعیت/حرکت پیام واقعی و بدون undo؛ حذف ردشده goal details را باز نگه می‌دارد. متن وضعیت از status واقعی receipt.after است. هدف و فرم واریز/برداشت پیمایش عمودی دارند. enqueue فقط پس از mutation/undo موفق؛ intent scheduling است نه per-row ACK.

۳۶ آزمون جدید host واقعی file-backed Room و ۳۶ body native معادل SQLCipher، به‌علاوه۸ آزمون component صفحه واقعی تعریف شده‌اند. callback در component مصنوعی است؛ full navigation/device پذیرش نشده. gate اجباری native انتظار۲۴۱روش/۱۹کلاس دارد. شمارش نهایی فقط از XML این ساخت و APK واقعی؛ native compile را اجرای موفق ندانید. private SMS خارج Git/CI/test fixture/بسته است.

باقی: native SQLCipher/دستگاه، نصب/ارتقا، kill/WorkManager/notification، profile change/recovery و lock-order، TalkBack/navigation، undo بودجه/دارایی/هدف بعد از restart، staging دوکلاینت با حفظ هر دو conflict و انتخاب کاربر، release acceptance. پوشش marker دیگر producerها LearningRule/rule replacement/اقساط دستی/synced suggestions و legacy PENDING؛ scheduling blocking submit/listener/checkpoint قبل از IO. همچنین تثبیت ساعت بعضی screenshot fixtureهای قبلی برای جلوگیری از تغییر نسبی امروز/دیروز باقی است. Android build فقط self-hosted Linux/x64؛ main/merge/release/deploy/runner admin تغییر نکند.


---
## تاریخچه مرحله۲۵ — مرجع تاریخی

# APK آزمایشی مرحله۲۵ — 2026-10-05

ساخت fc4c327557a542a5fe25f98d14f228e6ac7f6dc4؛ ModiriatMali-experimental.apk در experimental-apk-fc4c3275. package مستقل com.personal.financemanager.experimental، نسخه2.6.0-test/code27 و امضا برابر مرحله۲۴. نصب/ارتقا واقعی هنوز تأیید نشده. CURRENT کنار APK از snapshot داخلی artifact تازه‌تر است.

بازگردانی دارایی، بدهی و طلب اکنون فقط همان نسخهٔ ثبت‌شده را می‌پذیرد؛ تغییر جدیدتر حفظ می‌شود. بازگردانی ساخت نیز به همان رسید متصل است. رد ذخیره فرم را باز نگه می‌دارد و خطا داخل فرم نمایش می‌یابد؛ رد حذف/بازگردانی پیام روشن دارد. رسید RAM و پس از restart معتبر نیست؛ هدف و حرکت هدف هنوز مرحله بعدند.

۴۹۲آزمون برنامه،۴۸سرور،۹CI و۷۶رابط موفق؛۲۰۵native صرفاً کامپایل/صفر اجرا، workflow فقط در KVM errno13 متوقف‌شده. SQLCipher دستگاه، install/upgrade، kill/restart، WorkManager/اعلان، TalkBack/navigation و دو کلاینت staging باقی‌اند؛ PR draft و APK آزمایشی. با fixture مصنوعی و محیط آزمایشی تست شود؛ نسخه قبلی برای upgrade حذف نشود.

SHA256 APK fbdd53ab89918595d48e5b0c74336b3faba2083a970b350c4a413b3095844ea6. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنار APK و ریشهٔ خروجی شامل تمام مراحل، باقی‌مانده و خطاست؛ head نهایی در رسید Git. دادهٔ SMS واقعی در بسته نیست.
