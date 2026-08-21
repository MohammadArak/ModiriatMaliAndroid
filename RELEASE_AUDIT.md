# Release Audit — v1.6.0

## Applied

- Release build uses R8 optimization and resource shrinking.
- Signing configuration reads secrets from environment/Gradle properties or ignored local `keystore.properties`.
- GitHub Actions supports manual `debug` and `release` modes.
- Signed release builds APK + AAB, verifies signatures, creates SHA-256 checksums and publishes a GitHub Release.
- Cleartext networking is denied at manifest and Network Security Config levels.
- Cloud backup and device-to-device transfer are explicitly excluded for app financial data.
- Signing files and generated APK/AAB files are ignored by Git.
- Dependabot is configured for Gradle, GitHub Actions and Python packages.
- System sans-serif is used for Persian UI; no font binaries are bundled in this distributable source package.

## Checks completed in this environment

- `server/smoke_test.py`: PASS
- Android resource / Manifest XML parse: PASS
- GitHub workflow static invariants: PASS
- Release Gradle configuration static invariants: PASS
- Secret/signing material scan: PASS
- Mojibake/encoding scan: PASS
- Version/documentation consistency: PASS

## Build limitation of this environment

A real Gradle invocation was attempted but the wrapper cannot resolve `services.gradle.org` in this execution environment and fails with `java.net.UnknownHostException` before Gradle is downloaded. Therefore `testDebugUnitTest`, `lintRelease`, `assembleRelease` and `bundleRelease` must be confirmed by GitHub Actions or a local machine with internet access. The repository workflow is configured to perform those checks before publishing any signed release.
