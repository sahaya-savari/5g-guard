# 5G Guard v2.0.1 - Final Acceptance Checklist

- **Product**: 5G Guard (`com.guard5g`)
- **Target Version**: `2.0.1` (`versionCode 12`)
- **Branch**: `polish/v2.0.0-ux` / Review Branch `review/v2-final-acceptance`
- **Publication Hold**: Active (no production APK/AAB release, website deployment, `main` push, or remote tag modification until explicit user approval)

## Build, Signature & Automated Verification

| Check | Status | Evidence |
|---|---|---|
| Clean Gradle Build | Implemented & verified | `.\gradlew.bat clean test lintDebug -PrequireReleaseSigning=true assembleRelease bundleRelease` exited 0 |
| Unit & Regression Tests | Unit tested (`64/64`) | 64 tests across 25 classes (`0` failures, `0` errors, `0` skipped), including `AuditRegressionTest` |
| Android Lint | Static check passed | `lintDebug`: `0` errors, `0` warnings |
| Emulator Instrumentation Tests | Emulator verified (`4/4`) | `MainActivityInstrumentationTest` (`4/4`) passed on `Medium_Phone_API_37.0` on the `v2.0.1` (`versionCode 12`) build (`0` failures, `0` skipped) |
| Signed Release APK | Artifact & `CPH2569` verified | `app/build/outputs/apk/release/app-release.apk` (`2,881,674` bytes), SHA-256 `6E049842B4AD53365949916C9A50B11D8194FE632D6E13E1E653A320DD8AABF1`, `apksigner` verified (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`), installed in-place on `CPH2569` with matching `base.apk` SHA-256 |
| Signed Release AAB | Artifact verified | `app/build/outputs/bundle/release/app-release.aab` (`1,136,756` bytes), SHA-256 `71F289B3FC1EB59F80DD0A6DB3D3E7ADCA60E1EC789585FFB69260A368E54336`, `jarsigner -verify` passed |
| GitHub Release Signing Secrets | Prerequisite pending | `0` secrets currently configured in `sahaya-savari/5g-guard`; `.github/workflows/release.yml` requires `GUARD_KEYSTORE_BASE64`, `GUARD_KEYSTORE_PASSWORD`, `GUARD_KEY_ALIAS`, `GUARD_KEY_PASSWORD` before tagging `v2.0.1` |
| Single Production App Identity | Artifact & device verified | `com.guard5g`, label `'5G Guard'`, 1 `MAIN/LAUNCHER` activity (`com.guard5g/.MainActivity`); temporary QA packages removed from `CPH2569` |
| Website Static Build | Verified | `python tools/build_website.py` (`8 pages, 15 files`) |
| Sanitized Source Export Gate | Verified | `python tools/verify_and_package_source.py` (allowlist + secret scan + nested ZIP inspection) |

## Requirement Reconciliation Summary

| Requirement Area | Status | Actual Source Files | Remaining Limitations |
|---|---|---|---|
| Credential & Export Hygiene | Source reviewed & automated gate verified | `tools/verify_and_package_source.py`, `app/build.gradle` | Rotate keystore/key passwords if prior `9D275DA6...` ZIP left local machine |
| Backup Atomicity, Rollback & Schema v2 | Unit tested & instrumentation verified | `app/src/main/java/com/guard5g/backup/BackupManager.java`, `MainActivity.java`, `History.java`, `AppBudgetStore.java` | Interactive SAF picker round-trip awaits final device check after reconnect |
| Speed-Test HTTP Validation, Jitter, Median & Caps | Unit tested & source reviewed | `app/src/main/java/com/guard5g/speedtest/LibreSpeedHttpEngine.java`, `LibreSpeedDirectory.java` | Multi-GB live speed test avoided on user SIM to conserve mobile data |
| App-Wise Usage, Partial Availability, FG/BG & Top Consumer | Unit tested & verified on `CPH2569` | `app/src/main/java/com/guard5g/usage/AppUsageRepository.java`, `Usage.java`, `MainActivity.java` | Verified on `CPH2569` with Usage Access granted (`04_app_data_usage/01-06`, including ranked list, app details & technical details) |
| App Budget Identity, Overflow Protection & Notification IDs | Unit tested & controlled QA verified | `app/src/main/java/com/guard5g/budget/AppBudgetStore.java`, `GuardService.java` | Live threshold notification depends on exceeding configured MB cap |
| Weekly Summary Scheduling | Unit tested & source reviewed | `app/src/main/java/com/guard5g/GuardService.java`, `analytics/WeeklySummary.java` | Multi-day Doze scheduling awaits field observation |
| Database Recovery & Clear-All Scope | Source reviewed | `app/src/main/java/com/guard5g/History.java` | SQLite corruption handler verified by inspection |
| In-App Updater | Unit tested & source reviewed | `app/src/main/java/com/guard5g/AppUpdates.java`, `UpdateApkProvider.java` | Live GitHub release check awaits post-release tag |
| Localization (`en`, `ta`, `hi`) | Partially verified | `app/src/main/res/values-ta/`, `values-hi/`, `locales_config.xml` | Core UI, navigation, health, and safety warnings translated; technical/diagnostic strings remain English |
| Accessibility | Emulator instrumentation verified | `app/src/main/java/com/guard5g/ui/UiComponents.java`, `MainActivity.java` | TalkBack manual sweep remains in `NOT_VERIFIED.md` |
| Core 5G/4G Monitoring & Signal Readings | Physical-device smoke tested + hardware-dependent | `app/src/main/java/com/guard5g/GuardService.java`, `Policy.java`, `NetworkSnapshot.java` | Active foreground `GuardService` (`isForeground=true`), `GuardWidgetProvider` & `GuardTile` registration, and single `'5G Guard'` launcher verified on `CPH2569` (`F15F3C94...`); live signal/usage screenshots captured on `6C904B12...`; carrier handover, dual-SIM, roaming & voice-call suppression remain in `NOT_VERIFIED.md` |
