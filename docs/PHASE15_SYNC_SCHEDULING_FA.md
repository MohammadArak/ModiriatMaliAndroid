# مرحله۱۵ — جداسازی ذخیره از زمان‌بندی همگام‌سازی

مبنا مرحله۱۴ با head687222d14dc97583b7ab473400f31ae1423ef7d0 است. خطای عادیِ synchronous در callback زمان‌بندی پس از commit ویرایش، undo، حذف معمولی/تکراری و learning نتیجهٔ مالی را عوض نمی‌کند. صف PENDING و journal/receipt محفوظ‌اند. هشدار محلیِ همان repository و retry مستقل اضافه شده؛ retry هیچ ذخیره، حذف، undo یا learning را تکرار نمی‌کند. LOCAL_ONLY نه scheduler را صدا می‌زند و نه هشدارِ شکست قبلی را پاک می‌کند. لغو coroutine همچنان propagate می‌شود.

هشدار RAM/session-only است؛ PENDING مالی و journal حذف در Room ماندگارند. پذیرفته‌شدن callback فقط درخواست زمان‌بندی است، نه موفقیت شبکه یا Future داخلی WorkManager. پس از بستن برنامه هشدار بازیابی نمی‌شود؛ دکمهٔ همگام‌سازی تنظیمات همان درخواست امن را می‌فرستد. خطای learning پس از تأیید اعلان، تأیید مالیِ ثبت‌شده را ناموفق اعلام نمی‌کند.

۱۰ آزمون Room/host SQLite و معادل native،۶ آزمون UI و۲PNG جدید آماده‌اند؛ اجرا، APK و شواهد این مرحله هنوز تأیید نشده‌اند. schema10، sync/backup format، تصمیم تعارض کاربر و journal مرحله۱۳ تغییر نکرده‌اند. SMS واقعی در Git/CI/fixture/بسته نیست. PR45 draft است؛ KVM و گوشی/TalkBack/دو دستگاه همچنان پذیرش باز دارند.
