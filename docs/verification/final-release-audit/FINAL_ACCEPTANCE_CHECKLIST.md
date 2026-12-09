# 5G Guard v2.0.0 - Final Acceptance Checklist

- **Product**: 5G Guard (`com.guard5g`)
- **Target Version**: `2.0.0` (`versionCode 11`)
- **Branch / Commit**: `polish/v2.0.0-ux` / `412cc7e`
- **Verification Device**: OnePlus `CPH2569` (`5a1f8528`, Android 15)
- **Publication Hold**: Active (all artifacts remain local until explicit user approval)

## Build, Signature & Automated Verification

| Check | Status | Evidence |
|---|---|---|
| Clean Gradle Build | Implemented and verified | `.\gradlew.bat clean test lintDebug assembleDebug assembleDebugAndroidTest -PrequireReleaseSigning=true assembleRelease bundleRelease` exited 0 |
| Unit & Integration Tests | Implemented and verified | 55 tests across 24 test classes (`0` failures, `0` errors, `0` skipped) |
| Android Lint | Implemented and verified | `lintDebug`: `0` errors, `0` warnings |
| Instrumentation Tests (`CPH2569`) | Implemented and verified | `MainActivityInstrumentationTest` (`3/3`) and `VisualAuditCaptureTest` (`2/2`) passed on `com.guard5g.qa` (`OK (5 tests)`) |
| Signed Release APK | Implemented and verified | `2,852,218` bytes, SHA-256 `BA91B91DAB296E7230DDC51009717516EF9CF4435EDB7ABFDEB076657B878F1F`, `apksigner` verified (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`) |
| Signed Release AAB | Implemented and verified | `1,124,281` bytes, SHA-256 `F54C7DA975B71025E6E885FC36D9EE58E91C53E3B8BEC7968E29D3EE7E20767B`, `jarsigner -verify` passed |
| Safe In-Place Device Install | Implemented and verified | Installed on `CPH2569` via `adb -s 5a1f8528 install -r`; `versionCode=11`, `versionName=2.0.0`, user data preserved |
| Website Static Build | Implemented and verified | `python tools/build_website.py` -> `8 pages, 15 files, build\website-dist` |

## Requirement Reconciliation Summary

| Requirement Area | Status | Source / Evidence | Remaining Limitations |
|---|---|---|---|
| Core 5G/4G Monitoring & Signal Freshness | Implemented and verified | `GuardService.java`, `GuardCore.java`, `NetworkStatsMonitor` unit tests, `CPH2569` live session | Real-world carrier NR handover / NSA-to-SA transitions depend on live cell tower conditions (`NOT_VERIFIED.md`) |
| Activity Navigation & Tab Alignment | Implemented and verified | `MainActivity.java`, `UiComponents.shouldUseScrollableTabs`, `VisualAuditCaptureTest` (`200%` font scale & landscape) | None |
| Typography & Contrast Hierarchy | Implemented and verified | `UiComponents.FontHolder` (`Roboto-Regular.ttf` + `sans-serif` `400/500/600`), `ThemePalette.java`, `MainActivityInstrumentationTest` | None |
| Unified Dialog & Picker Theme | Implemented and verified | `UiComponents.GuardDialogBuilder`, `GuardDialogLight`/`GuardDialogDark`, `MainActivity.pickerContext`, `VisualAuditCaptureTest` | None |
| Application-Wise Usage & Budgets | Implemented and verified | `AppUsageRepository.java`, `MainActivity.showAppUsageDetails`, `editAppBudget`, `budget`, `04_app_data_usage/`, `qa_dark_budget*.png` | Foreground/background split depends on Android `NetworkStatsManager` bucket granularity |
| Data Visualizations (Donut, Heatmap, Bars, Sparkline) | Implemented and verified | `Charts.java` (`proportionalBar`, `donutChart`, `hourlyFallbacks`, `observedHours`, `sparkline`) | None |
| Speed Test Infrastructure & Safety | Implemented and verified | `SpeedTestEngine.java`, payload caps, privacy disclosure, `06_speed_test/`, `qa_dark_speed_result.png` | Full multi-GB mobile speed test avoided on user SIM to conserve mobile data |
| Safe 5G Only (`*#*#4636#*#*`) Guide | Implemented and verified | `NetworkModeGuide.java`, `guide_oneplus_phone_info.png`, `07_network_tools/01-02` | System `*#*#4636#*#*` radio toggle not triggered automatically for user safety |
| Localization (`en`, `ta`, `hi`) | Implemented and verified | `values/strings.xml`, `values-ta/`, `values-hi/`, `locales_config.xml`, `qa_ta_*`, `qa_hi_*` | None |
| Accessibility (200% Font Scale, 48dp Targets, Content Descriptions) | Implemented and verified | `UiComponents.java`, `MainActivityInstrumentationTest`, `qa_200pct_*` | Screen reader manual sweep recommended during final user acceptance |
| Backup, Restore & Retention | Implemented and verified | `BackupManager.java`, `GuardDb.java`, unit tests, `08_settings_legal/06_settings_backup.png` | None |
| Privacy, Security & Offline-First | Implemented and verified | Zero ads, zero analytics, `AndroidManifest.xml`, clean `5G_Guard_Final_Source_Review.zip` | None |
