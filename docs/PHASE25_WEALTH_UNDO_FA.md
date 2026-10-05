# مرحلهٔ۲۵ — بازگردانی امن دارایی، بدهی و طلب

وضعیت: در حال آزمون روی self-hosted؛ نتیجهٔ این ساخت هنوز تأیید نشده است.

دامنهٔ این مرحله WealthRepository و مسیر واقعی دارایی در رابط است. saveWithUndo با expected snapshot کامل و deleteWithUndo در transaction، before واقعی و after واقعی می‌گیرند؛ رسید فقط پس از commit بیرونی به caller برمی‌گردد. snapshot ناموجود/حذف‌شده یا تغییرکرده نمی‌تواند در مسیر UI مورد جدید بسازد یا حذف قدیمی را برگرداند. old restore(snapshot) حذف شده است. ساخت نیز با receipt به tombstone همان revision تبدیل می‌شود و حذف معمولیِ snapshot صفحه نیست.

WealthUndoReceipt در حافظه، دارای before/after immutable، متصل به همان DB و دارای Mutex/consumed است. undo فقط current==after را قبول می‌کند و fields متعلق به تغییر (kind/title/category/amount/note/includeInNetWorth/deletedAt) را بازمی‌گرداند؛ id/createdAt جاری حفظ می‌شوند و updatedAt تازه افزایشی است. مصرف رسید فقط پس از commit موفق است؛ marker failure داده و نشان را rollback می‌کند و receipt قابل retry باقی می‌ماند. caller outer خام/owned حتی با dispatcher متفاوت پیش از اثر رد می‌شود. revision محلی از قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. حذف تکراریِ tombstone اکنون بدون اثر/نشان تازه رد می‌شود. plain save/delete هنوز برای ترکیب Room باقی‌اند؛ plain save خارج قرارداد expected UI است.

FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi رسید واقعی و callback Boolean undo را ردوبدل می‌کنند. رد حذف، پیام موفقیت/undo نمی‌دهد؛ رد undo پیام تغییر نسخه دارد. رد ذخیره فرم را باز نگه می‌دارد و خطا داخل WealthEditorSheet دیده می‌شود. scheduling فقط برای mutation/undo موفق بعد از بازگشت repository است. receipt در RAM است و پس از restart یا DB instance تازه معتبر نیست؛ پایداری undo دارایی ادعا نشده. schema10/entity/payload/backup تغییر نمی‌کنند؛ سرور/بودجه/هدف نیز در این مرحله تغییر نمی‌کنند.

۲۴ آزمون host واقعی Room و ۲۴ معادل encrypted native، و۴ آزمون component صفحهٔ واقعی دارایی تعریف شده‌اند. شمارش و نتیجهٔ نهایی از XML و APK واقعی پس از workflow ثبت می‌شود؛ native کامپایل‌شده را pass اجرا ندانید.

مرحله بعد حفاظت هدف/حرکت هدف با روابط child و derived status است. device SQLCipher/kill/WorkManager/notification، install/upgrade، navigation/TalkBack و staging دوکلاینت باقی‌اند. Android build فقط self-hosted Linux/x64؛ corpus پیامک خصوصی خارج Git/CI/fixture/بسته؛ main/PRdraft/merge/release/deploy/runneradmin بدون تغییر.
# اصلاح پس از اولین اجرای runner

اجرای 37273345985 در ساخت APK موفق شد؛ ۲ آزمون ویرایش فرم با خطای Scroll SemanticsAction شکست خوردند. ستون فرم مورد مالی امکان پیمایش نداشت. پیمایش عمودی به همین فرم افزوده شد تا دکمه ذخیره و پیام خطا در فضای محدود قابل دسترسی باشند؛ آزمون‌ها حذف یا ضعیف نشدند. اجرای جدید ملاک تحویل است.

