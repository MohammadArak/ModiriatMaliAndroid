# بازطراحی Material 3 — نسخه 1.10.0

این مرحله زبان بصری برنامه را به‌صورت سراسری بازطراحی می‌کند و صرفاً تغییر رنگ یا چند کارت نیست.

## اهداف

- خوانایی و سلسله‌مراتب واضح‌تر در صفحات مالی
- رفتار Responsive روی گوشی کوتاه، گوشی باریک، تبلت و Foldable
- حذف اسکرول‌های تو‌در‌تو و کنترل‌های خارج از صفحه
- یک Design System مشترک برای رنگ، فاصله، شکل، کارت، Icon Tile و Status Pill
- استفاده از الگوهای Material 3 برای Navigation، Bottom Sheet، Surface و فرم‌ها

## تراکنش و Review

صفحه تراکنش‌ها یک LazyColumn واحد دارد. هدر، جست‌وجو، فیلترهای سریع، خلاصه و تراکنش‌ها در یک viewport حرکت می‌کنند. این کار از صفرشدن فضای لیست در ارتفاع‌های کوچک جلوگیری می‌کند.

Review تراکنش در Bottom Sheet تقریباً تمام‌قد باز می‌شود. هدر و اکشن اصلی ثابت‌اند و فقط محتوای میانی با LazyColumn اسکرول می‌شود. IME padding نیز باعث می‌شود هنگام بازشدن کیبورد دکمه‌ها از دسترس خارج نشوند.

## امنیت و حریم خصوصی

صفحه قدیمی View-based با Compose Material 3 بازنویسی شده است. محتوا در یک ستون Responsive با سقف عرض قرار دارد، متن‌ها Wrap می‌شوند و صفحه روی عرض‌های کم از viewport بیرون نمی‌زند.

## ناوبری

- عرض‌های موبایل: Material 3 NavigationBar
- عرض‌های بزرگ: Material 3 NavigationRail
- محتوای اصلی در عرض‌های بزرگ بی‌نهایت کشیده نمی‌شود و سقف عرض دارد.

## زبان بصری

- Primary: Indigo
- Secondary: Teal
- رنگ‌های Income/Expense فقط برای معنا استفاده می‌شوند، نه تزئین
- پس‌زمینه خنثی و Cardهای tonal کم‌ارتفاع
- Radiusها و spacingها از Tokenهای مشترک می‌آیند
- Dark Mode از همان semantic system پیروی می‌کند

## صفحات درگیر

- Home
- Transactions
- Transaction Review
- Wealth / Goals
- Reports / Budgets / Smart insights
- Settings
- SMS diagnostics & learning
- Security & Privacy
- Privacy Gate
- Global navigation shell

## نکته فنی

در این مرحله منطق مالی، Parser پیامک، Room schema، Sync protocol و Backup format عمداً تغییر نکرده‌اند تا بازطراحی UI ریسک داده ایجاد نکند.
