# Release Audit — v1.9.0

## Release configuration

- applicationId: `com.personal.financemanager`
- versionCode: `19`
- versionName: `1.9.0`
- minSdk: `26`
- targetSdk / compileSdk: `36`
- AGP: `9.3.2`
- Gradle Wrapper: `9.7.1`
- JDK in CI: `17`
- R8 minification: enabled for Release
- Resource shrinking: enabled for Release

## Data safety

- Android Cloud Backup disabled.
- Cleartext network traffic disabled.
- Server API key stored with Android Keystore.
- In-app backup uses AES-256-GCM + PBKDF2-HMAC-SHA256.
- Backup does not contain raw SMS or server API keys.
- Restore is transactional.
- CSV export is user-selected through Storage Access Framework.

## Database

- Room database version: 8
- Migrations registered: 1→2→3→4→5→6→7→8
- Instrumented test creates a real v1 database and opens it through current Room with all migrations.
- CI verifies final tables, columns, foreign key and preserved legacy transaction.
- `exportSchema=true`; schema v8 is committed and both release workflows verify that it remains current.

## CI / release gates

Signed Release depends on:

1. server smoke test
2. Android unit tests
3. release lint
4. debug APK build
5. Room schema generation
6. migration instrumentation test on API 35 emulator
7. committed schema snapshot check
8. signed Release APK + AAB build
9. APK/AAB signature verification
10. SHA-256 generation

No signing key/password is stored in source control.

The manual-only `.github/workflows/android-self-hosted.yml` provides the same test/lint/signing gates on an Ubuntu x64 self-hosted runner and uploads APK/AAB, mapping, schema and SHA-256 artifacts. Its optional emulator gate runs the v1→v8 migration test when KVM is available.
