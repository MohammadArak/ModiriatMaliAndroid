# گزارش جامع بررسی، اصلاح و بهبود پروژه ModiriatMaliAndroid

**تاریخ بررسی:** ۲۴ اوت ۲۰۲۶
**دامنه بررسی:** اپ Android، منطق مالی و پیامک، Room، Sync، سرور FastAPI/SQLite، تست‌ها، امنیت و UI/UX
**نسخه پروژه هنگام بررسی اولیه:** 1.6.0 / Database version 8
**وضعیت سند:** گزارش تاریخی بررسی اولیه؛ نسخه جاری پروژه پس از مرحله هفتم 1.10.0 است. برخی ریسک‌های ثبت‌شده در این سند در مراحل بعدی برطرف شده‌اند.

## یادداشت نسخه جاری 1.10.0

این سند عمداً یافته‌های بررسی اولیه را حفظ می‌کند تا سابقه تصمیم‌های مهندسی قابل ردیابی باشد. در نسخه 1.10.0 چند موردی که پایین‌تر به‌عنوان کمبود آمده‌اند برطرف شده‌اند: مرکز امنیت و حریم خصوصی و سیاست نگهداری متن خام پیامک اضافه شده، متن حساس در Sync به‌صورت پیش‌فرض ارسال نمی‌شود، Rate Limit و اعتبارسنجی ورودی سرور فعال شده، تست Instrumented واقعی برای زنجیره Migration نسخه 1 تا 8 اضافه شده، CI انتشار Debug/Release و Gate مهاجرت تکمیل شده، و Backup رمزگذاری‌شده و خروجی CSV داخل خود برنامه در دسترس است. فایل Room schema نسخه 8 باید در اولین اجرای موفق CI تولید و سپس طبق `docs/RELEASE_GUIDE_FA.md` در Git commit شود تا Release امضاشده باز شود.

## 1) جمع‌بندی مدیریتی

پروژه از نظر ایده و پوشش قابلیت‌ها قوی است: خواندن پیامک بانکی، تشخیص تراکنش، گزارش و بودجه، هدف مالی، دارایی و بدهی، تشخیص انتقال داخلی و Sync اختیاری را در یک اپ شخصی جمع کرده است. معماری پایه نیز مناسب است و از Jetpack Compose، Room، Coroutines/Flow، WorkManager و FastAPI + SQLite استفاده می‌کند.

با این حال، بررسی دقیق نشان داد چند ایراد مهم در «درستی داده»، «ایمنی تشخیص پیامک» و «تجربه موبایل» وجود داشت. مهم‌ترین مواردی که در همین نسخه اصلاح شدند:

1. گزارش با عنوان ماه شمسی نمایش داده می‌شد ولی بازه محاسبه، ماه میلادی بود؛ در نتیجه درآمد، هزینه، بودجه و Forecast در بخشی از هر ماه اشتباه می‌شد.
2. یک الگوی سفارشی پیامک بدون Sender و عبارت ضروری می‌توانست به‌دلیل رفتار `all` روی لیست خالی، با همه پیامک‌ها تطبیق پیدا کند.
3. کنترل موجودی هدف مالی و ثبت حرکت در دو مرحله جدا انجام می‌شد و در اجرای هم‌زمان احتمال برداشت بیش از موجودی وجود داشت.
4. فیلتر OTP عمومی کامل نبود و برخی پیام‌های رمز پویا با ظاهر مالی می‌توانستند وارد مسیر تشخیص تراکنش شوند.
5. محاسبات تحلیلی روی مسیر اصلی UI انجام می‌شد و Formatter مشترک نیز thread-safe نبود.
6. چند چیدمان موبایل در عرض کم یا با فونت بزرگ متراکم بود و متن مبلغ/دکمه‌ها احتمال خروج از کارت داشت.

این موارد در کد اصلاح شده‌اند. نتیجه فعلی از نظر صحت منطق و استفاده روی گوشی به‌مراتب مطمئن‌تر است، اما برای انتشار عمومی هنوز چند اقدام P0 لازم است؛ مهم‌ترین آن‌ها اجرای Build/Lint کامل در CI یا Android Studio، تکمیل سیاست حریم خصوصی پیامک خام، ثبت Room schemaها و سخت‌سازی بیشتر API سرور است.

## 2) تصویر فنی پروژه

| بخش | وضعیت |
|---|---|
| Android UI | Jetpack Compose + Material 3 |
| State | ViewModel + StateFlow |
| Database | Room، نسخه 8، migration از 1 تا 8 |
| Background work | WorkManager |
| SMS | Receiver + Inbox import + parser اختصاصی/عمومی/سفارشی |
| Sync | HTTPS، API Key، Android Keystore، push/pull |
| Server | FastAPI + Pydantic + SQLite/WAL |
| حجم Android Kotlin | حدود ۸٬۵۴۶ خط |
| حجم Python سرور | حدود ۶۲۸ خط |
| تست JVM | ۷ فایل تست پس از اصلاحات |
| تست UI/Instrumented | موجود نیست |
| Room schema history | فقط `.gitkeep`؛ فایل schema تولیدشده commit نشده است |

## 3) ارزیابی مهندسی

امتیازها تخمینی و برای اولویت‌بندی هستند؛ جایگزین تست کاربری یا ممیزی رسمی امنیت نیستند.

| حوزه | قبل از اصلاح | وضعیت فعلی | توضیح |
|---|---:|---:|---|
| صحت محاسبات مالی | 6/10 | 8.5/10 | مرز ماه شمسی و وضعیت هدف اصلاح شد |
| ایمنی تشخیص پیامک | 6.5/10 | 8/10 | matcher خالی، OTP و validation اصلاح شدند |
| UI موبایل | 6.5/10 | 8/10 | چیدمان‌های متراکم و overflowهای اصلی اصلاح شدند |
| دسترس‌پذیری | 5.5/10 | 6.5/10 | semantics برای نمودار/تراکنش و ساختار واضح‌تر اضافه شد؛ تست TalkBack باقی است |
| عملکرد | 6.5/10 | 7.5/10 | Analytics از Main خارج شد؛ Paging/SQL aggregation هنوز لازم است |
| امنیت و حریم خصوصی | 7/10 | 7.5/10 | API Key مناسب است؛ raw SMS و hardening سرور همچنان ریسک اصلی‌اند |
| تست‌پذیری | 6/10 | 6.8/10 | تست‌های منطقی اضافه شد؛ UI، migration و end-to-end کمبود دارند |
| آمادگی انتشار | 7/10 | 7.5/10 | CI/release pipeline خوب است؛ Build نهایی این محیط قابل اجرا نبود |

## 4) اصلاحات انجام‌شده

### 4.1 صحت تقویم و گزارش مالی

- تابع واحدی برای محاسبه بازه دقیق ماه شمسی ایجاد شد.
- درآمد، هزینه، بودجه، Forecast و خلاصه حساب‌ها همگی از همان بازه استفاده می‌کنند.
- برچسب روزهای نمودار هفتگی از روز شمسی استفاده می‌کند.
- تعداد روزهای ماه و روز سپری‌شده Forecast بر اساس ماه شمسی محاسبه می‌شود.
- تست مرز «مرداد ۱۴۰۵» اضافه شد تا تراکنش ۲۵ ژوئیه داخل ماه و ۲۲ ژوئیه خارج ماه باشد.

فایل‌های اصلی:

- `ui/PersianDateFormatter.kt`
- `ui/FinanceAnalytics.kt`
- `ui/FinanceAccounts.kt`
- `ui/PersianDateFormatterTest.kt`
- `ui/FinanceAnalyticsTest.kt`

### 4.2 ایمنی Parser پیامک

- validation مستقل برای الگوی سفارشی اضافه شد.
- الگو باید حداقل Sender یا یک عبارت ضروری داشته باشد.
- الگوی تراکنش باید marker مبلغ داشته باشد.
- matcher خالی دیگر هرگز با پیامک تطبیق نمی‌خورد.
- عبارت‌های ضروری با خط جدید، ویرگول فارسی/انگلیسی یا `|` قابل جداسازی‌اند.
- فیلتر عمومی برای «رمز پویا»، «رمز یک‌بار مصرف»، «کد تأیید»، «کد فعال‌سازی» و OTP تکمیل شد.
- حذف الگوی سفارشی با دیالوگ تأیید به Settings اضافه شد.

فایل‌های اصلی:

- `data/SmsPatternValidation.kt`
- `data/SmsPatternRepository.kt`
- `parser/CustomSmsPatternParser.kt`
- `parser/GenericBankSmsParser.kt`
- `data/SmsPatternValidationTest.kt`
- `parser/SmsParserSafetyTest.kt`

### 4.3 یکپارچگی هدف مالی

- بررسی موجودی و ثبت حرکت هدف داخل یک Room transaction قرار گرفت.
- برداشت هم‌زمان نمی‌تواند موجودی را منفی کند.
- وضعیت هدف بعد از واریز، برداشت یا حذف حرکت دوباره محاسبه می‌شود.
- رسیدن به مبلغ هدف، وضعیت را `COMPLETED` می‌کند.
- اگر هدف دستی Pause شده باشد، تا زمانی که کامل نشده حالت Pause حفظ می‌شود.
- ورودی priority و category امن‌سازی شد.

فایل اصلی:

- `data/FinancialGoalRepository.kt`

### 4.4 عملکرد و پایداری

- ساخت Snapshot و Goal Portfolio با `flowOn(Dispatchers.Default)` از Main Thread خارج شد.
- `DecimalFormat` مشترک با `ThreadLocal` جایگزین شد؛ چون mutable و غیر thread-safe است.
- نمایش مبالغ compact منفی اصلاح شد.
- عملیات Import و تست سرور، cancellation را نمی‌بلعند و state loading در `finally` آزاد می‌شود.

فایل‌های اصلی:

- `ui/FinanceViewModel.kt`
- `ui/MoneyFormatter.kt`
- `ui/FinanceSettingsUi.kt`

### 4.5 مجوزها و Import پیامک

- `READ_SMS` و `RECEIVE_SMS` در UI از هم تفکیک شدند.
- Import تاریخچه فقط `READ_SMS` درخواست می‌کند.
- فعال‌سازی ثبت خودکار، هر دو مجوز را درخواست می‌کند.
- وضعیت loading، تعداد پیامک بررسی‌شده، تعداد تراکنش واردشده و خطا نمایش داده می‌شود.
- رد شدن مجوز، پیام مشخص و قابل اقدام دارد.

### 4.6 Sync و API Key

- گزینه «قطع اتصال و حذف کلید ذخیره‌شده» اضافه شد.
- URL، API Key رمزگذاری‌شده، cursor، آخرین Sync و خطا پاک می‌شوند.
- alias مربوط به کلید AES از Android Keystore نیز حذف می‌شود.
- داده‌های محلی مالی در این عملیات حذف نمی‌شوند.

فایل‌های اصلی:

- `sync/ServerPreferences.kt`
- `ui/FinanceSettingsUi.kt`
- `ui/FinanceViewModel.kt`

### 4.7 بهبود UI/UX موبایل

جهت طراحی از الگوهای رایج اپ‌های کیف پول و مدیریت مالی الهام گرفته شده است: داشبورد balance-first، سلسله‌مراتب روشن، اقدام‌های سریع محدود، رنگ معنایی و نمایش تدریجی جزئیات. طراحی نمونه‌ها کپی نشده و با ساختار فعلی پروژه تطبیق داده شده است.

تغییرات مهم:

- Quick Actionها از چهار دکمه در یک ردیف به شبکه ۲×۲ تبدیل شدند.
- عنوان‌ها کوتاه‌تر و دقیق‌تر شدند و تا دو خط نمایش داده می‌شوند.
- کلیک روی تراکنش اخیر Home مستقیماً همان تراکنش را باز می‌کند.
- برچسب تب «اهداف» به «دارایی» تغییر کرد تا محتوای ترکیبی حساب/دارایی/هدف را درست نمایندگی کند.
- Header هر صفحه icon مرتبط دارد و subtitle تا دو خط قابل نمایش است.
- نمودار دسته‌بندی در موبایل عمودی شد تا legend فشرده نشود.
- سه معیار Forecast به چینش دو مورد + یک مورد تمام‌عرض تبدیل شد.
- دکمه افزودن دارایی primary و تمام‌عرض شد؛ طلب و بدهی در ردیف دوم قرار گرفتند.
- کارت دارایی، حساب و انتقال برای مبالغ طولانی محدودیت عرض و ellipsis/wrap دارد.
- کارت تراکنش و Anomaly برای مبالغ بزرگ از صفحه خارج نمی‌شوند.
- Settings دارای progressive disclosure برای نمایش همه Ruleها و Patternها شد.
- Empty stateها از متن خالی به icon + پیام واضح تبدیل شدند.
- توضیح semantics برای نمودارها و ردیف تراکنش اضافه شد.
- icon اعلان به asset اختصاصی اپ تغییر کرد.
- فونت‌های بلااستفاده حذف شدند و حجم source حدود ۲۸۰ کیلوبایت کاهش یافت.

فایل‌های اصلی UI:

- `ui/FinanceHomeUi.kt`
- `ui/FinanceHomeLogic.kt`
- `ui/FinanceDesignSystem.kt`
- `ui/FinanceDashboardUi.kt`
- `ui/FinancePredictiveUi.kt`
- `ui/FinanceWealthUi.kt`
- `ui/FinanceSettingsUi.kt`
- `ui/FinanceManagerAppUi.kt`

## 5) ایرادهای باقی‌مانده و اولویت اصلاح

### P0 — قبل از انتشار عمومی

#### 5.1 Build، Lint و تست Android کامل

در محیط بررسی، Gradle wrapper نیازمند دانلود Gradle 9.7.1 بود و دسترسی شبکه/Android SDK آماده نبود؛ بنابراین `assembleDebug` و `lintRelease` در این محیط کامل نشد. باید pipeline رسمی پروژه اجرا و سبز شود:

```bash
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

همچنین Release واقعی باید با signing secretهای CI ساخته و نصب شود.

#### 5.2 حریم خصوصی متن خام پیامک

`rawSms` در Room نگهداری می‌شود و در صورت فعال بودن Sync، به سرور ارسال می‌شود. این بزرگ‌ترین ریسک حریم خصوصی پروژه است؛ چون پیامک ممکن است نام، شماره حساب، مانده و اطلاعات جانبی داشته باشد.

پیشنهاد:

- گزینه Sync بدون متن خام؛ فقط فیلدهای استخراج‌شده ارسال شوند.
- حذف یا redact شماره حساب/کارت از raw text.
- retention قابل تنظیم؛ مثلاً حذف متن خام پس از ۳۰ یا ۹۰ روز.
- Privacy Center شفاف با نمایش دقیق داده‌های ارسالی.
- رمزگذاری دیتابیس محلی یا حداقل فیلد raw text برای threat model جدی‌تر.

#### 5.3 سخت‌سازی API سرور

API Key و HTTPS پایه خوبی دارند، اما موارد زیر باقی است:

- rate limiting و محدودیت تلاش ناموفق وجود ندارد.
- محدودیت طول برای بسیاری از stringها و `raw_sms` تعریف نشده است.
- نوع‌هایی مانند `Literal[...] | str` عملاً هر رشته‌ای را قبول می‌کنند.
- CHECK constraintهای دیتابیس برای type/status/unit/kind وجود ندارد.
- جدول server-side `goal_movements` Foreign Key اعلام‌شده ندارد؛ validation فقط در endpoint انجام می‌شود.
- محدودیت اندازه body و تعداد آیتم‌ها باید در reverse proxy و Pydantic صریح شود.
- audit log امنیتی و device/session management وجود ندارد.

#### 5.4 Room schema و Migration test

`exportSchema = true` است ولی پوشه `app/schemas` فقط `.gitkeep` دارد. باید schema نسخه 1 تا 8 در repository نگهداری و MigrationTest با دیتابیس‌های نسخه قدیمی اضافه شود. نبود schema history بررسی تغییرات و migration آینده را پرریسک می‌کند.

### P1 — کیفیت، مقیاس و نگهداری

#### 5.5 Paging و Queryهای aggregate

`TransactionDao.observeAll()` کل تراکنش‌ها را وارد حافظه می‌کند و Analytics در هر تغییر، فهرست را چند بار scan می‌کند. برای داده چندساله:

- صفحه تراکنش‌ها با Paging 3 ساخته شود.
- مجموع ماه، دسته، pending count و حساب‌ها تا جای ممکن با SQL aggregate محاسبه شوند.
- Analytics سنگین cache و incremental شود.
- benchmark با ۱۰هزار، ۵۰هزار و ۱۰۰هزار تراکنش انجام شود.

#### 5.6 Navigation تطبیقی

در تمام عرض‌ها Bottom Navigation ثابت است. برای تبلت و foldable باید Navigation Rail یا adaptive navigation استفاده شود و صفحه گزارش/تراکنش بتواند دو-pane شود.

#### 5.7 String resources و Localization

حدود ۱۲۹ فراخوانی مستقیم `Text("...")` در Kotlin وجود دارد. همه متن‌ها باید به `strings.xml` منتقل شوند تا:

- ترجمه و تغییر copy ساده شود.
- تست و دسترس‌پذیری بهتر شود.
- plural و format درست برای اعداد فراهم شود.

#### 5.8 تقسیم فایل‌های بزرگ

فایل‌های بزرگ فعلی:

- `FinanceSettingsUi.kt`: حدود ۹۱۶ خط
- `FinanceWealthUi.kt`: حدود ۵۶۴ خط
- `FinanceDashboardUi.kt`: حدود ۵۳۵ خط
- `FinanceTransactionsUi.kt`: حدود ۵۲۲ خط
- `FinanceAnalyticsUi.kt`: حدود ۴۷۵ خط
- `FinanceGoalsUi.kt`: حدود ۴۷۴ خط

پیشنهاد: هر feature به `screen / components / state / dialogs` شکسته شود و event/state به مدل مشخص UI منتقل شود.

#### 5.9 تحویل Receiver به WorkManager

پردازش SMS با `goAsync` و coroutine انجام می‌شود. برای مقاومت بهتر در برابر kill شدن process، Receiver فقط payload حداقلی را ثبت و Unique Work را enqueue کند؛ پردازش، DB و Sync در Worker انجام شوند.

#### 5.10 سیاست Unique Work Sync

در triggerهای پرتعداد، chain فعلی WorkManager باید از نظر انباشته شدن بررسی شود. سیاست پیشنهادی معمولاً یک unique sync با debounce/KEEP و drain کامل queue است، نه ساخت زنجیره طولانی برای هر رویداد.

#### 5.11 تست‌های UI و Accessibility

موارد لازم:

- Compose UI test برای Home، Transactions، Settings و Goal dialog.
- screenshot test در عرض ۳۲۰، ۳۶۰، ۴۱۲ و ۶۰۰dp.
- font scale حداقل 1.0، 1.3 و 2.0.
- TalkBack و ترتیب focus.
- dark mode، RTL، حالت بدون داده و مبالغ بسیار طولانی.
- deny دائم مجوز SMS/Notification و برگشت از Settings سیستم.

### P2 — پاک‌سازی و توسعه تدریجی

- بررسی و حذف کدهای بلااستفاده مانند `CategorySuggester.kt` در صورت عدم استفاده واقعی.
- نمایش Snackbar یا نتیجه صریح برای حرکت نامعتبر هدف؛ اکنون بعضی failureها فقط نادیده گرفته می‌شوند.
- افزودن logging ساختاریافته بدون داده حساس.
- تعریف Analytics opt-in برای crash/performance، بدون مبلغ، SMS یا شناسه مالی.
- یکپارچه‌سازی naming فارسی و انگلیسی در data model و UI copy.
- افزودن Design System component catalog و Previewهای استاندارد.

## 6) پیشنهاد قابلیت‌های محصول

### قابلیت‌های با ارزش بالا برای کاربر

1. **تقویم جریان نقدی:** نمایش حقوق، اقساط، قبض و پرداخت‌های تکرارشونده روی تقویم شمسی.
2. **مرکز اشتراک‌ها و قبوض:** تشخیص recurring، تاریخ پرداخت بعدی، هشدار قبل از سررسید و امکان Ignore.
3. **تطبیق حساب:** کاربر بتواند موجودی واقعی بانک را با موجودی آخرین SMS مقایسه و اختلاف را ثبت کند.
4. **بودجه پیشنهادی:** پیشنهاد سقف هر دسته بر اساس میانگین ۳ ماه و درآمد پایدار.
5. **برنامه بازپرداخت بدهی:** روش Snowball/Avalanche، زمان تسویه و هزینه سود.
6. **واریز خودکار مفهومی به هدف:** پس از ثبت درآمد، پیشنهاد تخصیص درصدی به هدف‌ها.
7. **گزارش قابل اشتراک:** خروجی CSV/Excel/PDF با امکان حذف اطلاعات حساس.
8. **Privacy Center:** مشاهده داده محلی، داده Sync‌شده، retention، پاک‌سازی raw SMS و قطع کامل Sync.
9. **قفل بیومتریک:** قفل ورود و مخفی کردن مبلغ‌ها در recent apps/notification.
10. **Inbox مالی:** یک صفحه برای موارد نیازمند اقدام: تراکنش نامطمئن، بودجه در خطر، قسط نزدیک و Sync خطادار.
11. **قواعد هوشمند قابل ویرایش:** کاربر Rule یادگرفته‌شده را ویرایش، اولویت‌بندی و تست کند.
12. **تراکنش دستی و Split:** تقسیم یک خرید بین چند دسته و ثبت هزینه نقدی.

### قابلیت‌های مدیریت سرور و پشتیبانی

1. داشبورد سلامت Sync و تعداد deviceهای متصل.
2. مدیریت device/session و لغو دسترسی هر دستگاه.
3. audit log برای push، pull، backup و restore بدون ذخیره payload حساس.
4. backup زمان‌بندی‌شده، رمزگذاری‌شده و restore آزمایش‌شده.
5. rate limit، IP allowlist اختیاری و هشدار تلاش ناموفق.
6. retention policy و job حذف tombstone/raw text قدیمی.
7. export کامل و امکان حذف دائمی حساب/پروفایل.
8. نمایش conflict و ابزار merge برای Ruleها و داده پروفایل.

## 7) اصول UX پیشنهادی برای ادامه طراحی

- صفحه Home فقط وضعیت، اقدام مهم و آخرین فعالیت را نشان دهد؛ جزئیات در صفحه تخصصی بماند.
- در هر بخش یک Primary Action مشخص وجود داشته باشد؛ سه دکمه هم‌وزن کنار هم در موبایل استفاده نشود.
- مبلغ، وضعیت و نام پذیرنده باید قبل از metadata دیده شوند.
- رنگ قرمز فقط برای هزینه/خطر/حذف و سبز برای درآمد/موفقیت استفاده شود.
- اطلاعات حساس به‌صورت پیش‌فرض در notification کامل نمایش داده نشوند.
- empty، loading، error، permission denied و offline جزو طراحی اصلی باشند، نه حالت فرعی.
- دکمه‌های لمسی کوچک نشوند و با font scale بزرگ نیز متن از کارت خارج نشود.
- تنظیمات پیشرفته با progressive disclosure نمایش داده شوند.
- برای نمودار همیشه summary متنی قابل دسترس وجود داشته باشد.

## 8) نتیجه تست‌های انجام‌شده در این بررسی

| آزمون | نتیجه |
|---|---|
| `python3 server/smoke_test.py` | موفق |
| `python3 -m compileall -q server` | موفق |
| Parse همه XMLهای `res` | موفق |
| Smoke منطق Kotlin برای تاریخ/Analytics/Formatter/Pattern | موفق |
| Smoke واقعی `GenericBankSmsParser` برای OTP و برداشت سامان | موفق |
| بررسی whitespace با `git diff --check` | موفق |
| syntax inspection فایل‌های Compose تغییرکرده | خطای syntax مشاهده نشد |
| Android Gradle unit/lint/assemble | در این محیط اجرا نشد؛ Gradle distribution و Android SDK در دسترس نبود |

## 9) چک‌لیست انتشار پیشنهادی

- [ ] Gradle Sync با JDK 17 و SDK 36
- [ ] اجرای `testDebugUnitTest`, `lintRelease`, `assembleDebug`
- [ ] اجرای `assembleRelease` و `bundleRelease` با signing واقعی
- [ ] نصب Debug و Release روی حداقل API 26 و یک دستگاه Android جدید
- [ ] تست migration از نسخه‌های 1، 5، 7 و 8 با داده واقعی نمونه
- [ ] commit فایل‌های `app/schemas`
- [ ] تست عرض ۳۲۰/۳۶۰/۴۱۲/۶۰۰dp و font scale 2.0
- [ ] تست TalkBack، RTL، dark mode و keyboard/IME
- [ ] تست deny مجوزها، import ۲۰هزار SMS و kill/restart process
- [ ] تست Sync قطع‌شده، timeout، API Key غلط، conflict و restore backup
- [ ] تصمیم رسمی درباره raw SMS، retention و Privacy Policy
- [ ] سخت‌سازی reverse proxy: TLS، body limit، rate limit، firewall و log redaction
- [ ] تست Google Play policy برای مجوزهای restricted SMS قبل از انتشار Store

## 10) فایل‌های تحویلی این بازبینی

- سورس اصلاح‌شده Android و Server
- تست‌های جدید و اصلاح‌شده
- `CHANGELOG.md` با بخش Unreleased
- این گزارش: `PROJECT_AUDIT_FA.md`
- patch مستقل برای مشاهده یا اعمال تغییرات

