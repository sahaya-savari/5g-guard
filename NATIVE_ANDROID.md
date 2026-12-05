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

## Verification

The API 37 debug APK and unsigned release bundle built successfully. Android Lint passed with advisory warnings. The current Android Gradle plugin reports that API 37 exceeds its tested SDK range. The finished debug APK installed and opened on an Android 17 emulator. Standalone policy checks cover startup on 4G, sustained drop timing, duplicate suppression, brief recovery, and rearming after suppression.

After tapping Start monitoring, Android reported the service running in the foreground with its ongoing notification. The emulator's system UI interrupted automated input and hierarchy inspection, so the rest of the pause, resume, and navigation journey remains unverified.

## Validation still required for release

- Confirm radio transitions, data SIM switching, call suppression, notification delivery, and screen-off operation on physical 5G hardware.
- Verify battery overhead, process death, permission revocation, and OS interruption on representative phones.
- Implement and validate the remaining PRD items including coverage intervals and recovery from system interruption. Revisit usage estimates after the measurement study.
- Confirm accessibility, localization, platform policy, signing, and the final store identity.
