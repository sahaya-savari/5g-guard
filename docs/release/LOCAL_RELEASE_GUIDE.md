# 5G Guard - Secure Local Release Procedure

5G Guard keeps its production release signing keystore strictly local (`keystore.properties` is gitignored and never uploaded to GitHub).

## 1. Prerequisites

- Local PKCS12 keystore outside the repository (configured via `keystore.properties` or `GUARD_KEYSTORE_*` environment variables).
- Maintain a secure offline backup of the keystore before any password rotation (`keytool -storepasswd`).
- Never commit or print `keystore.properties`, `.p12`, `.jks`, or `.keystore` files.

## 2. Clean Build & Verification

Run from the clean target release commit on `main`:

```powershell
.\gradlew.bat clean test lintDebug -PrequireReleaseSigning=true assembleRelease bundleRelease
python tools/build_website.py
python tools/verify_and_package_source.py
```

Verify the signed artifacts:

- `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` (confirm `CN=5G Guard Release`, SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`)
- `jarsigner -verify app/build/outputs/bundle/release/app-release.aab`
- `aapt2 dump badging app/build/outputs/apk/release/app-release.apk` (confirm `com.guard5g`, target `versionCode` and `versionName`, single launcher)

## 3. Tag & Publish

1. Prepare `dist/5g-guard.apk`, `dist/5g-guard.aab`, and `dist/SHA256SUMS.txt`.
2. Push `main` and the new annotated tag `vX.Y.Z` to `origin` (GitHub) and `gitlab`.
   - `.github/workflows/release.yml` runs non-secret tag verification (`test`, `lintDebug`, `assembleDebug`, `assembleRelease`, `bundleRelease`) without conflicting with local signing.
3. Publish the GitHub Release titled `5G Guard vX.Y.Z` with `5g-guard.apk`, `5g-guard.aab`, and `SHA256SUMS.txt`.
4. Deploy the updated website (`website-pages.yml`) only after the release assets are live, then verify public downloads and checksums.
