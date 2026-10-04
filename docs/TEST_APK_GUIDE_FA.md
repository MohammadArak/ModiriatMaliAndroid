# APK آزمایشی مرحله۱۶ — 2026-10-04

ساخت `18d3dd08d8d77e856d575e9fca10675695492161`؛ [اجرای self-hosted](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37193275985). ModiriatMali-experimental.apk درexperimental-apk-18d3dd08 را نصب کنید. package مستقلcom.personal.financemanager.experimental،2.6.0-test/code27 و امضا برابرphase15 است؛برای حفظ دادهٔ مصنوعی نسخهٔ آزمایشی قبلی را حذف نکنید. ارتقای واقعی هنوز پذیرش نشده است. CURRENT کنارAPK مرجع جاری است.

در خطای شروع همگام‌سازی، اطلاعات مالی ذخیره‌شده و صفPENDING باقی می‌مانند. «تلاش دوباره» فقط ثبت درخواست scheduler را تکرار می‌کند. تا مشخص‌شدن نتیجهٔ ثبت درخواست، هشدار باقی و دکمه «در حال درخواست…» غیرفعال است؛شکست دوباره دکمه را فعال می‌کند. تمام‌شدن ثبت درخواست به معنی موفقیت شبکه نیست. نتیجهٔ قدیمی نباید هشدار درخواست جدید را پاک کند. هشدار درخواست فوری اکنون در همانprocess مشترک است؛رفتار اعلان واقعی روی گوشی هنوز پذیرش نشده است.

قطع شبکه به‌تنهایی شکست scheduler نیست؛WorkManager ممکن است درخواست را برای بعد نگه دارد. برنامه دکمهٔ خراب‌کردن scheduler ندارد؛تزریق شکست فقط در tests مصنوعی است. warning پس ازprocess death حفظ نمی‌شود؛pending/journal مالی حفظ می‌شوند. periodic startup هنوز مستقل است. undo ویرایش هماننشست و undo آخرین حذف ماندگار مستقل‌اند. حالت تاریک۳۲۰/font۲ با scroll component آزموده شده؛navigation،TalkBack،notification/WorkManager واقعی و دو دستگاه باقی‌اند.

۲۹۳host،۴۸server،۸ابزارCI و۶۴UI موفق‌اند؛۷۰native فقط کامپایل و صفر اجرا،workflow کلی به علتKVM failure است. SHA256 `2467584208e12b0b0c9d8b8d5dbb919df2bf61a9d347a6b682f01ea695b1e452`. SMS واقعی در بسته نیست. خروجی آزمایشی،PR45draft؛برای انتقال کار handoffCURRENT وvalidation-status را همراه بسته بدهید.
