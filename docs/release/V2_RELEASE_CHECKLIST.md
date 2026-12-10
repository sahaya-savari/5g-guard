# 5G Guard v2.0.1 - Release & Physical-Device Verification Checklist

## Pre-Release Gates (Completed on `v2.0.1`, `versionCode 12`)

- [x] Unit & regression tests pass (`.\gradlew.bat test` - **64 tests across 25 classes**, 0 failures, 0 errors, 0 skipped)
- [x] Emulator instrumentation tests pass on `Medium_Phone_API_37.0` (`MainActivityInstrumentationTest` **4/4**)
- [x] Android Lint passes with **0 errors, 0 warnings** (`.\gradlew.bat lintDebug`)
- [x] Signed release APK & AAB build (`.\gradlew.bat -PrequireReleaseSigning=true assembleRelease bundleRelease`)
  - `5g-guard.apk`: `2,881,670` bytes, SHA-256 `ee571384fdcc9fb8886d83fdb560f22a1a93bb38b4d92f9347336de9455cc59a`
  - `5g-guard.aab`: `1,136,762` bytes, SHA-256 `702a077371f7c8edfcd579c95802427bef7cdd0ad78da734446f48fffbcc7534`
- [x] Sanitized source export gate (`python tools/verify_and_package_source.py`, 161 files, verified zero `keystore.properties` / secrets)
- [x] Website static build (`python tools/build_website.py`, `8 pages, 15 files`, updated download page for `v2.0.1`)
- [x] Local release signing workflow (`.github/workflows/release.yml` runs non-secret tag verification; signing keys stay strictly local)

## Production Release Gates (Completed for `v2.0.1`)

- [x] Rotate keystore/key passwords safely locally while preserving the signing certificate (`02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`).
- [x] Merge verified source to `main` (`b0b6049674e0ff280731551c8803b503798e66fa`), push to GitHub and GitLab, and verify CI passes.
- [x] Push `v2.0.1` release tag (preserving historical `v1.0.0` and `v2.0.0` tags) and publish GitHub Release `5G Guard v2.0.1` with `5g-guard.apk`, `5g-guard.aab`, and `SHA256SUMS.txt`.
- [x] Deploy updated website (`website/download/index.html`) and verify public downloads and checksums (`ee571384fdcc9fb8886d83fdb560f22a1a93bb38b4d92f9347336de9455cc59a`).
