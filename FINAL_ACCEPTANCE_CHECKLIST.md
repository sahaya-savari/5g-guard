# 5G Guard v2.0.0 - Final Acceptance Checklist (Pre-Device Gate)

- **Product**: 5G Guard (`com.guard5g`)
- **Target Version**: `2.0.0` (`versionCode 11`)
- **Branch**: `polish/v2.0.0-ux`
- **Publication Hold**: Active (no push, tag, release, or website deployment until explicit user approval)

## Build, Signature & Automated Verification

| Check | Status | Evidence |
|---|---|---|
| Clean Gradle Build | Unit & release verified | `.\gradlew.bat clean test lintDebug assembleDebug assembleDebugAndroidTest -PrequireReleaseSigning=true assembleRelease bundleRelease` exited 0 |
| Unit & Regression Tests | Unit tested (`63/63`) | 63 tests across 25 classes (`0` failures, `0` errors, `0` skipped), including `AuditRegressionTest` |
| Android Lint | Static check passed | `lintDebug`: `0` errors, `0` warnings |
| Emulator Instrumentation Tests | Emulator instrumentation tested (`5/5`) | `MainActivityInstrumentationTest` (`3/3`) and `VisualAuditCaptureTest` (`2/2`) passed on `Medium_Phone_API_37.0` (`com.guard5g.qa`) |
| Signed Release APK | Artifact verified | `app/build/outputs/apk/release/app-release.apk` (`2,874,786` bytes), SHA-256 `A78C8D29395742B53C044FAEFCFFD7C57CCA54AC4F29588227F79AA957A029CA`, `apksigner` verified (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`) |
| Signed Release AAB | Artifact verified | `app/build/outputs/bundle/release/app-release.aab` (`1,133,738` bytes), SHA-256 `959C2C7B6ED4AB85C065FE91CD1720DF8AA88BB7F8E061B0944943EB41778A6A` |
| Single Production App Identity | Artifact verified | `aapt2 dump badging`: `package: name='com.guard5g'`, `application-label:'5G Guard'`, 1 `launchable-activity: name='com.guard5g.MainActivity'`; QA builds use `com.guard5g.qa` / `'5G Guard QA'` |
| Website Static Build | Verified | `python tools/build_website.py` -> `8 pages, 15 files, build\website-dist` |

## Requirement Reconciliation Summary

| Requirement Area | Status | Actual Source Files | Remaining Limitations |
|---|---|---|---|
| Credential & Export Hygiene | Source reviewed & verified | `app/build.gradle`, sanitized export allowlist | None in code; rotate keystore/key passwords if prior `5G_Guard_Final_Source_Review.zip` left local machine |
| Backup Atomicity & Schema v2 | Unit tested & source reviewed | `app/src/main/java/com/guard5g/backup/BackupManager.java`, `MainActivity.java`, `History.java`, `AppBudgetStore.java` | Interactive SAF file picker round-trip awaits physical-device check |
| Speed-Test HTTP Validation, Jitter, Median & Caps | Unit tested & source reviewed | `app/src/main/java/com/guard5g/speedtest/LibreSpeedHttpEngine.java`, `LibreSpeedDirectory.java` | Live carrier speed test on physical SIM awaits device approval |
| App-Wise Usage, Partial Availability, FG/BG & Top Consumer | Unit tested & source reviewed | `app/src/main/java/com/guard5g/usage/AppUsageRepository.java`, `Usage.java`, `MainActivity.java` | Live `NetworkStatsManager` readings on physical device await reconnection |
| App Budget Identity, Overflow Protection & Notification IDs | Unit tested & source reviewed | `app/src/main/java/com/guard5g/budget/AppBudgetStore.java`, `GuardService.java` | Live notification delivery awaits physical-device check |
| Weekly Summary Scheduling | Unit tested & source reviewed | `app/src/main/java/com/guard5g/GuardService.java`, `analytics/WeeklySummary.java` | Multi-day Doze scheduling awaits field observation |
| Database Recovery & Clear-All Scope | Source reviewed | `app/src/main/java/com/guard5g/History.java` | SQLite corruption handler verified by inspection |
| In-App Updater | Unit tested & source reviewed | `app/src/main/java/com/guard5g/AppUpdates.java`, `UpdateApkProvider.java` | Live GitHub release check awaits post-release tag |
| Localization (`en`, `ta`, `hi`) | Partially verified | `app/src/main/res/values-ta/`, `values-hi/`, `locales_config.xml` | Core UI, safety warnings, health, and navigation are localized; advanced technical/diagnostic strings remain English |
| Accessibility | Emulator instrumentation tested | `app/src/main/java/com/guard5g/ui/UiComponents.java`, `MainActivity.java` | TalkBack manual sweep awaits physical device |
| Core 5G/4G Monitoring, Signal & Carrier Transitions | Hardware-dependent | `app/src/main/java/com/guard5g/GuardService.java`, `Policy.java`, `NetworkSnapshot.java` | Real carrier NR/NSA/SA transitions require physical 5G SIM & tower |
