# 5G Guard v2.0.0 - Final Acceptance Checklist

- **Product**: 5G Guard (`com.guard5g`)
- **Target Version**: `2.0.0` (`versionCode 11`)
- **Branch**: `polish/v2.0.0-ux`
- **Verification Device**: OnePlus `CPH2569` (`5a1f8528`, Android 15)
- **Publication Hold**: Active (no tag push, release workflow, or website v2.0.0 link update until explicit user approval)

## Build, Signature & Automated Verification

| Check | Status | Evidence |
|---|---|---|
| Clean Gradle Build | Implemented & verified | `.\gradlew.bat clean test lintDebug assembleDebug assembleDebugAndroidTest -PrequireReleaseSigning=true assembleRelease bundleRelease` exited 0 |
| Unit & Regression Tests | Unit tested (`63/63`) | 63 tests across 25 classes (`0` failures, `0` errors, `0` skipped), including `AuditRegressionTest` |
| Android Lint | Static check passed | `lintDebug`: `0` errors, `0` warnings |
| Instrumentation Tests (`CPH2569` + Emulator) | Physical-device & emulator verified (`5/5`) | `MainActivityInstrumentationTest` (`3/3`) and `VisualAuditCaptureTest` (`2/2`) passed on both `Medium_Phone_API_37.0` and `CPH2569` (`com.guard5g.qa`) |
| Signed Release APK | Artifact & device verified | `app/build/outputs/apk/release/app-release.apk` (`2,874,786` bytes), `apksigner` verified (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`) |
| Signed Release AAB | Artifact verified | `app/build/outputs/bundle/release/app-release.aab` (`1,133,738` bytes), `jarsigner -verify` passed |
| Single Production App Identity | Physical-device verified | `com.guard5g`, label `'5G Guard'`, 1 `MAIN/LAUNCHER` activity (`com.guard5g/.MainActivity`); QA builds use `com.guard5g.qa` / `'5G Guard QA'` |
| Website Static Build & Deploy | Verified | `python tools/build_website.py` (`8 pages, 15 files`); `website-pages.yml` run `48370127796` succeeded on `main` |

## Requirement Reconciliation Summary

| Requirement Area | Status | Actual Source Files | Remaining Limitations |
|---|---|---|---|
| Credential & Export Hygiene | Source reviewed & verified | `app/build.gradle`, sanitized export allowlist | None in code; rotate keystore/key passwords if prior `5G_Guard_Final_Source_Review.zip` left local machine |
| Backup Atomicity & Schema v2 | Unit tested & instrumentation verified | `app/src/main/java/com/guard5g/backup/BackupManager.java`, `MainActivity.java`, `History.java`, `AppBudgetStore.java` | Interactive SAF file picker round-trip awaits user acceptance |
| Speed-Test HTTP Validation, Jitter, Median & Caps | Unit tested & UI verified on `CPH2569` | `app/src/main/java/com/guard5g/speedtest/LibreSpeedHttpEngine.java`, `LibreSpeedDirectory.java` | Multi-GB live speed test avoided on user SIM to conserve mobile data |
| App-Wise Usage, Partial Availability, FG/BG & Top Consumer | Unit tested & verified on `CPH2569` | `app/src/main/java/com/guard5g/usage/AppUsageRepository.java`, `Usage.java`, `MainActivity.java` | Verified on `CPH2569` with Usage Access granted (`04_app_data_usage/`) |
| App Budget Identity, Overflow Protection & Notification IDs | Unit tested & controlled QA verified | `app/src/main/java/com/guard5g/budget/AppBudgetStore.java`, `GuardService.java` | Live threshold notification delivery depends on exceeding configured MB cap |
| Weekly Summary Scheduling | Unit tested & source reviewed | `app/src/main/java/com/guard5g/GuardService.java`, `analytics/WeeklySummary.java` | Multi-day Doze scheduling awaits field observation |
| Database Recovery & Clear-All Scope | Source reviewed | `app/src/main/java/com/guard5g/History.java` | SQLite corruption handler verified by inspection |
| In-App Updater | Unit tested & source reviewed | `app/src/main/java/com/guard5g/AppUpdates.java`, `UpdateApkProvider.java` | Live GitHub release check awaits post-`v2.0.0` tag |
| Localization (`en`, `ta`, `hi`) | Partially verified | `app/src/main/res/values-ta/`, `values-hi/`, `locales_config.xml` | Core UI, navigation, health, and safety warnings translated; advanced technical/diagnostic strings remain English |
| Accessibility | Physical-device & QA verified | `app/src/main/java/com/guard5g/ui/UiComponents.java`, `MainActivity.java` | TalkBack manual sweep recommended during final personal inspection |
| Core 5G/4G Monitoring & Signal Readings | Physical-device smoke tested + hardware-dependent | `app/src/main/java/com/guard5g/GuardService.java`, `Policy.java`, `NetworkSnapshot.java` | Active foreground `GuardService` & live signal/traffic verified on `CPH2569`; dual-SIM, roaming & voice-call suppression remain field/hardware-dependent (`NOT_VERIFIED.md`) |
