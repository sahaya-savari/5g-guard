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

## Physical-Device Verification (`CPH2569` - Completed Where Feasible)

1. [x] **Package & Single Launcher Check**: Verified single `'5G Guard'` launcher (`com.guard5g/.MainActivity`); `com.guard5g.qa` (`5G Guard QA`) isolated for QA instrumentation. (Ask user before uninstalling `com.guard5g.qa` / `com.guard5g.qa.test`.)
2. [x] **Release APK Install & Version**: Installed signed `app-release.apk` (`2,874,786` bytes, `versionCode 11`, `versionName 2.0.0`) on `CPH2569`.
3. [x] **Active Monitoring & Live Signal/Traffic**: Granted `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, and `GET_USAGE_STATS`; started `GuardService` foreground monitoring (`STARTED_MONITORING=true`, `SERVICE_ACTIVE=True`) and captured live signal/traffic dialogs.
4. [x] **App-Wise Usage, Network Tools & Settings**: Verified `Activity -> Overview`, `Usage`, `Incidents`, `Speed`, `Network mode` & `Safe 5G Only` warning, `Connection check`, `Settings`, Light/Dark themes, and Landscape (`24` unique production + `66` unique QA = `90` unique screenshots).
5. [x] **Instrumentation on `CPH2569`**: `MainActivityInstrumentationTest` (`3/3`) + `VisualAuditCaptureTest` (`2/2`) passed (`OK (5 tests)`), `0` fatal crashes in `logcat`, device defaults restored (`font_scale=1.15`, `night=yes`, portrait).
6. [ ] **Field-Only Scenarios**: Voice call suppression, dual-SIM slot switch, live carrier roaming, overnight Doze battery comparison, and live GitHub `v2.0.0+` update download remain in `NOT_VERIFIED.md`.

## Production Release Gates (Only After Explicit User Approval)

- [ ] Complete all physical-device verification items above and fix any discovered defects.
- [ ] Update `website/download/index.html` for `v2.0.0` release link & SHA-256 and deploy website.
- [ ] Merge/sync verified `polish/v2.0.0-ux` to `main`, push to GitHub and GitLab, and verify CI passes.
- [ ] Publish `v2.0.0` release tag & verify GitHub Release + GitLab Release artifacts (`5g-guard.apk`, `5g-guard.aab`, `SHA256SUMS.txt`) and in-app updater compatibility.
