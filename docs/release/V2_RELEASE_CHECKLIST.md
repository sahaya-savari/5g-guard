# 5G Guard v2.0.0 - Release & Physical-Device Verification Checklist

## Pre-Physical-Device Gates (Stage 1 & 2)

- [x] Unit tests pass (`.\gradlew.bat test` - 54 tests across 24 classes)
- [x] Emulator instrumentation tests pass (`.\gradlew.bat connectedDebugAndroidTest` - 1/1 on `Medium_Phone_API_37.0`)
- [x] Android Lint passes with 0 errors (`.\gradlew.bat lintDebug`)
- [x] Debug APK builds (`.\gradlew.bat assembleDebug`)
- [x] Signed release APK & AAB build (`.\gradlew.bat -PrequireReleaseSigning=true assembleRelease bundleRelease`)
- [x] Website validation passes (`python tools/build_website.py`)
- [x] Typography scan passes (0 em/en-dashes in maintained v2.0.0 files)

## Consolidated Physical-Device Checklist (Stage 3 - Connect CPH2569 via ADB)

1. **Install / Upgrade**: Install signed `app-release.apk` over existing v1.x (or clean install) and verify existing history and preferences survive.
2. **Onboarding & Permissions**: Walk through onboarding (or Settings -> Setup & onboarding guide), grant Phone + Notification permissions, test `Test notification`.
3. **Monitoring & Health**: Start, Pause, Resume, and Stop monitoring; verify `MonitoringHealth` card states and Quick Settings tile.
4. **5G <-> 4G Fallback & Recovery**: Switch preferred mode `5G/4G/3G -> 4G/3G` via Network mode, verify alert, test `Stay on 4G` and `Retry 5G`, restore `5G/4G/3G`, verify recovery and Activity incident card expansion.
5. **Call Suppression, Outage & Quiet Hours**: Place a voice call while monitoring; test 30 s offline outage alert; test quiet hours deferral.
6. **App-Wise Usage & Budgets**: Grant Usage Access, verify Mobile/Wi-Fi/Combined filters, search, sort, per-app details, overall + per-app 80%/100% budgets, and CSV export.
7. **Speed Test**: Configure an authorized LibreSpeed HTTPS server, run Data saver (20 MB) test, test cancellation mid-download, verify Activity -> Speed tests history & CSV export.
8. **Backup, Restore & Diagnostics**: Export `5g-guard-backup.txt`, test Preview + Merge/Replace restore, and preview/copy privacy-safe Diagnostic report.
9. **Themes, Localization & Accessibility**: Test Light/Dark/Dynamic Color, English/Tamil/Hindi, 200% font scaling, portrait/landscape, widget placement, and TalkBack traversal.
10. **Reboot & Overnight Battery**: Reboot device to verify `BootReceiver` gap/resume notification; check overnight battery consumption.

## Production Release Gates (Stage 4)

- [ ] Complete Stage 3 physical-device verification above.
- [ ] Merge `feat/v2.0.0` to `main`, push to GitHub and GitLab, verify CI passes on both.
- [ ] Tag `v2.0.0` and verify GitHub Release + GitLab Release artifacts (`5g-guard.apk`, `5g-guard.aab`, `SHA256SUMS.txt`).
