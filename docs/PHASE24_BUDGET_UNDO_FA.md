# مرحلهٔ۲۴ — بازگردانی امن بودجه

وضعیت: host، رابط و ساخت موفق‌اند؛ native صرفاً کامپایل شده و به دلیل مجوز KVM اجرا نشده است. APK آزمایشی و PR45 باز/draft است.

دامنه: ساخت/ویرایش بودجه، روشن/خاموش‌کردن هشدار، حذف و بازگردانی همان تغییر. BudgetUndoReceipt در حافظه و به همان FinanceDatabase متصل است؛ before واقعی در transaction و after واقعی پس از mutation گرفته می‌شوند و رسید فقط پس از commit بیرونی به caller می‌رسد. API رسید و مصرف رسید، caller transaction خام/owned را پیش از mutation رد می‌کنند. عملیات معمولی budget همچنان transactionپذیرند. بازگردانی فقط با current == after، Mutex مشترک خود رسید و consumed=false انجام می‌شود؛ مصرف پس از commit موفق است. شکست نوشتن marker، داده و نشان را rollback می‌کند و رسید قابل retry می‌ماند. timestamp محلی از revision قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. API قدیمی restore(snapshot) حذف شده؛ ساخت نیز با همین undo به tombstone نسخهٔ جاری تبدیل می‌شود، نه حذف معمولیِ یک snapshot قدیمی. بازگردانیِ احیای بودجه، deletedAt قبلی را نگه می‌دارد.

خواندن و merge سرور بودجه اکنون یک transaction هستند؛ merge نشان محلی نمی‌سازد/مصرف نمی‌کند. echo برابر، undo را باطل نمی‌کند؛ هر تغییر واقعی یا revision جدیدتر محلی/سرور باعث رد می‌شود. دادهٔ کاربر، schema10، sync payload، backup و اقلام مالی جدید نداریم. receipt دادهٔ RAM است؛ بعد از restart/reopen معتبر نیست و دوام undo بودجه ادعا نشده. raw DAO و rollbackهای caller بیرون قرارداد رسید هستند.

ViewModel و صفحهٔ گزارش‌ها رسید واقعی را ردوبدل می‌کنند؛ ویرایش/فعال‌کردن/حذفِ snapshot قدیمی رد می‌شود. رد عملیات، پیام موفقیت/بازگردانی نمی‌سازد؛ رد undo پیام «بودجه تغییر کرده؛ بازگردانی انجام نشد.» دارد. scheduling فقط برای mutation/undo موفق پس از برگشت repository است. sync warning/monitorهای قبلی باقی‌اند.

۲۴ آزمون host واقعی Room، ۲۴ معادل encrypted native تعریف شده‌اند؛ چهار آزمون component روی صفحهٔ واقعی گزارش‌ها برای receipt/callback، رد حذف، رد undo و بازگردانیِ ساخت اضافه شده‌اند. شمارش و نتیجه باید از XML و APK واقعی پس از workflow خوانده شوند؛ کامپایل native جای اجرا نیست.

دارایی و هدف/حرکت هدف هنوز snapshot restore قبلی دارند و مرحلهٔ بعدند. پوشش سایر producers، device SQLCipher/kill/WorkManager، navigation/TalkBack، دو کلاینت staging و release acceptance باقی‌اند. main/PRdraft/merge/release/deploy/runner permissions تغییر نکند. Android build فقط self-hosted Linux/x64؛ corpus خصوصی پیامک هرگز Git/CI/fixture/delivery نشود.


## شواهد نهایی

ساخت 27b298c624d5080d7257af3e89fcc10da455911a، tree d503fdcaf95eed3cdf0c0174617779bc60f04969؛ [اجرای self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37218320731)، job 111483309344. ۴۶۸ host در۶۸کلاس،۴۸سرور،۹ابزارCI و۷۲رابط در۱۱کلاس با failure/error/skip صفر موفق‌اند. ۲۴ روش جدید واقعی Room به XML تطبیق یافت؛ ۲۴ body native معادل‌اند. ۹CI محلی و runner یک شمارش‌اند. چهار آزمون جدید رابط، صفحهٔ واقعی گزارش‌ها و callback/رسید/رد حذف/رد بازگردانی را می‌سنجند؛ داده مصنوعی و پذیرش کامل دستگاه نیستند.

Kotlin debug/release، lintRelease، KSP/Room و schema10 بدون تغییر، هر دو APK موفق. package مستقل com.personal.financemanager.experimental، version2.6.0-test/code27، min26/target36/compile37 و امضا برابر مرحله۲۳. APK 30239522بایت/SHA256 6dab0e2ff06c88b3d9526c22b8e74291fc2cb3dc681a8578f8d9f7614ac91781؛ instrumentation 622858بایت/SHA256 88374241b90b52bf78b2173e276d93946d4f881c7af4360f12434cd391dc7dd0. CRC، GitHub digest، همهٔ checksums، BUILD_ID، امضا/package و حضور APIهای رسید در DEX واقعی بررسی شد. نصب/ارتقا پذیرفته نشده.

کل workflow فقط در gate اجباری KVM(permission_denied/errno13) شکست خورد؛ ۱۸۱native در۱۷کلاس در DEX تأیید/صفر اجرا. gate و runner permission تغییر نکردند؛ APK آزمایشی طبق سیاست موجود پیش از gate آماده شد. ۵۱PNG؛ 47 برابر مرحله۲۳ و 4 متفاوت/تازه مستقیم دیده شدند؛ screenshot/semantics جای TalkBack/navigation واقعی نیست. شش benchmark۲۰هزاررکورد صرفاً host مصنوعی‌اند.

پس از build فقط همین سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تغییر می‌کنند؛ دیگر۴۰۶فایل از۴۰۹ با source ساخت برابرند. head/tree/ref نهایی و تمام blob/mode در git-push-verification.json و CURRENT کنار APK، سورس و patch واقعی روی مبنای مرحله۲۳ در بستهٔ ZIP با CRC/checksum ثبت می‌شوند. main/merge/release/deploy ثابت، PR45 draft. corpus SMS واقعی خارج Git/CI/fixture/بسته است.
