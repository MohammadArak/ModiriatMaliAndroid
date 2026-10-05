# مرحله۲۸ — بازگردانی امن قوانین دسته‌بندی و یادگیری

وضعیت: در انتظار آزمون و ساخت تازه روی self-hosted؛ نتیجه مراحل قبلی پذیرش این تغییر نیست.

مبنا b18dcab77c2fbb472f0698d82a76c26dca03f99b/tree ae056c114387fac28771706ff99227284f69b2f0؛۴۲۲blob/mode از GitHub و بایت محلی تأیید شد. شاخه codex/financial-integrity-2026-09-30 و PR45 باز/draft؛ main c45f1de10418d5e906d49f99e9a2562f3a86a6a7 ثابت.

مشکل: restore(snapshot) قانون می‌توانست بعد از یادگیری/ویرایش/ادغام جدید، نسخه قدیمی را بنویسد. فرم rule قبل از نتیجه بسته می‌شد و حذف قدیمی همیشه پیام موفقیت داشت. scope پیام undo نیز باید callback واقعیِ دیررس ViewModel را پس از پایان coroutine نمایش اول پشتیبانی کند.

اصلاح: LearningRuleUndoReceipt شامل لیست before/after واقعی یک یا دو ردیف با کپی unmodifiable، DB instance، Mutex/consumed داخلی و صرفاً RAM است. saveUserRuleWithUndo(expected full row) و deleteWithUndo(expected) فقط پس از standalone commit رسید می‌دهند؛ raw/owned caller transaction حتی تغییر dispatcher پیش از اثر رد می‌شود. undo همه fields و id و مالکیت natural key را در تمام ردیف‌های همان تغییر کنترل می‌کند؛ server echo کامل مجاز، تغییر جدید/حذف/ادغام ID حتی revision یکسان رد می‌شود. replacement هر دو row را حفظ می‌کند؛ target موجود یا tombstone قبلی در before واقعی ثبت می‌شود. creation undo tombstone می‌کند؛ hard-delete یا resurrect missing نداریم. id/createdAt/matchType/matchValue محفوظ و fields متعلق به تغییر از before برمی‌گردند؛ updatedAt افزایشی تازه و MAX بدون اثر رد می‌شود. consumption فقط پس از commit؛ marker failure rollback کامل و retry ممکن. restore(snapshot) حذف شده؛ plain save/delete/learn/installment برای ترکیب Room باقی‌اند.

رابط واقعی FinanceViewModel، FinanceSmsLabUi و FinanceManagerAppUi به رسید متصل‌اند. helper مشترک LearningRuleEditorDialog و LearningRuleDeletionDialog فرم را تا موفقیت نگه می‌دارند و پیام خطای inline دارند؛ creation/edit/delete همه undo همان receipt می‌دهند. callback دیررس undo در scope زندهٔ parent پیام رد را نمایش می‌دهد. UserRuleDialog scroll قبلی دارد؛ saving دکمه را غیرفعال می‌کند. refresh/scheduling خطادار پس از commit نتیجه مالی را به failed save تبدیل نمی‌کند؛ intent پایدار باقی است و مالی دوباره اجرا نمی‌شود.

۳۲ تست جدید واقعی file-backed Room،۳۲ body SQLCipher native دقیق و۶component helper مشترکِ واقعی تعریف شدند. component callback مصنوعی است و full navigation/ViewModel runtime/TalkBack/device را ثابت نمی‌کند. ۳ قرارداد restore قدیمی مرحله۲۷ در host/native به receipt مهاجرت کردند؛ contractهای rollback حفظ شدند. gate native اجباری۳۰۷/۲۱؛۹CI محلی pass شده، نتیجه Android این ساخت هنوز در انتظار runner. schema10/entity/server/sync/backup/payload/budget/wealth/goal تغییر ندارد. privateSMS خارج Git/CI/fixture/بسته؛ main/merge/release/deploy/runneradmin تغییر نکند.

## قدم‌های دقیق باقی‌مانده پس از این مرحله

این فهرست معیار تکمیل دارد؛ شمارش قدم‌ها وعده تعداد commit یا زمان نیست. اجرای device/staging بدون محیط مناسب پذیرفته نمی‌شود.

| اولویت | کار باقی‌مانده | معیار تمام‌شدن / وابستگی |
|---|---|---|
|۱|Suggestion writes و legacy PENDING|refreshPendingSuggestions/suggestFromHistoryIfUnpaired: data+revision+PENDING+intent در transaction، LOCAL_ONLY محفوظ؛ startup برای داده قدیمی فاقد marker، بدون replay مالی. تست reopen/rollback/قطع عملیات و عدم تکرار.|
|۲|حدود شمارنده‌های یادگیری|confirmations/corrections از Int.MAX_VALUE سرریز نکنند؛ policy رد/اشباع مشخص و تست boundary با intent اتمی.|
|۳|ویرایش/حذف/undo الگوهای شخصی SMS|SmsPatternRepository هنوز save بدون expected، hard-delete و restore snapshot دارد؛ guard نسخه/رسید، جلوگیری از resurrect و رابط truthful با تست. الگوها local-only هستند.|
|۴|زمان‌بندی مقاوم به گیرکردن|submit/addListener و checkpoint قبل از IO ممکن است blocking باشند؛ deadline و خروجی فوری بدون قفل/UI طولانی، eventهای قدیمی رد، تست callback دیررس و شکست storage.|
|۵|تعویض profile و ترتیب قفل‌ها|startup recovery/receipt/worker در تغییر profile و DB، reset/session/lock order؛ stress cancellation/deadlock و marker نسل جاری حفظ شود.|
|۶|اجرای native و پذیرش دستگاه|رفع KVM توسط مدیر محیط یا دستگاه آزمایشی؛۳۰۷ روش فعلی باید واقعاً اجرا شوند. سپس نصب/ارتقا schema10 و SQLCipher، kill/restart، WorkManager/اعلان و undo پایدار حذف تراکنش. دسترسی runneradmin در این کار نداریم.|
|۷|پذیرش رابط واقعی|navigation کامل، TalkBack، RTL،فونت بزرگ،کیبورد،dark/light و خطا/undo روی دستگاه؛ screenshot به تنهایی پذیرش نیست.|
|۸|آزمون دوکلاینت و سرور آزمایشی|تغییر هم‌زمان،offline/reconnect،delete/undo/conflict و حفظ هر دو نسخه با انتخاب کاربر؛ backup/restore و تغییر profile در staging. فعلاً دستگاه/آدرس staging نداریم.|
|۹|بستن انتشار|پس از gates بالا: PR45 از draft، review/merge با مجوز، signing/release/rollback و گزارش پذیرش؛ main/deploy در مراحل فعلی انجام نشده.|
|بهبود مستقل|Undo پس از restart|رسید edit تراکنش/بودجه/دارایی/هدف/قانون RAM است؛ persistence جدا با طراحی retention و سازگاری schema/backup لازم است. حذف تراکنش journal پایدار دارد؛ بقیه را پایدار ننامید.|
|بهبود مستقل|ارزیابی parser و ثبات شواهد بصری|corpusSMS خصوصی با برچسب انسانی برای precision/recall بانک‌ها؛ accuracy بی‌برچسب ممنوع. clock ثابت screenshotهای نسبی امروز/دیروز و تست مستقل date labels.|

سورس D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-fixes-phase28؛ خروجی D:/AI/Chatgpt/Farkha/ModiriatMaliAndroid-phase28-2026-10-05. setup/implement/connect-ui/migrate-tests/prepare-native یک‌بار اجرا شده‌اند و روی modified source دوباره اجرا نشوند. GitHub plugin/nonforce/fresh parent/refreadback/allblobmode؛ UTF8/CRLF/schema بدون newline حفظ شود. Android build فقط self-hosted Linux/x64؛ KVM errno13 را اجرای native ندانید. FetchArtifact exit0 سپس digest/CRC/checksum؛ signed URL ثبت نشود. XML و APK واقعی و CURRENT مرجع نتایج جاری‌اند؛ تاریخچه زیر مقدم نیست.
