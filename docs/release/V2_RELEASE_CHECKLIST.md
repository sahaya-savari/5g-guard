# 5G Guard v2.0.0 - Release & Physical-Device Verification Checklist

## Pre-Physical-Device Gates (Completed at `3edc8d9` / `ba6ffe0`)

- [x] Unit & regression tests pass (`.\gradlew.bat test` - **63 tests across 25 classes**, 0 failures, 0 errors, 0 skipped)
- [x] Emulator instrumentation tests pass on `Medium_Phone_API_37.0` (`MainActivityInstrumentationTest` 3/3 + `VisualAuditCaptureTest` 2/2 = **5/5**)
- [x] Android Lint passes with **0 errors, 0 warnings** (`.\gradlew.bat lintDebug`)
- [x] Debug & QA APKs build cleanly (`com.guard5g.qa` labeled `5G Guard QA`)
- [x] Signed release APK & AAB build (`.\gradlew.bat -PrequireReleaseSigning=true assembleRelease bundleRelease`)
  - `app-release.apk`: `2,874,786` bytes, SHA-256 `A78C8D29395742B53C044FAEFCFFD7C57CCA54AC4F29588227F79AA957A029CA`
  - `app-release.aab`: `1,133,738` bytes, SHA-256 `959C2C7B6ED4AB85C065FE91CD1720DF8AA88BB7F8E061B0944943EB41778A6A`
- [x] Sanitized source review archive created (`docs/verification/final-release-audit/5G_Guard_Final_Source_Review.zip`, 156 files, verified zero `keystore.properties` / secrets)
- [x] Website validation & GitHub Pages deployment pass (`python tools/build_website.py`, `website-pages.yml` run `48370127796`, serving `v1.0.0` download link until `v2.0.0` verification finishes)
- [x] Typography scan passes (0 em/en-dashes in maintained v2.0.0 files)

## Remaining Physical-Device Tasks (After Reconnecting `CPH2569` via ADB)

1. **Inspect Installed Packages**: Check `com.guard5g` (production) and remove temporary `com.guard5g.qa` (`5G Guard QA`) only with explicit user approval. Never uninstall or clear data on `com.guard5g`.
2. **In-Place Production Upgrade**: Install signed `app-release.apk` (`2,874,786` bytes) over existing `com.guard5g` (`adb install -r`) and confirm existing history, preferences, budgets, speed-test history, and single `'5G Guard'` launcher icon survive.
3. **Active Monitoring & Signal Verification**: Start/Pause/Resume/Stop monitoring, verify `MonitoringHealth` active state, live RSRP/RSRQ/SINR and traffic readings, notification actions, and Quick Settings tile.
4. **App-Wise Usage, Budgets & Details**: Verify Mobile/Wi-Fi/Combined totals and partial availability disclosures, ranked app list, `topConsumer` across all sort modes, individual app `Technical details` (transport-specific FG/BG), and overall/per-app budget alerts.
5. **Backup & Restore Round-Trip**: Export `5g-guard-backup.txt` (schema v2) and verify Preview + Merge/Replace restore preserves speed tests, SIM labels, clock state, and budgets cleanly.
6. **Speed Test & Network Mode Guide**: Verify Speed test UI/cancellation/result display (minimal data) and Safe 5G Only (`*#*#4636#*#*`) guide + enlarged tutorial screenshot (without altering preferred network mode).
7. **Accessibility, Localization & Visuals**: Verify 200% font scale (including budget dialog), landscape, Light/Dark/Dynamic themes, Tamil/Hindi labels, home-screen widget placement, and TalkBack traversal.
8. **Fresh Final Visual Audit Package**: Capture state-verified production screenshots (`top=107`, `bottom=28`, bottom nav preserved, redacted, deduplicated), generate contact sheets, `5G_Guard_Final_UI_Review.pdf`, `SCREENSHOT_MANIFEST.md`, and `5G_Guard_Final_Visual_Audit.zip`.

## Production Release Gates (Only After Explicit User Approval)

- [ ] Complete all physical-device verification items above and fix any discovered defects.
- [ ] Update `website/download/index.html` for `v2.0.0` release link & SHA-256 and deploy website.
- [ ] Merge/sync verified `polish/v2.0.0-ux` to `main`, push to GitHub and GitLab, and verify CI passes.
- [ ] Publish `v2.0.0` release tag & verify GitHub Release + GitLab Release artifacts (`5g-guard.apk`, `5g-guard.aab`, `SHA256SUMS.txt`) and in-app updater compatibility.
