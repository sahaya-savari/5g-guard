# 5G Guard

<img src="assets/launcher/app-icon-1024.png" width="88" height="88" alt="5G Guard app icon">

5G Guard is a native Android utility that alerts you when your phone reports a sustained switch from 5G to 4G. The official app is free and has no ads, payments, accounts, or tracking SDKs.

**Android 12+ · Java 17 · Android 17 build target · MIT**

## What you can do

| Screen | Tools |
| --- | --- |
| **Home** | See your reported connection, start or stop monitoring, pause alerts, check connection quality, or open Android’s network preferences. |
| **Activity** | Review connection incidents, observed time, and monitoring gaps. Export your history as CSV or use optional Usage Access to view Android’s data totals and set a mobile budget. |
| **Settings** | Adjust alert delays, set quiet hours, send a test notification, manage history, check for updates, and read privacy, terms, and license documents offline. |

Choose **I chose 4G** on a check-in to quiet that incident, or snooze alerts for up to four hours. The optional Quick Settings tile opens the monitoring controls.

## Install and update

Requires Android 12 or later. Check [GitHub Releases](https://github.com/sahaya-savari/5g-guard/releases) for a compatible signed APK, or build a debug APK locally. If a signed release is unavailable, use the build instructions below.

The direct APK build checks GitHub when you tap **Settings → Check for updates**. It verifies the APK’s published digest, package ID, version code, and signing certificate before opening Android’s installer. The installer asks for confirmation. See [release signing and verification](docs/NATIVE_ANDROID.md#release-signing--checksums) for the release asset format, signing, and upgrade checks.

## Privacy and Android limits

- Monitoring and history are stored on your device. The app makes diagnostic requests only when you run a connection check. That check sends up to three HTTPS HEAD requests to Google’s connectivity check endpoint, which sees normal connection metadata such as your IP address.
- Data usage summaries use optional Android Usage Access. Totals may be delayed or combine SIMs. Budget warnings are reminders, and Android controls any supported hard data limit.
- Radio labels reflect what Android reports. Network settings and background monitoring behavior vary by device and carrier.

## Build from source

Install JDK 17 or a compatible Android Studio JBR, Android SDK 37, and Build Tools 36.0.0. Open the project in Android Studio or run:

```sh
./gradlew test lintDebug assembleDebug
```

On Windows, use `gradlew.bat`. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`. [Native Android delivery](docs/NATIVE_ANDROID.md) covers Windows setup, signing, and checksums.

## Project structure

- [app/](app/) contains Android source, resources, and tests.
- [website/](website/) contains the static showcase and legal pages.
- [assets/](assets/) contains editable artwork and generated brand assets.
- [tools/](tools/) contains website build and artwork generation scripts.
- [docs/](docs/) contains the Android delivery guide and project plans.

## Contribute

Read [CONTRIBUTING.md](CONTRIBUTING.md), report a bug or device compatibility result through [GitHub Issues](https://github.com/sahaya-savari/5g-guard/issues), and check the [changelog](CHANGELOG.md) for release changes. Use the [security policy](SECURITY.md) for private vulnerability reports.

Maintained by [Sahaya Savari F](https://github.com/sahaya-savari). Project code is licensed under [MIT](LICENSE). Third-party components retain their own terms.
