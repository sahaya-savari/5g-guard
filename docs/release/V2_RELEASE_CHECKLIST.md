# 5G Guard v2.0.1 - Release & Physical-Device Verification Checklist

## Pre-Release Gates (Completed on `v2.0.1`, `versionCode 12`)

- [x] Unit & regression tests pass (`.\gradlew.bat test` - **64 tests across 25 classes**, 0 failures, 0 errors, 0 skipped)
- [x] Emulator instrumentation tests pass on `Medium_Phone_API_37.0` (`MainActivityInstrumentationTest` **4/4**)
- [x] Android Lint passes with **0 errors, 0 warnings** (`.\gradlew.bat lintDebug`)
- [x] Signed release APK & AAB build (`.\gradlew.bat -PrequireReleaseSigning=true assembleRelease bundleRelease`)
  - `app-release.apk`: `2,881,674` bytes, SHA-256 `6E049842B4AD53365949916C9A50B11D8194FE632D6E13E1E653A320DD8AABF1`
  - `app-release.aab`: `1,136,756` bytes, SHA-256 `71F289B3FC1EB59F80DD0A6DB3D3E7ADCA60E1EC789585FFB69260A368E54336`
- [x] Sanitized source export gate (`python tools/verify_and_package_source.py`, 164 files, verified zero `keystore.properties` / secrets)
- [x] Website static build (`python tools/build_website.py`, `8 pages, 15 files`, updated download page for `v2.0.1`, local only)
- [x] In-place release candidate install on `CPH2569` (`com.guard5g`, `versionCode 12`, `versionName 2.0.1`, matching `base.apk` SHA-256, zero QA packages)
- [ ] Configure the 4 GitHub release signing secrets (`GUARD_KEYSTORE_BASE64`, `GUARD_KEYSTORE_PASSWORD`, `GUARD_KEY_ALIAS`, `GUARD_KEY_PASSWORD`) in repository settings (`0` currently configured)

## Production Release Gates (Only After Explicit User Approval)

- [ ] Rotate keystore/key passwords if desired and configure the 4 GitHub Actions secrets.
- [ ] Merge/sync verified `polish/v2.0.0-ux` to `main`, push to GitHub and GitLab, and verify CI passes.
- [ ] Push `v2.0.1` release tag (preserving historical `v1.0.0` and `v2.0.0` tags) and verify GitHub Release + GitLab Release artifacts (`5g-guard.apk`, `5g-guard.aab`, `SHA256SUMS.txt`).
- [ ] Deploy updated website (`website/download/index.html`) and verify public downloads and in-app updater compatibility.
