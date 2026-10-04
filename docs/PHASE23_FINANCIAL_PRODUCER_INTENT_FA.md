# مرحلهٔ۲۳ — نشان ارسال برای بودجه، دارایی و هدف مالی

وضعیت: ساخت و آزمون‌های host موفق‌اند؛ native صرفاً کامپایل شده و به دلیل مجوز KVM اجرا نشده است. APK آزمایشی و PR45 باز/draft است.

مرحلهٔ۲۲ نشان scheduling intent را در همان پایگاه دادهٔ رمزگذاری‌شدهٔ تغییر مالی ذخیره کرد، ولی ذخیرهٔ بودجه، دارایی/بدهی و هدف/حرکت هدف هنوز فاقد این نشان بود؛ درخواست ارسال آن‌ها در FinanceViewModel پس از بازگشت repository انجام می‌شد. این مرحله نشان را همراه mutation همان سه repository در Room transaction ثبت می‌کند. توقف پس از commit و پیش از درخواست UI، پس از شروع بعدی با HTTPS تنظیم‌شده با همان recovery یک‌بارهٔ مرحلهٔ۲۲ پیگیری می‌شود؛ عملیات مالی تکرار نمی‌شود.

بودجه: set، enable/disable، delete و restore. دارایی/بدهی/مطالبه: save/edit، delete و restore. هدف: save/edit، status، restore snapshot، delete/restore همراه حرکت‌های وابسته، add/delete/restore movement همراه وضعیت مشتق‌شدهٔ هدف. خواندن و نوشتنِ محلی بودجه و دارایی اکنون در یک transaction هستند؛ هدف قبلاً transaction داشت و فقط نشان به آن افزوده شد. دو DAO هدف/حرکت تعداد سطرهای به‌روزشده در حذف هدف را برمی‌گردانند تا حذف فاقد اثر نشان نسازد؛ SQL و schema تغییر ندارند. constructor داخلی با FinanceDatabase برای آزمونِ پایگاه دادهٔ اختصاصی اضافه شد؛ constructor عمومی Context برقرار است.

ورودی نامعتبر، رکوردِ موردنیازِ ناموجود، عملیاتی که خود قرارداد قبلی رد می‌کرد، و حذف بدون سطرِ تغییرکرده، نشان تازه نمی‌سازند. BudgetRepository.upsertFromServer و مسیر merge سرورِ SyncV2Rows از قرارداد نشانِ تغییر محلی خارج‌اند؛ merge نه نشان تازه می‌سازد و نه نشان محلی قبلی را پاک می‌کند. نوشتن مستقیم DAO/SQL برای کاربر همچنان خارج این پوشش است. تکرارِ معتبر یک عملیات که طبق رفتار قبلی updatedAt/سطر را می‌نویسد، تغییر محلی محسوب می‌شود؛ این مرحله تشخیصِ no-op همهٔ عملیات را اضافه نمی‌کند.

enqueue در ViewModel، policy فوری APPEND_OR_REPLACE و دوره‌ای۶ساعت/UPDATE و monitorها تغییر نکرده‌اند. repositoryها در این مرحله enqueue تازه‌ای ندارند؛ marker درون transaction و enqueue موجودِ UI بعد از آن باقی است. callerای که خود عملیات scheduling را درون transaction اجرا کند به‌وسیلهٔ این تغییر خودکار به بعدِ commit منتقل نمی‌شود؛ برای ترکیب‌ها از قرارداد صریح قبلی و درخواست پس از commit استفاده شود. rollback بیرونی همهٔ mutationها و نشان را برمی‌گرداند؛ شکست نوشتن نشان اجازهٔ commit مالیِ آن عملیات را نمی‌دهد. پایان worker قدیمی نسل جدید را مصرف نمی‌کند.

این نشان یک UUID عملیاتی و فاقد دادهٔ مالی/پیامک/نشست/کلید است؛ per-row outbox یا ACK همهٔ رکوردها نیست. خارج financial backup/CSV/sync payload و خارج entityهای Room است؛ schema10 بدون تغییر است. marker قدیمیِ فاقد داده یا دادهٔ legacy بدون marker به‌طور خودکار کشف نمی‌شود. مدیریت conflict با حفظ هر دو نسخه و انتخاب کاربر پابرجاست. ظاهر، قواعد تشخیص پیامک، UI navigation و release acceptance در این مرحله تغییر نمی‌کنند.

شواهد آزمون و شناسه‌های واقعی ساخت در ادامه ثبت شده‌اند. آزمون host reopen/rollback و recovery callback، آزمون واقعی kill روی Android یا SQLCipher دستگاه نیست.


## شواهد نهایی

ساخت `4eda06393249ba799224af25a6d0adef42728a64` و tree `54f22473a4a110192919980141229c9cbebe19be`؛ [اجرای self-hosted Linux/x64](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37214807780)، job `111473047339`. ۴۴۴ host در۶۷کلاس،۴۸سرور،۹ابزارCI و۶۸رابط در۱۰کلاس با failure/error/skip صفر موفق‌اند. ۲۲ روش جدید با XML واقعی/نام source تطبیق یافت؛۲۲native معادل body یکسان دارند. ۹CIمحلی و runner یک شمارش‌اند، با هم جمع نشوند. آزمون‌های host شامل reopen بدون UIenqueue، rollback ترکیبی سه نوع producer، SQLite triggerِ شکست intent، حفظ goal/child/status، reject missing/invalid/deleted و merge سرور بدون marker هستند. شبیه‌سازی recovery و reopen جای اجرای واقعی SQLCipher Android/kill نیست.

Kotlin debug/release، KSP/Room، lintRelease، schema10 بدون تغییر و هر دو APK موفق‌اند. package مستقل com.personal.financemanager.experimental، نسخه2.6.0-test/code27، min26/target36/compile37 و امضای برابر مرحله۲۲ است. APK `30239522`بایت با SHA256 `17224ed3e9e6cceb3f762edd328eefdf62ff2123fd553abcb27adab094b2f437`؛ instrumentation `600418`بایت با SHA256 `9b3a2871b8d44ad33de04ac1b4f2ba9940f66c524421b4c880089ce10251541f`. BUILD_ID، GitHub digest، CRC/checksum تمام artifact members و signature/هویت APK بررسی شدند. DEX واقعی APK با مرحله۲۲ تفاوت دارد و invoke نوشتن marker در هر۱۵ coroutine محلیِ تعیین‌شده با dexdump تأیید شد؛ صرفاً به BUILD_ID یا حضور classname اکتفا نشده. نصب/ارتقا هنوز پذیرفته نشده.

کل workflow فقط در gate اجباری KVM با permission_denied/errno13 شکست خورد. ۱۵۷native در۱۶کلاس در instrumentation DEX تأیید شدند؛ صفر اجرا و deviceAcceptance=False. مجوز runner یا gate تغییر نکرد. APK آزمایشی قبل gate طبق سیاست موجود تولید شد؛ release عمومی منتشر نشد.

۵۰PNG تازه؛47 با مرحله۲۲ byte-identical و3 متفاوت مستقیم مشاهده شد. source UI/FinanceViewModel تغییر نکرد؛ شواهد component/semantics هستند و پذیرش navigation/TalkBack نیستند. شش benchmark۲۰هزاررکورد مصنوعی صرفاً الگوریتم host را می‌سنجند.

پس از build فقط همین سند، AI_CONTINUATION_HANDOFF_FA.md و TEST_APK_GUIDE_FA.md تکمیل شدند؛ سایر۴۰۱فایل از۴۰۴ با source آزموده‌شده برابرند. head/tree/ref نهایی در git-push-verification.json و CURRENT کنار APK درج می‌شود. بسته با اعمال واقعی patch روی کپی مرحله۲۲، همهٔ bytes/modes و CRC/checksum تأیید می‌شود. rawSMS/XML خصوصی وارد Git/CI/fixture/بسته نشده؛ main/merge/release/deploy/runneradmin ثابت‌اند.
