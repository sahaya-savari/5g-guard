> Historical Checkpoint Note: This report records the pre-publication `v2.0.0` (`3edc8d9`) verification checkpoint. For the published `v2.0.1` (`versionCode 12`) release metadata and checksums, see `release-metadata.json` and `docs/release/V2_RELEASE_CHECKLIST.md`.

# 5G Guard v2.0.0 - Verification Report

## Automated Verification (Commit `3edc8d9` / `ba6ffe0`)

- **Unit & Regression Tests (`.\gradlew.bat test`)**: **63 tests** across **25** test classes passed (`0` failures, `0` errors, `0` skipped), including `AuditRegressionTest` covering backup atomicity/allowlist, schema v2 round-trip, upload HTTP 2xx validation, chronological jitter, even-sample median, strict byte caps, JSON directory parsing, transport-specific FG/BG, `topConsumer`, long date ranges, weekly scheduling, and collision-free notification IDs.
- **Android Lint (`.\gradlew.bat lintDebug`)**: **0 errors, 0 warnings**.
- **Instrumentation Tests (`Medium_Phone_API_37.0`)**: Executed `MainActivityInstrumentationTest` (`3/3`) and `VisualAuditCaptureTest` (`2/2`) on `com.guard5g.qa` (**5/5 passed**, `OK (5 tests)`).
- **Website Validation & Deployment**: `python tools/build_website.py` validated `8 pages, 15 files, build\website-dist`; GitHub Actions `website-pages.yml` run `48370127796` succeeded on `main`.
- **Signed Release Candidate Artifacts (`3edc8d9`)**:
  - `app-release.apk`: `2,874,786` bytes, SHA-256 `A78C8D29395742B53C044FAEFCFFD7C57CCA54AC4F29588227F79AA957A029CA`, `apksigner verify` passed (`CN=5G Guard Release`, cert SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`).
  - `app-release.aab`: `1,133,738` bytes, SHA-256 `959C2C7B6ED4AB85C065FE91CD1720DF8AA88BB7F8E061B0944943EB41778A6A`, `jarsigner -verify` passed.
- **Sanitized Source Review Archive**: `docs/verification/final-release-audit/5G_Guard_Final_Source_Review.zip` (`591,431` bytes, `156` files, SHA-256 `1CA50DB224E6C91F121E6F9669490A6344D72A3E15979E1ACA4EE623480676FE`, verified free of `keystore.properties` and secrets).

## Pending Physical-Device Verification (`CPH2569` - Scheduled Next)

Prior `CPH2569` checks verified `v2.0.0` baseline UI and monitoring prior to the `3edc8d9` engineering audit fixes. Re-verification on `CPH2569` is pending for:
- Safe in-place upgrade of the `3edc8d9` signed `app-release.apk` (`2,874,786` bytes) and confirmation of a single `'5G Guard'` launcher icon.
- Active monitoring session, live signal/traffic, app-wise usage/details, backup schema v2 round-trip, speed test UI/cancellation, 200% budget dialog, widget/QS tile, and TalkBack review.
- Generation of the fresh post-repair `final-release-audit` screenshot/PDF/manifest/ZIP package.
- Hardware/carrier-dependent items tracked in `NOT_VERIFIED.md` (voice call suppression, dual-SIM switching, roaming alerts, overnight Doze battery comparison, live GitHub update download).
