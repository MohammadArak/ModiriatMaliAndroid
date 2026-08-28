# Release Audit — v1.10.0

## Release configuration

- applicationId: `com.personal.financemanager`
- versionCode: `20`
- versionName: `1.10.0`
- minSdk: `26`
- targetSdk / compileSdk: `36`
- AGP: `9.3.0`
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
- `exportSchema=true`; current schema is generated as a CI artifact and must be committed before signed release.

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
