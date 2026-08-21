# ModiriatMali v1.6

نسخه 1.6 فاز **Release Hardening** است و روی آماده‌سازی پروژه برای خروجی واقعی و قابل انتشار تمرکز دارد.

## تغییرات اصلی

- فعال‌سازی R8/ProGuard و Resource Shrinking برای Build نوع Release
- Signing امن با keystore خصوصی بدون قرار دادن کلید در Repository
- ساخت هم‌زمان Release APK و Android App Bundle (AAB)
- بررسی امضای APK/AAB داخل GitHub Actions
- ساخت فایل `SHA256SUMS.txt` برای کنترل یکپارچگی خروجی‌ها
- تغییر CI به‌گونه‌ای که اجرای دستی/Push فقط Debug APK تستی بدهد و GitHub Release فقط خروجی امضاشده منتشر کند
- Network Security Config برای رد کامل cleartext HTTP
- غیرفعال‌سازی صریح Cloud Backup و Device Transfer برای داده‌های مالی
- اضافه‌شدن ignoreهای signing و artifactهای Release
- اضافه‌شدن Dependabot و راهنمای کامل فارسی Release

## خروجی‌های Release

وقتی workflow از تب Actions با `build_mode = release` اجرا شود و Secrets امضا تنظیم باشند، workflow Release با tag `v1.6.0` را می‌سازد و این فایل‌ها را به آن اضافه می‌کند:

- `ModiriatMali-v1.6.0-release.apk`
- `ModiriatMali-v1.6.0.aab`
- `ModiriatMaliAndroid-v1.6.0-source.zip`
- `SHA256SUMS.txt`

> مجوزهای `READ_SMS` و `RECEIVE_SMS` در Google Play restricted هستند. use-case مدیریت مالی مبتنی بر SMS می‌تواند واجد شرایط بررسی باشد، اما declaration و تأیید Play همچنان لازم است.
