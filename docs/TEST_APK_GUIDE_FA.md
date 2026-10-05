# مرحلهٔ۲۵ — بازگردانی امن دارایی، بدهی و طلب

وضعیت: در حال آزمون روی self-hosted؛ نتیجهٔ این ساخت هنوز تأیید نشده است.

دامنهٔ این مرحله WealthRepository و مسیر واقعی دارایی در رابط است. saveWithUndo با expected snapshot کامل و deleteWithUndo در transaction، before واقعی و after واقعی می‌گیرند؛ رسید فقط پس از commit بیرونی به caller برمی‌گردد. snapshot ناموجود/حذف‌شده یا تغییرکرده نمی‌تواند در مسیر UI مورد جدید بسازد یا حذف قدیمی را برگرداند. old restore(snapshot) حذف شده است. ساخت نیز با receipt به tombstone همان revision تبدیل می‌شود و حذف معمولیِ snapshot صفحه نیست.

WealthUndoReceipt در حافظه، دارای before/after immutable، متصل به همان DB و دارای Mutex/consumed است. undo فقط current==after را قبول می‌کند و fields متعلق به تغییر (kind/title/category/amount/note/includeInNetWorth/deletedAt) را بازمی‌گرداند؛ id/createdAt جاری حفظ می‌شوند و updatedAt تازه افزایشی است. مصرف رسید فقط پس از commit موفق است؛ marker failure داده و نشان را rollback می‌کند و receipt قابل retry باقی می‌ماند. caller outer خام/owned حتی با dispatcher متفاوت پیش از اثر رد می‌شود. revision محلی از قبلی بزرگ‌تر است و Long.MAX_VALUE به‌جای overflow رد می‌شود. حذف تکراریِ tombstone اکنون بدون اثر/نشان تازه رد می‌شود. plain save/delete هنوز برای ترکیب Room باقی‌اند؛ plain save خارج قرارداد expected UI است.

FinanceViewModel/FinanceManagerAppUi/FinanceWealthUi رسید واقعی و callback Boolean undo را ردوبدل می‌کنند. رد حذف، پیام موفقیت/undo نمی‌دهد؛ رد undo پیام تغییر نسخه دارد. رد ذخیره فرم را باز نگه می‌دارد و خطا داخل WealthEditorSheet دیده می‌شود. scheduling فقط برای mutation/undo موفق بعد از بازگشت repository است. receipt در RAM است و پس از restart یا DB instance تازه معتبر نیست؛ پایداری undo دارایی ادعا نشده. schema10/entity/payload/backup تغییر نمی‌کنند؛ سرور/بودجه/هدف نیز در این مرحله تغییر نمی‌کنند.

۲۴ آزمون host واقعی Room و ۲۴ معادل encrypted native، و۴ آزمون component صفحهٔ واقعی دارایی تعریف شده‌اند. شمارش و نتیجهٔ نهایی از XML و APK واقعی پس از workflow ثبت می‌شود؛ native کامپایل‌شده را pass اجرا ندانید.

مرحله بعد حفاظت هدف/حرکت هدف با روابط child و derived status است. device SQLCipher/kill/WorkManager/notification، install/upgrade، navigation/TalkBack و staging دوکلاینت باقی‌اند. Android build فقط self-hosted Linux/x64؛ corpus پیامک خصوصی خارج Git/CI/fixture/بسته؛ main/PRdraft/merge/release/deploy/runneradmin بدون تغییر.


---
# APK آزمایشی مرحله۲۴ — 2026-10-04

ساخت 27b298c624d5080d7257af3e89fcc10da455911a؛ ModiriatMali-experimental.apk در experimental-apk-27b298c6. package مستقل com.personal.financemanager.experimental، نسخه2.6.0-test/code27 و امضا برابر مرحله۲۳. نصب/ارتقا واقعی هنوز تأیید نشده. CURRENT کنار APK از snapshot داخلی artifact تازه‌تر است.

بازگردانی بودجه حالا فقط اگر همان نسخهٔ ذخیره‌شده دست‌نخورده باشد انجام می‌شود؛ ویرایش جدیدتر یا دادهٔ سرور حفظ می‌شود و پیام رد نمایش می‌یابد. بازگردانی ساخت نیز به همین رسید متصل است. رسید RAM و بعد از restart معتبر نیست؛ حفاظت دارایی و هدف هنوز مرحله بعد است.

۴۶۸آزمون برنامه،۴۸سرور،۹CI و۷۲رابط موفق؛۱۸۱native صرفاً کامپایل/صفر اجرا، workflow فقط در KVM errno13 متوقف‌شده. SQLCipher دستگاه، install/upgrade، kill/restart، WorkManager/اعلان، TalkBack/navigation و دو کلاینت staging باقی‌اند؛ PR draft و APK آزمایشی. با fixture مصنوعی و محیط آزمایشی تست شود؛ نسخه قبلی برای upgrade حذف نشود.

SHA256 APK 6dab0e2ff06c88b3d9526c22b8e74291fc2cb3dc681a8578f8d9f7614ac91781. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنار APK و ریشهٔ خروجی شامل تمام مراحل، باقی‌مانده و خطاست؛ head نهایی در رسید Git. دادهٔ SMS واقعی در بسته نیست.
