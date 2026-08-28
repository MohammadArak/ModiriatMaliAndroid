# ModiriatMali 1.10.0

نسخه 1.10.0 علاوه بر آماده‌سازی Release، بازطراحی سراسری Material 3 و اصلاح تجربه Review تراکنش و حریم خصوصی را ارائه می‌کند.

## مهم‌ترین تغییرات

- بازطراحی سراسری Material 3 با Design System یکپارچه، رنگ‌های semantic، spacing و shape مشترک
- ناوبری Adaptive با NavigationBar در موبایل و NavigationRail در نمایشگرهای بزرگ
- اصلاح اسکرول صفحه تراکنش و Review با LazyColumn واحد و Bottom Sheet تقریباً تمام‌قد
- بازنویسی Security & Privacy و Privacy Gate با Compose و عرض Responsive
- بازطراحی Home، Settings، Reports، Wealth و SMS Lab برای سلسله‌مراتب و خوانایی بهتر
- Backup کامل داده‌های مالی با AES-256-GCM و Password کاربر
- Restore اتمیک و محافظت در برابر Backup خراب/رمز اشتباه
- حذف متن خام SMS و API Key از Backup
- خروجی UTF-8 CSV تراکنش‌ها برای Excel
- Storage Access Framework بدون نیاز به Permission عمومی فایل
- تست Instrumented واقعی Migration از Database v1 تا v8
- CI مستقل Emulator برای Migration Test
- Artifact خودکار Room Schema در Debug Workflow
- الزام Room Schema Commit‌شده و به‌روز قبل از Signed Release
- Release APK/AAB امضاشده با R8 و Resource Shrinking
- GitHub Release خودکار با SHA-256 و Source ZIP
- رفع ناسازگاری Sanitization سرور و تست Batch/Pagination با سقف امنیتی ۵۰۰ رکورد

## خروجی Release

در اجرای `Android CI & Release` با `build_mode=release`:

```text
ModiriatMali-v1.10.0-release.apk
ModiriatMali-v1.10.0.aab
ModiriatMaliAndroid-v1.10.0-source.zip
SHA256SUMS.txt
```

برای Release باید چهار GitHub Secret امضا تنظیم شده باشند و فایل Room Schema نسخه 8 داخل Repository Commit شده باشد.
