# مرحله۳۲ — تغییر و بازگردانی محافظت‌شدهٔ الگوهای شخصی پیامک

۲۰۲۶-۱۰-۰۵. سورس آماده؛ اجرای Android تا زمان نتیجهٔ واقعی GitHub تأیید نشده است. کاربر در همین نوبت اعلام کرد رانر آماده شده و لیبل آن server است. workflow روی [self-hosted, linux, x64, server] تنظیم شد؛ push این مرحله بدون skip ci برای debug آزمایشی انجام می‌شود. انتشار عمومی/merge/main مجاز نشده است.

ذخیره، ویرایش، فعال/غیرفعال‌کردن و حذف اکنون رسید پس از commit دارند. نسخهٔ کامل الگوی دیده‌شده باید هنوز همان نسخه باشد؛ ورودی نامعتبر، نسخهٔ قدیمی، الگوی مفقود یا revision اشباع‌شده پذیرفته نمی‌شود. بازگردانی فقط با همان پایگاه داده، همان وضعیت پس از عمل و همان token تغییر مجاز است. رسید یک‌بار مصرف و RAM است؛ پس از بازکردن دوباره DB/راه‌اندازی دوباره قابل استفاده نیست.

sms_patterns در schema10 deletedAt ندارد. حذف این تنظیم محلی همچنان فیزیکی است؛ تراکنش مالی حذف یا بازپردازش نمی‌شود. جدول عملیاتی local_sms_pattern_changes فقط patternId و generation تصادفی دارد؛ INSERT/UPDATE/DELETE trigger با نوشتن setting در همان transaction token را عوض می‌کند. نوشتن DAO/import، حتی بازنویسی عیناً مشابه و چرخهٔ حذف/ساخت مجدد/حذف، undo قدیمی را باطل می‌کند. ردیف token بعد از حذف باقی می‌ماند و فعلاً retention/cleanup ندارد. اسناد قبلی پیشنهاد tombstone داشتند؛ پیاده‌سازی حاضر بدون تغییر entity/schema از token تغییر استفاده می‌کند. snapshot یا پیامک در journal نیست. خروجی portability این جدول را صادر نمی‌کند؛ backup خام رمز‌شده می‌تواند جدول و trigger را حمل کند. تعویض DB رسید RAM را باطل می‌کند.

UI فقط پس از موفقیت فرم/دیالوگ را می‌بندد و امکان بازگردانی می‌دهد. حین ذخیره/حذف/تغییر وضعیت کنترل مربوط غیرفعال است. رد شدن ذخیره/حذف فرم را حفظ و خطای فارسی نشان می‌دهد. بازگردانی ناموفق بازخورد دارد؛ callback دیررس از scope والد snackbar استفاده می‌کند. عملیات DB در ViewModel روی IO است، callback روی scope اصلی؛ cancellation دوباره پرتاب می‌شود.

شواهد محلی: ۱۰ آزمون SQL استخراج‌شده از journal واقعی و CREATE واقعی schema10 با fixture مصنوعی، و ۹ آزمون ابزار CI پاس شدند. این شواهد Kotlin/Room/SQLCipher/Compose را تأیید نمی‌کنند. ۲۸ آزمون file-backed Room، ۲۸ بدنهٔ دقیقاً متناظر SQLCipher و ۶ آزمون component UI اضافه شده‌اند؛ نتیجهٔ آن‌ها تا اجرای رانر نامشخص است. انتظار native اکنون۳۷۳ روش/۲۴ کلاس، host۶۶۸ و UI۹۶ است؛ این اعداد تعریف‌اند، نه اجرای موفق. fixture جدید هیچ SMS خصوصی ندارد.

آزمون‌ها: identity/createdAt/تنظیمات و revision، یک‌بارمصرف/هم‌زمانی، invalid/stale/missing/MAX، raw echo/same-revision و delete/recreate/delete، rollback و خطای token، retry undo، DB reopen و caller transaction/dispatcher، الگوی نامرتبط و عدم sync مالی. screenshot تازه برای خطای undo تعریف شده ولی هنوز تولید/بازبینی نشده است.

قدم بعد: اجرای همین SHA روی server، خواندن log و رفع خطا، کنترل XML واقعی و APK/artifact/digest و محتوای بسته، بررسی تصاویر واقعی و gate native؛ /dev/kvm تاریخی errno13 داشت، رفع آن صرفاً با نتیجهٔ جاری معلوم می‌شود. تغییر setting آزمایش جای پذیرش navigation/TalkBack/دو دستگاه نیست.



## کارهای باقی‌مانده و دستور ادامه
اولویت اول build و آزمون همین source روی self-hosted با لیبل server است. کاربر توقف runner را در همین نوبت لغو کرده است. صف/اجرای قدیمی مرحله۲۸ مدرک آخرین کد نیست؛ آخرین SHA و run ثبت شود. merge/release/deploy خودکار ممنوع؛ PR45 باز/draft بماند. تمام مراحل28–31 هم در همین build تازه اعتبارسنجی شوند؛ APK مرحله27 معیار آخرین کد نیست.

پس از این gate: مقاومت scheduling در submit/addListener/checkpoint گیرکرده و خطای storage/callback دیررس؛ تعویض profile/DB و lock order با stress cancellation/deadlock؛ نصب/ارتقا schema10 و SQLCipher، kill/restart و WorkManager/اعلان/حذف و undo پایدار تراکنش؛ navigation/TalkBack/RTL/font/keyboard/light-dark روی دستگاه؛ staging دوکلاینت با offline/conflict/backup/profile و حفظ هر دو نسخه با انتخاب کاربر؛ سپس release/review/signing/rollback فقط با مجوز. محیط staging و دستگاه فیزیکی هنوز معرفی نشده است. امکان undo سایر تنظیمات پس از restart طراحی جدا می‌خواهد. corpus خصوصی SMS فقط محلی است؛ accuracy نیاز به برچسب انسانی دارد.

توضیح پیشنهادی تراکنش عین توضیح قبلی کپی می‌شود (مرحله29) و یادداشت دستی حفظ می‌شود. پیشنهادهای batch/marker و بازیابی pending قدیمی مرحله30 اتمیک؛ شمارنده یادگیری مرحله31 در MAX اشباع و منفی فقط هنگام یادگیری بعدی اصلاح می‌شود. این‌ها source-ready هستند تا نتیجهٔ جاری runner برسد.

سورس: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase32. خروجی: D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase32-2026-10-05. setup/connect-ui/prepare-tests یک‌بار اجرا شده‌اند؛ روی source تغییرکرده دوباره اجرا نشوند. raw UTF8/CRLF و blob/mode همهٔ فایل‌ها را حفظ و verify کنید. دو pyc تاریخی tracked عین baseline هستند؛ فایل جدید pyc/private ممنوع. Android محلی build نشود. خطای ساخت ابتدایی helper فقط JS interpolation بود و قبل از تغییر فایل رخ داد؛ اصلاح شد. فایل handoff CURRENT کنار بسته و proofهای JSON مرجع وضعیت تازه‌اند. متن زیر تاریخچه است و در تعارض وضعیت بالای این سند مقدم است.


## History through Phase31

# نسخهٔ آزمایشی — وضعیت مرحله۳۱

برای مراحل۲۸تا۳۱ APK تازهٔ تأییدشده نداریم؛ runner به درخواست کاربر فعلاً پیگیری نمی‌شود. کد جاری توضیح قبلی را عیناً کپی و note دستی را حفظ می‌کند؛ پیشنهاد و نیاز به ارسال با هم ذخیره می‌شوند، ارسال قدیمی بدون تکرار مالی بازیابی می‌شود، و شمارندهٔ یادگیری در سقف عدد منفی نمی‌شود.

۹CI محلی مرحله۳۱ pass؛۱۴actualSQL محلی مرحله۳۰ pass با query/schema ثابت، اما Kotlin/Room/SQLCipher/UI/device تغییرهای جاری هنوز اجرا نشده‌اند. بعد از آماده‌شدن runner، آخرین head شاخه باید ساخته و APK/امضا/تصاویر/نصب و آزمون‌ها تأیید شود. PR45draft؛ release انجام نشده. AI_CONTINUATION_HANDOFF_CURRENT_FA.md کنار sourceZIP کارهای انجام‌شده، باقی‌مانده، هویت گیت و خطاها را دارد؛ privateSMS در خروجی نیست.
