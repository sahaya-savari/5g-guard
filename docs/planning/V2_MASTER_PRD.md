# 5G Guard v2.0.0 - Master Product Requirements

## 1. Baseline (Phase 0)

- **Repository**: `https://github.com/sahaya-savari/5g-guard` (mirror: `https://gitlab.com/sahaya-savari/5g-guard`)
- **Website**: `https://sahaya-savari.github.io/5g-guard/`
- **Package ID**: `com.guard5g`
- **Baseline Commit**: `9f506d4f30658b339a436e6b9bdb147ed4cb1640`
- **Baseline Version**: `1.2.0` (`versionCode 10`)
- **Published Stable Release**: `v1.0.0` (`versionCode 6`)
- **Target Release**: `v2.0.0` (`versionCode 11` or higher after release history check)
- **Architecture**: Native Android Java 17, `minSdk 31`, `compileSdk 37`, `targetSdk 37`
- **Baseline Unit Tests**: 33 tests across 8 classes (0 failures, 0 errors, 0 skipped)
- **Baseline Lint**: 0 errors, 0 warnings (`lintDebug`)
- **Baseline Debug APK Size**: `2,997,258` bytes
- **Baseline Dependencies**: Android platform SDK, `junit:junit:4.13.2` (test), `org.xerial:sqlite-jdbc:3.49.1.0` (test)
- **Baseline Permissions**:
  - `READ_PHONE_STATE`
  - `ACCESS_NETWORK_STATE`
  - `INTERNET`
  - `REQUEST_INSTALL_PACKAGES`
  - `PACKAGE_USAGE_STATS`
  - `POST_NOTIFICATIONS`
  - `FOREGROUND_SERVICE`
  - `FOREGROUND_SERVICE_SPECIAL_USE`
  - `RECEIVE_BOOT_COMPLETED`
- **Connected Hardware at Baseline**: None (`adb devices` returned 0 attached devices; physical verification on `CPH2569` pending device connection).

## 2. Product Principles

- Local-first, privacy-first: no ads, no accounts, no subscriptions, no hidden telemetry or cloud backend.
- Honest platform reporting: clearly distinguish Android-reported 5G/4G indicators from radio-level guarantees, and never fabricate unavailable values.
- No VPN-based monitoring, no root requirement, no unnecessary accessibility service.
- Native Android Java 17 architecture with warm ivory, graphite, and orange brand identity.
- Ordinary hyphens only in maintained app text, website content, and documentation (no em-dashes or en-dashes).
