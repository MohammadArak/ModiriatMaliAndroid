# مرحلهٔ۲۴ — بازگردانی امن بودجه

وضعیت: در حال آزمون روی self-hosted؛ نتیجهٔ ساخت این مرحله هنوز تأیید نشده است.

دامنه: ساخت/ویرایش بودجه، روشن/خاموش‌کردن هشدار، حذف و بازگردانی همان تغییر. BudgetUndoReceipt در حافظه و به همان FinanceDatabase متصل است؛ before واقعی در transaction و after واقعی پس از mutation گرفته می‌شوند و رسید فقط پس از commit بیرونی به caller می‌رسد. API رسید و مصرف رسید، caller transaction خام/owned را پیش از mutation رد می‌کنند. عملیات معمولی budget همچنان transactionپذیرند. بازگردانی فقط با current == after، Mutex مشترک خود رسید و consumed=false انجام می‌شود؛ مصرف پس از commit موفق است. شکست نوشتن marker، داده و نشان را rollback می‌کند و رسید قابل retry می‌ماند. timestamp محلی از revision قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. API قدیمی restore(snapshot) حذف شده؛ ساخت نیز با همین undo به tombstone نسخهٔ جاری تبدیل می‌شود، نه حذف معمولیِ یک snapshot قدیمی. بازگردانیِ احیای بودجه، deletedAt قبلی را نگه می‌دارد.

خواندن و merge سرور بودجه اکنون یک transaction هستند؛ merge نشان محلی نمی‌سازد/مصرف نمی‌کند. echo برابر، undo را باطل نمی‌کند؛ هر تغییر واقعی یا revision جدیدتر محلی/سرور باعث رد می‌شود. دادهٔ کاربر، schema10، sync payload، backup و اقلام مالی جدید نداریم. receipt دادهٔ RAM است؛ بعد از restart/reopen معتبر نیست و دوام undo بودجه ادعا نشده. raw DAO و rollbackهای caller بیرون قرارداد رسید هستند.

ViewModel و صفحهٔ گزارش‌ها رسید واقعی را ردوبدل می‌کنند؛ ویرایش/فعال‌کردن/حذفِ snapshot قدیمی رد می‌شود. رد عملیات، پیام موفقیت/بازگردانی نمی‌سازد؛ رد undo پیام «بودجه تغییر کرده؛ بازگردانی انجام نشد.» دارد. scheduling فقط برای mutation/undo موفق پس از برگشت repository است. sync warning/monitorهای قبلی باقی‌اند.

۲۴ آزمون host واقعی Room، ۲۴ معادل encrypted native تعریف شده‌اند؛ چهار آزمون component روی صفحهٔ واقعی گزارش‌ها برای receipt/callback، رد حذف، رد undo و بازگردانیِ ساخت اضافه شده‌اند. شمارش و نتیجه باید از XML و APK واقعی پس از workflow خوانده شوند؛ کامپایل native جای اجرا نیست.

دارایی و هدف/حرکت هدف هنوز snapshot restore قبلی دارند و مرحلهٔ بعدند. پوشش سایر producers، device SQLCipher/kill/WorkManager، navigation/TalkBack، دو کلاینت staging و release acceptance باقی‌اند. main/PRdraft/merge/release/deploy/runner permissions تغییر نکند. Android build فقط self-hosted Linux/x64؛ corpus خصوصی پیامک هرگز Git/CI/fixture/delivery نشود.


---
# APK آزمایشی مرحله۲۳ — 2026-10-04

ساخت `4eda06393249ba799224af25a6d0adef42728a64`؛ModiriatMali-experimental.apk درexperimental-apk-4eda0639. package مستقل com.personal.financemanager.experimental،نسخه2.6.0-test/code27 وامضا برابرمرحله۲۲؛نصب/ارتقا گوشی هنوز پذیرفته نشده. CURRENTکنارAPK ازsnapshotداخلartifact تازه‌تر است.

درخواست ارسال بودجه،دارایی/بدهی وهدف/حرکت هدف اکنون همراه تغییر مالی ذخیره می‌شود. اگر برنامه پس ازثبت وپیش ازارسال بسته شود، شروع بعدی باHTTPSتنظیم‌شده همان بازیابی مرحله۲۲ را انجام می‌دهد؛مالی دوباره ثبت نمی‌شود. حذف/بازگردانی هدف شامل حرکت‌های وابسته با نشان دریک transaction است. mergeسرور نشان تازه نمی‌سازد. ظاهر ودرخواست‌های معمول صفحه‌ها تغییر نکردند. نشان،رسید تحویل همهٔ رکوردها نیست؛تعارض نیازمند انتخاب کاربر است.

۴۴۴آزمون برنامه،۴۸سرور،۹CI و۶۸رابط موفق‌اند.۱۵۷native صرفاًکامپایل/صفر اجرا؛workflow فقطدرgateمجوزKVMشکست خورد. APKآزمایشی وPR45draftاست. آزمون واقعیSQLCipher،نصب/ارتقا،اعلان/WorkManager،kill/restart،دو دستگاه وTalkBack/navigation باقی‌اند. آزمایش بعدی با دادهٔ مصنوعی و محیط آزمایشی باشد؛نسخه قبلی برای آزمون ارتقا حذف نشود. دادهٔ پیامک واقعی دربسته نیست.

SHA256 APK `17224ed3e9e6cceb3f762edd328eefdf62ff2123fd553abcb27adab094b2f437`. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنارAPK/ریشهٔ خروجی شامل مراحل قبلی،کارهای باقی‌مانده،خطاها وادامهٔ دقیق است؛headنهایی دررسیدGit درج شده.
