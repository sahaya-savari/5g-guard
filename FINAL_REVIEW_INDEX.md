# 5G Guard v2.0.1 - Master Independent Review Index

- **Application**: 5G Guard (`com.guard5g`, single launcher `com.guard5g/.MainActivity`)
- **Version**: `2.0.1` (`versionCode 12`, `minSdk 31`, `compileSdk 37`, `targetSdk 37`)
- **Review Branch**: `review/v2-final-acceptance`
- **Publication Status**: **Publication Hold Active** (APK/AAB/website/main/tags are NOT published; this branch is strictly for sanitized source & verification review)

## 1. Architecture & Core Implementation

- [AndroidManifest.xml](app/src/main/AndroidManifest.xml) - Permissions, single `MAIN`/`LAUNCHER` Activity, foreground service, tile, widget, boot receiver.
- [app/build.gradle](app/build.gradle) - Java 17, API 37, release signing via env/`keystore.properties` (excluded from repo), isolated `.qa` flavor (`5G Guard QA`).
- [MainActivity.java](app/src/main/java/com/guard5g/MainActivity.java) - Navigation, Home/Activity/Usage/Incidents/Speed/Settings/About UI, backup preview/atomic restore, budget dialogs.
- [GuardService.java](app/src/main/java/com/guard5g/GuardService.java) - Foreground monitoring lifecycle, telephony/network callbacks, budget/weekly summary scheduling, notifications.
- [Policy.java](app/src/main/java/com/guard5g/Policy.java) & [NetworkSnapshot.java](app/src/main/java/com/guard5g/NetworkSnapshot.java) - Pure-Java monitoring state machine and snapshot model.
- [History.java](app/src/main/java/com/guard5g/History.java) & [ActivityData.java](app/src/main/java/com/guard5g/ActivityData.java) - SQLite v9 schema, migrations, clock reconciliation, backup/restore, clear-all.
- [BackupManager.java](app/src/main/java/com/guard5g/backup/BackupManager.java) - Schema v2 backup serializer, allowlist validation, and verified rollback coordinator (`executeRestore`).
- [AppUsageRepository.java](app/src/main/java/com/guard5g/usage/AppUsageRepository.java) & [Usage.java](app/src/main/java/com/guard5g/Usage.java) - Independent Mobile/Wi-Fi availability, transport-specific FG/BG, `topConsumer`, and date-range windows.
- [AppBudgetStore.java](app/src/main/java/com/guard5g/budget/AppBudgetStore.java) - Per-UID/package budget persistence, overflow-safe thresholds, strict parsing.
- [LibreSpeedHttpEngine.java](app/src/main/java/com/guard5g/speedtest/LibreSpeedHttpEngine.java) & [LibreSpeedDirectory.java](app/src/main/java/com/guard5g/speedtest/LibreSpeedDirectory.java) - HTTPS speed test with HTTP 2xx validation, chronological jitter, even-sample median, strict byte caps, and RFC-8259 JSON parser.
- [AppUpdates.java](app/src/main/java/com/guard5g/AppUpdates.java) - GitHub release updater with SHA-256, signing certificate, and `versionCode` checks.
- [Charts.java](app/src/main/java/com/guard5g/ui/Charts.java), [UiComponents.java](app/src/main/java/com/guard5g/ui/UiComponents.java), [ThemePalette.java](app/src/main/java/com/guard5g/ui/ThemePalette.java), [NetworkModeGuide.java](app/src/main/java/com/guard5g/ui/NetworkModeGuide.java) - Visualizations, Roboto typography, unified dialogs, Safe 5G Only guide.
- [tools/verify_and_package_source.py](tools/verify_and_package_source.py) - Automated secret-scanning & allowlist source export gate.

## 2. Verification Documentation

- [FINAL_DEFECT_REGISTER.md](FINAL_DEFECT_REGISTER.md) - P0-P3 defect register, fixes, remaining limitations, and release tag strategy.
- [FINAL_ACCEPTANCE_CHECKLIST.md](FINAL_ACCEPTANCE_CHECKLIST.md) - Build, signature, test, and requirement reconciliation checklist.
- [NOT_VERIFIED.md](NOT_VERIFIED.md) - Honest hardware, carrier, localization, and field limitations.
- [README.md](README.md), [CHANGELOG.md](CHANGELOG.md), [SECURITY.md](SECURITY.md)
- [V2_REQUIREMENTS_MATRIX.md](docs/planning/V2_REQUIREMENTS_MATRIX.md)
- [V2_RELEASE_CHECKLIST.md](docs/release/V2_RELEASE_CHECKLIST.md)
- [V2_VERIFICATION_REPORT.md](docs/verification/V2_VERIFICATION_REPORT.md)
- [LOCAL_QA_REPORT.md](docs/verification/LOCAL_QA_REPORT.md)
- [NETWORK_PRIVACY_AUDIT.md](docs/security/NETWORK_PRIVACY_AUDIT.md)
- [COMPONENT_INTERACTION_MATRIX.md](docs/verification/COMPONENT_INTERACTION_MATRIX.md)
- [SCREEN_BY_SCREEN_MATRIX.md](docs/verification/SCREEN_BY_SCREEN_MATRIX.md)
- [VISUALIZATION_VERIFICATION_MATRIX.md](docs/verification/VISUALIZATION_VERIFICATION_MATRIX.md)
- [EDGE_CASE_VERIFICATION_MATRIX.md](docs/verification/EDGE_CASE_VERIFICATION_MATRIX.md)
- [SETTINGS_MATRIX.md](docs/verification/SETTINGS_MATRIX.md)
- [UI_UX_POLISH_REPORT.md](docs/verification/UI_UX_POLISH_REPORT.md)
- [DEVICE_COMPATIBILITY.md](docs/verification/DEVICE_COMPATIBILITY.md)
- [PERFORMANCE_REPORT.md](docs/verification/PERFORMANCE_REPORT.md)

## 3. Automated Verification & Release Candidate Artifacts

- **Unit & Regression Tests**: **64 tests** across **25 classes** passed (`0` failures, `0` errors, `0` skipped) including [AuditRegressionTest.java](app/src/test/java/com/guard5g/AuditRegressionTest.java).
- **Android Lint**: `0` errors, `0` warnings (`lintDebug`).
- **Emulator Instrumentation (`Medium_Phone_API_37.0`, `v2.0.1` build)**: `MainActivityInstrumentationTest` (**4/4 passed**) on `Medium_Phone_API_37.0` (prior `VisualAuditCaptureTest` `2/2` also passed on earlier checkpoint).
- **Website Validation**: `python tools/build_website.py` (`8 pages, 15 files`).
- **Signed Release APK** (local, unpublished): `2,881,674` bytes, SHA-256 `6E049842B4AD53365949916C9A50B11D8194FE632D6E13E1E653A320DD8AABF1` (`apksigner` verified; matches `CPH2569` installed `base.apk`).
- **Signed Release AAB** (local, unpublished): `1,136,756` bytes, SHA-256 `71F289B3FC1EB59F80DD0A6DB3D3E7ADCA60E1EC789585FFB69260A368E54336` (`jarsigner` verified).
- **GitHub Actions Secrets**: `0` configured currently; `.github/workflows/release.yml` requires `GUARD_KEYSTORE_BASE64`, `GUARD_KEYSTORE_PASSWORD`, `GUARD_KEY_ALIAS`, `GUARD_KEY_PASSWORD` before publishing `v2.0.1`.
- **Signing Certificate Fingerprint**: `CN=5G Guard Release`, SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`.
- **Visual Audit Evidence**: Representative sanitized screenshots and manifest are in `docs/verification/final-release-audit/` locally (with full PDF/ZIP packages stored locally rather than bloated into Git).
