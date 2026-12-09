# 5G Guard v2.0.0 - Verification Report

## Automated Verification

- **Unit Tests (`.\gradlew.bat test`)**: **54 tests** across 24 test classes passed (0 failures, 0 errors, 0 skipped).
- **Android Lint (`.\gradlew.bat lintDebug`)**: 0 errors, 23 warnings.
- **Instrumentation Tests (`.\gradlew.bat connectedDebugAndroidTest`)**: Executed `MainActivityInstrumentationTest` on `Medium_Phone_API_37.0(AVD) - 17` (`1/1 completed`, `0 skipped`, `0 failed`). Also visually inspected 8 rendered screenshots (`docs/verification/emulator-screenshots/01_home.png` .. `08_activity_200pct.png`) across Light, Dark, and 200% font scale.
- **Website Validation (`python tools/build_website.py`)**: Validated 8 pages, 15 files, canonical URLs, descriptions, relative links, and `sitemap.xml`.
- **Typography Scan**: 0 em-dashes or en-dashes in maintained v2.0.0 app, website, and documentation files.

## Physical-Device Verification (`CPH2569`, Android 15, In-Place Upgrade `1.2.0` -> `2.0.0`)

- **In-Place Upgrade & Data Preservation**: Upgraded `versionCode 10 (1.2.0)` -> `versionCode 11 (2.0.0)` cleanly; existing history (`8 h 28 min` observed, `81%` 5G, `3` fallbacks) and Usage Access grant survived intact.
- **Monitoring & Health**: `MonitoringHealth` detected `Monitoring interrupted` after upgrade and transitioned to `Healthy` upon tapping `Resume monitoring`; `GuardService` confirmed running in foreground (`foregroundId=1`).
- **Network Details**: Verified `Jio True5G - Jio`, `5G SA reported`, `RSRP -84 dBm`, `RSRQ -11 dB`, `SINR 10 dB`, `Home network`, and separate `Display` / `Signal` / `Service` callback freshness.
- **Visualizations & Analytics**: Verified Home proportional bar, Activity Overview donut chart (`81% 5G`), 24-hour hourly fallback heatmap with TalkBack labels, Stability analytics summary, and ranked per-app horizontal proportion bars.
- **App-Wise Usage**: Verified `Combined` (`10.20 GB`), `Mobile` (`10.13 GB`), `Wi-Fi` (`75.66 MB`), and resolved user app names (`WhatsApp`, `X`, `Amazon`, `ChatGPT`, `Clash of Clans`, `Brave`, `Telegram`, `Threads`) with Rx/Tx and FG/BG breakdown.
- **Speed Test (Live)**: Loaded official LibreSpeed public server directory (`https://librespeed.org/backend-servers/servers.php`), ran `Data saver` (max 20 MB) test against `Amsterdam, Netherlands (Clouvider)`: Download `21.7 Mbps`, Upload `1.85 Mbps`, HTTP latency `972.1 ms`, Jitter `808.1 ms`, Data consumed `14.1 MB` (`23 s`), and verified persistence in `Activity -> Speed tests`.
- **Connection Check & Diagnostics**: Verified `Connection check` (`3 of 3 requests succeeded. Median request time: 53 ms.`) and `Privacy-safe diagnostic report` preview with model redaction (`[Redacted by user]`).
- **Accessibility & Stability**: Verified 200% font scale rendering (restored to `1.15`) and `0` fatal crashes in `logcat`.
