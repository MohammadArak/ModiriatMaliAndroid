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
