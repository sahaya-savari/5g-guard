# 5G Guard v2.0.0 - Local QA & Pre-Device Acceptance Report

**Branch:** `polish/v2.0.0-ux` (pushed to GitHub/GitLab at `ba6ffe0`; `main` synced and website deployed via run `48370127796`)
**Version:** `2.0.0` (`versionCode 11`, `minSdk 31`, `compileSdk 37`, `targetSdk 37`)
**Release Publication Hold:** Remote tags untouched; `release.yml` not triggered; APK/AAB release artifacts remain local until physical-device verification and explicit user approval.

## 1. Automated Verification Summary (`3edc8d9`)

- **Unit & Regression Tests (`.\gradlew.bat test`)**: **63 tests across 25 classes** passed (`failures=0`, `errors=0`, `skipped=0`).
- **Emulator Instrumentation (`Medium_Phone_API_37.0`)**: `MainActivityInstrumentationTest` (`3/3`) + `VisualAuditCaptureTest` (`2/2`) passed (**5/5**).
- **Android Lint (`.\gradlew.bat lintDebug`)**: **0 errors**, **0 warnings**.
- **Website Build (`python tools/build_website.py`)**: `8 pages, 15 files, build\website-dist`.

## 2. Signed Release Candidate Artifacts

- **APK (`app/build/outputs/apk/release/app-release.apk`)**: `2,874,786` bytes
  - SHA-256: `A78C8D29395742B53C044FAEFCFFD7C57CCA54AC4F29588227F79AA957A029CA`
  - `apksigner verify`: Verified (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`)
- **AAB (`app/build/outputs/bundle/release/app-release.aab`)**: `1,133,738` bytes
  - SHA-256: `959C2C7B6ED4AB85C065FE91CD1720DF8AA88BB7F8E061B0944943EB41778A6A`
  - `jarsigner -verify`: `jar verified.`
- **Sanitized Source ZIP**: `docs/verification/final-release-audit/5G_Guard_Final_Source_Review.zip` (`591,431` bytes, `156` files, SHA-256 `1CA50DB224E6C91F121E6F9669490A6344D72A3E15979E1ACA4EE623480676FE`)

## 3. Remaining Work (Requires Physical Device Reconnection)

1. In-place upgrade on `CPH2569` + package inspection (`com.guard5g` vs `com.guard5g.qa`).
2. Live active monitoring, signal/traffic, app-wise usage/details, budgets, schema v2 backup/restore, speed-test cancel/completion, widgets/QS tile, and TalkBack review.
3. Fresh post-repair screenshot/contact-sheet/PDF/ZIP audit package in `docs/verification/final-release-audit/`.
4. Final website `v2.0.0` download update and GitHub/GitLab release publication after explicit approval.
