# 5G Guard - F-Droid Distribution Readiness Assessment

This document assesses 5G Guard (`v1.0.1`, `versionCode 14`) for future inclusion in [F-Droid](https://f-droid.org/) without creating unnecessary distribution variants or altering direct-distribution signing.

## 1. Source Buildability & Dependencies

- **100% FOSS toolchain and dependencies:** Built from source with OpenJDK 17 (`compileSdk 37`, `minSdk 31`, Android Gradle Plugin `9.1.1`) using only standard Android platform APIs and zero proprietary Google Play Services, Firebase, ad SDKs, or analytics SDKs.
- **Test dependencies:** Only `junit:junit:4.13.2`, `org.xerial:sqlite-jdbc:3.49.1.0`, and `androidx.test:*` (not packaged into release APKs).
- **License:** Original source is MIT-licensed ([LICENSE](../../LICENSE)) with clear privacy disclosures and zero binary blobs beyond standard drawable PNG icons/guides.

## 2. Reproducible Builds & Signing Considerations

- **Direct distribution vs F-Droid signing:** 5G Guard currently publishes direct releases signed with the maintainer's local key (`CN=5G Guard Release`). Official F-Droid builds normally re-sign with F-Droid's keys unless `AllowedSigningKeys` / Reproducible Builds are configured cleanly.
- **Build configuration hygiene:** Release builds require `GUARD_KEYSTORE_*` or local `keystore.properties` only when `-PrequireReleaseSigning=true` is passed, allowing unsigned source verification builds cleanly in CI and F-Droid build environments.

## 3. Updater & Anti-Feature Review

- **Self-updater (`AppUpdates` / `REQUEST_INSTALL_PACKAGES`):** `AppUpdates` is strictly manual (**Settings > Check for updates**), performs no background update checks, and displays checksum/certificate mismatch errors honestly. For F-Droid packaging, F-Droid prefers updates to flow through F-Droid rather than `REQUEST_INSTALL_PACKAGES` self-updaters (or flagging self-update metadata appropriately, or optionally gating self-update UI behind a future buildConfig flag if ever submitted).
- **Connectivity check & LibreSpeed:** External requests occur solely on explicit user action (Connection check -> `connectivitycheck.gstatic.com`; Speed test -> user-chosen HTTPS server or optional LibreSpeed server list), with no background tracking or ads.

## 4. Recommended Next Steps (Deferred Until Separate Submission Approval)

1. Verify repeatable/reproducible APK output with fixed build timestamps or publish F-Droid metadata recipe (`com.guard5g.yml`) in a separate approved task.
2. Decide whether a dedicated FOSS flavor omitting `REQUEST_INSTALL_PACKAGES` is desired for F-Droid, keeping the direct APK intact for manual GitHub Releases.
3. Add Fastlane metadata (`fastlane/metadata/android/en-US/`) if F-Droid store listing synchronization is requested later.
