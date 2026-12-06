# 5G Guard native Android delivery

The initial native build uses Java 17, Android platform views, and a foreground service independent of the activity. The app uses the approved ivory, graphite, and orange logo. Home shows the connection and monitoring controls. Activity shows local fallback and recovery events. Settings edits alerts and clears history.

Android 12 is the minimum for this build because it uses TelephonyCallback. The default compile and target SDK is Android 17 (API 37). Use `-PguardSdk=36` for a comparison build with API 36.

## Build on Windows

```powershell
$env:JAVA_HOME='C:/Program Files/Android/Android Studio/jbr'
$env:ANDROID_HOME="$env:LOCALAPPDATA/Android/sdk"
./gradlew.bat assembleDebug bundleRelease lintDebug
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
./gradlew.bat test --rerun-tasks assembleDebug assembleRelease bundleRelease lintDebug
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

## Automated Tag Releases (GitHub & GitLab)

Both `.github/workflows/release.yml` and `.gitlab-ci.yml` automate testing, linting, signing (`-PrequireReleaseSigning=true`), checksum generation (`SHA256SUMS.txt`), and release publishing whenever a `v*` tag is pushed.

Before tagging a new release, bump `versionCode` and `versionName` in `app/build.gradle` (and update `CHANGELOG.md`) on `main`, because the in-app updater requires both a higher `versionCode` and a newer semantic `versionName`.

Configure these four secrets once in **GitHub → Settings → Secrets and variables → Actions** and **GitLab → Settings → CI/CD → Variables**:
- `GUARD_KEYSTORE_BASE64`: Base64-encoded release `.jks` file (`[Convert]::ToBase64String([IO.File]::ReadAllBytes('path\to\your-release.jks'))`). In GitLab, mark this **Protected** (not Masked, because GitLab masking rejects base64 characters such as `+`, `/`, and `=`).
- `GUARD_KEYSTORE_PASSWORD`: Keystore password (**Protected** + **Masked** in GitLab)
- `GUARD_KEY_ALIAS`: Signing key alias (**Protected** + **Masked** in GitLab)
- `GUARD_KEY_PASSWORD`: Signing key password (**Protected** + **Masked** in GitLab)

In GitLab **Settings → Repository → Protected tags**, also protect `v*` so Protected CI/CD variables are available to tag pipelines.

## Verification

The 0.5.0 preflight completed with 17 passing unit tests, debug and unsigned release APKs, an unsigned AAB, and zero lint errors. A clean Android 15 install and later verification build opened successfully. Home, Activity, Settings, and About were scrolled at 200% font scale in portrait and landscape, with zero app crashes observed in the verification window. The accessibility probe confirmed Home headings, control labels, and initial TalkBack focus. A full spoken traversal still requires manual verification.

The About update makes Settings → About a single row below On-device history. On the Android 15 phone, the standalone page opened all three offline documents, and both Back paths restored the previous Settings position.

Version 0.3.0 adds Network mode, Data usage, data budgets, and offline About documents. The API 37 debug APK and unsigned release bundle built and lint passed. Four date-boundary checks covered daily reset, a short month with a day-31 reset, and year rollover. On the Android 15 phone, the in-place upgrade opened the SIM settings screen and Usage Access, and all three About documents opened. After Usage Access was enabled, Today and Billing cycle both loaded Android usage summaries. A temporary 500 MB budget was saved, displayed, and removed. The ongoing monitor was restarted. The data-limit shortcut reached Android’s chooser on this device. Hard cutoff behavior, automatic budget alert delivery, counter accuracy against Android Settings, and a real 5G fallback still need verification.

Version 0.2.0 built debug and unsigned release APKs and a release AAB. Lint and policy checks passed. On the Android 15 physical phone, an in-place upgrade opened successfully. The connection check returned three successful requests. Monitor start, pause and resume, Activity, Settings, and the cancel action in the clear-history dialog passed. Android confirmed the foreground service remained running. The tile was added and clicked on the Android 17 emulator, where the app was the resumed activity.

The real 5G-to-4G notification action journey, saved CSV contents, phone tile behavior, dual SIM, and battery measurements remain pending. Release artifacts need production signing.

The API 37 debug APK and unsigned release bundle built successfully. Android Lint passed with advisory warnings. The current Android Gradle plugin reports that API 37 exceeds its tested SDK range. The finished debug APK installed and opened on an Android 17 emulator. Standalone policy checks cover startup on 4G, sustained drop timing, duplicate suppression, brief recovery, and rearming after suppression.

After tapping Start monitoring, Android reported the service running in the foreground with its ongoing notification. The emulator's system UI interrupted automated input and hierarchy inspection, so the rest of the pause, resume, and navigation journey remains unverified.

## Validation still required for release

- Confirm radio transitions, data SIM switching, call suppression, notification delivery, and screen-off operation on physical 5G hardware.
- Verify battery overhead, process death, permission revocation, and OS interruption on representative phones.
- Implement and validate the remaining PRD items including coverage intervals and recovery from system interruption. Revisit usage estimates after the measurement study.
- Confirm accessibility, localization, platform policy, signing, and the final store identity.
