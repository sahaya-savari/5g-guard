# 5G Guard v2.0.0 - Local QA & Pre-Device Acceptance Report

**Branch:** `polish/v2.0.0-ux`
**Version:** `2.0.0` (`versionCode 11`, `minSdk 31`, `compileSdk 37`, `targetSdk 37`)
**Publication Hold:** No remote pushes, no tag modifications, no release workflow triggers performed.

## 1. Automated Verification Summary

- **Unit Tests (`.\gradlew.bat test`)**: **55 tests across 24 classes** passed (`failures=0`, `errors=0`, `skipped=0`).
- **Instrumentation Tests (`.\gradlew.bat connectedDebugAndroidTest` on `Medium_Phone_API_37.0(AVD) - 17`)**: **1/1 completed** (`0 skipped`, `0 failed`).
- **Android Lint (`.\gradlew.bat lintDebug`)**: **0 errors**, **0 warnings**.
- **Website Build (`python tools/build_website.py`)**: `8 pages, 15 files, build\website-dist`.
- **Typography Scan**: **0** em-dashes or en-dashes across maintained v2.0.0 app, website, and documentation files.

## 2. Emulator Visual Verification (`Medium_Phone_API_37.0`, API 37)

Captured and visually inspected 8 PNG screenshots in `docs/verification/emulator-screenshots/`:
- `01_home.png`: Warm ivory/graphite/orange Home screen, `Start monitoring`, `Today's connection`, `Show network details`, edge-to-edge bottom navigation.
- `02_activity_overview.png`: Single-line `Overview`, `Usage`, `Incidents`, `Speed` tabs (no mid-word wrapping), `Today`/`7 days`/`Billing cycle` selector, `Connection time & stability`, `Hourly fallback heatmap`, `Export activity CSV`.
- `03_activity_usage.png`: Usage Access off honest empty state + `Enable Usage Access` button.
- `04_settings.png`: All 8 grouped Settings categories with live subtitles and aligned icons.
- `05_about.png`: 5G Guard header (`Version 2.0.0 (11) - MIT License`), `Updates & project`, `Help & support` (`Help & FAQ`, `Safe 5G Only & *#*#4636#*#* guide`).
- `06_network_warning.png`: `Important: Advanced network settings` safety warning gate displayed before `*#*#4636#*#*` tutorial with `Continue to guide`, `Cancel`, and `Recommended settings`.
- `07_home_dark.png`: Dark theme Home + 2x2 `Essential shortcuts` grid (`App usage & budgets`, `Speed test`, `Network mode & 5G guide`, `Connection & data tools`).
- `08_activity_200pct.png`: 200% font scale on Activity tabs (`Usage`, `Incidents`, `Speed` remain single-line in horizontal scroll container without clipping or mid-word breaks).

## 3. Signed Release Candidate Artifacts

- **APK (`app/build/outputs/apk/release/app-release.apk`)**: `2,813,798` bytes
  - SHA-256: `4B4CD88EC3873678991BDB22309D9FD9A5DC9E1A36AADAE0E1CF73F4326E539F`
  - `apksigner verify`: `Verifies` (APK Signature Scheme v2, `CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`)
- **AAB (`app/build/outputs/bundle/release/app-release.aab`)**: `1,114,149` bytes
  - SHA-256: `CFD3BEC40839E282B895D0741E98CE59334268FAA1811E628E35D583A3C6CAAE`
  - `jarsigner -verify`: `jar verified.`

## 4. Evidence Matrices

- `docs/planning/V2_REQUIREMENTS_MATRIX.md`
- `docs/verification/COMPONENT_INTERACTION_MATRIX.md`
- `docs/verification/SCREEN_BY_SCREEN_MATRIX.md`
- `docs/verification/VISUALIZATION_VERIFICATION_MATRIX.md`
- `docs/verification/EDGE_CASE_VERIFICATION_MATRIX.md`
- `docs/security/NETWORK_PRIVACY_AUDIT.md`
- `NOT_VERIFIED.md`
