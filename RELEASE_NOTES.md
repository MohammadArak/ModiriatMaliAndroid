# ModiriatMali 1.9.0

نسخه 1.9.0 مرحله آماده‌سازی Release را کامل می‌کند.

## مهم‌ترین تغییرات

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
- Workflow دستی Ubuntu Self-hosted برای Debug/Release و Artifactهای قابل دانلود
- جایگزینی Gradle Wrapper غیراستاندارد با Wrapper رسمی 9.7.1 و کنترل checksum
- رفع خطاهای build در Kotlin/Compose و به‌روزرسانی AGP به 9.3.2
- اعمال واقعی تنظیمات Redaction روی Sender و متن خام SMS پیش از Sync
- ثبت Room Schema نسخه 8 داخل پروژه

## خروجی Release

در اجرای `Android CI & Release` با `build_mode=release`:

```text
ModiriatMali-v1.9.0-release.apk
ModiriatMali-v1.9.0.aab
ModiriatMaliAndroid-v1.9.0-source.zip
SHA256SUMS.txt
```

برای Release باید چهار GitHub Secret امضا تنظیم شده باشند و فایل Room Schema نسخه 8 داخل Repository Commit شده باشد.

راهنمای Runner شخصی Ubuntu در `docs/SELF_HOSTED_RUNNER_UBUNTU_FA.md` قرار دارد.
