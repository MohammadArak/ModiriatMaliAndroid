# مرحله۲۹ — کپی دقیق توضیح از سابقه

وضعیت: پیاده‌سازی و ثبت سورس؛ آزمون Android/Room/SQLCipher/UI و ساخت APK به درخواست کاربر معلق است. هیچ نتیجه مرحله۲۷ یا تعداد تست‌های تعریف‌شده، تأیید مرحله۲۸/۲۹ نیست.

مبنا e3497f11ce461cbdd8b9f158a911145ea44bc6f6/tree cee0decc6ff356d17d3514c96582c2db25a2ce7c؛۴۲۸blob/mode/بایت از GitHub تأیید و snapshot مرحله۲۸ محفوظ است. کاربر خواسته توضیح قبلی عیناً کپی شود، بدون «مثل تراکنش قبلی»/پیشوند/پسوند.

PersonalCategoryModel اکنون خود تراکنشِ هر رأی را حفظ می‌کند. از نمونه‌های مؤثر دستهٔ برنده که تاریخشان پس از هدف نیست و note غیرخالی دارند، بالاترین وزن انتخاب می‌شود؛ تساوی به‌ترتیب transactionAt جدیدتر، updatedAt جدیدتر و id مرتب‌شده شکسته می‌شود. متن note بدون trim، تغییر فاصله، خط جدید یا پسوند به suggestedReason می‌رود. اگر توضیح معتبر نیست، دسته و confidence باقی می‌مانند و reason خالی است؛ reason قدیمی یا پیشنهادی نمونه به‌جای note کپی نمی‌شود. دسته‌بندی/وزن/آستانه اعتماد تغییر ندارند؛ نمونه‌های آینده فقط برای متن توضیح کنار گذاشته می‌شوند، سیاست موجود رأی دسته تغییر نکرده است.

فرم فعلی note موجود یا suggestedReason را در توضیحات می‌گذارد. updateTransaction اکنون متن برابر با note موجود یا suggestedReason فعلی را عیناً حفظ می‌کند؛ پاکسازی متن تازهٔ واردشده رفتار قبلی دارد. تأیید از اعلان note موجود را مقدم می‌داند؛ حتی note خالیِ صریح را با پیشنهاد جایگزین نمی‌کند. اعتبارسنجی revision و receipt قبلی محفوظ است. این تغییر فقط متن ظاهری نیست؛ suggestedReason ذخیره/ارسال و note تأییدشده همان متن هستند.

۸ آزمون جدید مدل برای متن دقیق/فاصله/خط جدید، وزن، ترتیب پایدار، note خالی، دستهٔ دیگر، آینده/deleted/pending و تفاوت note/reason تعریف شد.۴ آزمون واقعی Room برای تأیید اعلان و ذخیرهٔ فرم و حفظ متن دستی/خالی و۴ معادل دقیق SQLCipher تعریف شدند. assertion قدیمی متن «ماهانه» با assertion دقیق note روی fixture دارای note جایگزین شد؛ assertion دسته/اعتماد حفظ شده است.۹ آزمون ابزار CI محلی pass؛ gate native تمام۳۱۱روش/۲۱کلاس را الزام می‌کند.۸+۴ آزمون تازه Kotlin اجرا نشده‌اند؛ انتظار۶۰۶host و۹۰UI صرفاً تعداد بر اساس مبناست، نه نتیجه build.

schema10/entity/server/sync/backup/payload/پارسر پیامک و main ثابت؛ privateSMS خارج Git/CI/fixtures/ZIP. build فقط self-hosted؛ رانر به درخواست کاربر فعلاً پیگیری نمی‌شود. commit سورس با [skip ci] برای تعویق ساخت ثبت می‌شود؛ بعد از اعلام آمادگی رانر، workflow باید روی آخرین head اجرا و همه مراحل۲۸به‌بعد یکجا تأیید شود. PR45 باز/draft بماند، merge/release/deploy انجام نشده.

## قدم بعدی و باقی‌مانده

قدم بعدی: data+revision+PENDING+intent برای تغییر پیشنهاد اتمی؛ LOCAL_ONLY محفوظ؛ recovery برای transactions با syncStatus=PENDING فاقد marker، بدون replay مالی؛ reopen/rollback/cancellation/no-op/ACK-stale tests. سپس سرریز counters یادگیری، نسخه‌دارکردن الگوی شخصی SMS، submit/listener/checkpoint، profile/lock ordering. پذیرش native/device، install/upgrade/kill/WorkManager/اعلان، navigation/TalkBack/RTL/font/keyboard/theme، staging دوکلاینت با حفظ هر دو نسخه و انتخاب کاربر و release همچنان باقی‌اند. undo پس از restart و parser با corpus برچسب‌خورده بهبودهای مستقل‌اند.

## ادامه برای AI دیگر

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase29؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase29-2026-10-05. setup/implement فقط یک‌بار؛ byte/rawUTF8/CRLF حفظ شود. snapshot مرحله۲۸ را برای build صف‌شده37293403579 تغییر ندهید. عدم وجود kotlinc محلی مانع آزمون Kotlin است؛ Android build محلی انجام نشود. فایل‌های source-manifest/base-manifest/base-tree و PUSH_VERIFICATION مرجع بایت/هویت، CURRENT کنار بسته مرجع وضعیت جدید است. درخواست کپی توضیح پیاده شد ولی هنوز تأیید Android نشده. جدول تفصیلی مراحل پیشین در تاریخچه، با وضعیت جاری این سند خوانده شود.
