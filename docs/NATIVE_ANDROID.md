# 5G Guard native Android delivery

5G Guard uses Java 17, Android Views and a foreground monitoring service. The minimum Android version is 12 (API 31). The default compile and target SDK is API 37.

## Build on Windows

```powershell
$env:JAVA_HOME='C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/sdk"
./gradlew.bat assembleDebug lintDebug
```

The debug APK is under `app/build/outputs/apk/debug/`. The release bundle requires production signing before distribution. The foreground service declaration needs review before Play submission.

## Release Signing & Checksums

Keep keystores and passwords **outside Git** (`.gitignore` excludes `*.jks`, `*.keystore`, and `keystore.properties`). Supply signing credentials either via environment variables (`GUARD_KEYSTORE_PATH`, `GUARD_KEYSTORE_PASSWORD`, `GUARD_KEY_ALIAS`, `GUARD_KEY_PASSWORD`) or an untracked `keystore.properties` file in the repository root:

```properties
storeFile=C:/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Run the unsigned preflight without production credentials:

```powershell
$env:JAVA_HOME='C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/sdk"
./gradlew.bat clean test assembleDebug assembleRelease bundleRelease lintDebug lintRelease
```

Once signing credentials are configured, build and verify the exact distribution files in PowerShell:

```powershell
./gradlew.bat -PrequireReleaseSigning=true assembleRelease bundleRelease
if ($LASTEXITCODE -ne 0) { throw 'Signed release build failed' }
$apk = 'app/build/outputs/apk/release/app-release.apk'
$aab = 'app/build/outputs/bundle/release/app-release.aab'
$apksigner = Join-Path $env:ANDROID_HOME 'build-tools/36.0.0/apksigner.bat'
& $apksigner verify --verbose --print-certs $apk
if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed' }
& "$env:JAVA_HOME/bin/jarsigner.exe" -verify $aab
if ($LASTEXITCODE -ne 0) { throw 'AAB signature verification failed' }
Get-FileHash -LiteralPath $apk,$aab -Algorithm SHA256 | Format-List
```

Compare the APK certificate fingerprint to the approved distribution key and retain both hashes alongside the source commit and version. Test a clean install of the signed APK on a phone. When a previous build signed with the same key exists, also test an in-place upgrade and verify that local history and settings are retained. For GitHub distribution, publish the verified APK as `5g-guard.apk` and verify the SHA-256 of the downloaded file. The in-app updater uses the GitHub Releases API without credentials, so its release metadata and download must be publicly reachable. Play uses its own distribution and signing workflow.

## Release verification

Production signing stays local. GitHub checks that the tag matches the Android version name and runs tests, lint and unsigned builds. GitLab runs the verification job defined in [.gitlab-ci.yml](../.gitlab-ci.yml). Neither workflow needs a production signing key.

For a new release, update the Android version code and name, changelog and [release metadata](../release-metadata.json). Keep the APK, AAB and SHA256SUMS.txt together. GitHub Pages checks the published GitHub release assets and digests before deployment.

## Device testing

Use the isolated QA package for emulator instrumentation. Build both APKs from the same checkout.

```powershell
./gradlew.bat -PguardQa=true assembleDebug assembleDebugAndroidTest
```

Confirm the instrumentation target is `com.guard5g.qa`. Review individual results for skipped tests and failed assumptions.

Keep physical checks separate. Verify upgrades, radio transitions, dual SIM changes, call suppression, notification delivery, accessibility and screen-off monitoring on authorized devices.
