# 5G Guard v2.0.0 - Verification Report

## Automated Verification

- **Unit Tests (`.\gradlew.bat test`)**: **54 tests** across 24 test classes passed (0 failures, 0 errors, 0 skipped).
- **Android Lint (`.\gradlew.bat lintDebug`)**: **0 errors, 0 warnings** (all 23 prior `UnusedResources` and `SetTextI18n` warnings resolved).
- **Instrumentation Tests (`.\gradlew.bat connectedDebugAndroidTest`)**: Executed `MainActivityInstrumentationTest` on `Medium_Phone_API_37.0(AVD) - 17` (`1/1 completed`, `0 skipped`, `0 failed`).
  - **Emulator ANR Root Cause**: `System UI isn't responding` and `Pixel Launcher isn't responding` during emulator screenshot capture were caused by running Android 17 AVD under CPU software OpenGL (`-gpu swiftshader_indirect`) on Windows; `com.guard5g` had **0 ANRs** on both the emulator and `CPH2569` (confirmed via `dumpsys dropbox` and `logcat`).
- **Website Validation (`python tools/build_website.py`)**: Validated 8 pages, 15 files, canonical URLs, descriptions, relative links, and `sitemap.xml`.
- **Typography Scan**: 0 em-dashes or en-dashes in maintained v2.0.0 app, website, and documentation files.
- **Signed Release Candidate Artifacts**:
  - `app-release.apk`: `2,811,834` bytes, SHA-256 `FD9F4F8AA830209EE34337F38BD5D8E9D5753BCE21977C87C273176C26CCD332`, `apksigner verify` passed (`v2 scheme: true`, `CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`).
  - `app-release.aab`: `1,113,123` bytes, SHA-256 `634BFAC00301AF670D5C32BDD7BA717EFD755EEC837A8214F466468682641EC4`, `jarsigner -verify` passed (`jar verified.`).

## Physical-Device Verification (`CPH2569`, Android 15, `font_scale=1.15`, `Night mode: yes`)

- **In-Place Upgrade & Data Preservation**: Installed signed `app-release.apk` (`versionCode 11`, `versionName 2.0.0`) in-place; preserved existing history (`9 h 39 min` observed, `79%` 5G, `5` fallbacks) and Usage Access grant.
- **Monitoring & Health**: `Start monitoring` started `GuardService` in foreground (`isForeground=true`, `foregroundId=1`, `vis=PRIVATE`); `MonitoringHealth` transitioned to active/paused states accurately.
- **App-Wise Usage & Totals**: Verified `Activity -> Usage` (`Combined 13.54 GB`, `Mobile 13.47 GB`, `Wi-Fi 75.66 MB`, `Top consumer: Amazon Music (1.09 GB, 45.4%)`, search/sort/system toggle).
- **Safe 5G Only & `*#*#4636#*#*` Guide**: Verified safety warning gate, text-wrapping fix on `[Illustration]` cards, and embedded genuine redacted OnePlus `Phone info` screenshot (`guide_oneplus_phone_info.png`, IMEI/phone/IMSI/subID redacted).
- **Device Screenshots**: 17 real-device screenshots captured and inspected in `docs/verification/device-screenshots/` with 0 fatal exceptions in `logcat`. Temporary device settings were not altered (`font_scale=1.15`, `Night mode: yes` preserved).

- **In-Place Upgrade & Data Preservation**: Upgraded `versionCode 10 (1.2.0)` -> `versionCode 11 (2.0.0)` cleanly; existing history (`8 h 28 min` observed, `81%` 5G, `3` fallbacks) and Usage Access grant survived intact.
- **Monitoring & Health**: `MonitoringHealth` detected `Monitoring interrupted` after upgrade and transitioned to `Healthy` upon tapping `Resume monitoring`; `GuardService` confirmed running in foreground (`foregroundId=1`).
- **Network Details**: Verified `Jio True5G - Jio`, `5G SA reported`, `RSRP -84 dBm`, `RSRQ -11 dB`, `SINR 10 dB`, `Home network`, and separate `Display` / `Signal` / `Service` callback freshness.
- **Visualizations & Analytics**: Verified Home proportional bar, Activity Overview donut chart (`81% 5G`), 24-hour hourly fallback heatmap with TalkBack labels, Stability analytics summary, and ranked per-app horizontal proportion bars.
- **App-Wise Usage**: Verified `Combined` (`10.20 GB`), `Mobile` (`10.13 GB`), `Wi-Fi` (`75.66 MB`), and resolved user app names (`WhatsApp`, `X`, `Amazon`, `ChatGPT`, `Clash of Clans`, `Brave`, `Telegram`, `Threads`) with Rx/Tx and FG/BG breakdown.
- **Speed Test (Live)**: Loaded official LibreSpeed public server directory (`https://librespeed.org/backend-servers/servers.php`), ran `Data saver` (max 20 MB) test against `Amsterdam, Netherlands (Clouvider)`: Download `21.7 Mbps`, Upload `1.85 Mbps`, HTTP latency `972.1 ms`, Jitter `808.1 ms`, Data consumed `14.1 MB` (`23 s`), and verified persistence in `Activity -> Speed tests`.
- **Connection Check & Diagnostics**: Verified `Connection check` (`3 of 3 requests succeeded. Median request time: 53 ms.`) and `Privacy-safe diagnostic report` preview with model redaction (`[Redacted by user]`).
- **Accessibility & Stability**: Verified 200% font scale rendering (restored to `1.15`) and `0` fatal crashes in `logcat`.
