# 5G Guard

<img src="assets/launcher/app-icon-1024.png" width="80" height="80" alt="5G Guard app icon">

5G Guard is a native Android utility that alerts you when Android reports a sustained switch from 5G to 4G. It also gives you a local connection history and tools to check connectivity and monitor data usage.

**Android 12 or later ? MIT licensed ? No ads, payments, accounts, or analytics**

[Website](https://sahaya-savari.github.io/5g-guard/) ? [Releases](https://github.com/sahaya-savari/5g-guard/releases) ? [GitLab mirror](https://gitlab.com/sahaya-savari/5g-guard)

## Features

| Feature | What you can do |
| --- | --- |
| Connection alerts | Set drop and recovery delays, schedule quiet hours, or snooze alerts for up to four hours. Choose **I chose 4G** to quiet an intentional switch. |
| Activity and CSV export | Review incidents, time observed on 5G, 4G, and Wi-Fi, and gaps in monitoring. Export activity using Android's file picker. |
| Connection tools | Run a cancellable connectivity check, open Android's network settings, or access monitoring controls from the optional Quick Settings tile. |
| Data usage and budgets | Enable Android Usage Access to view reported totals and set a mobile data budget with reminders. Android controls any supported hard data limit. |
| Settings and information | Send a test notification, manage history, check for updates, and read the Privacy Policy, Terms and Conditions, and MIT License offline. |

Available readings and network modes depend on your phone, carrier, and Android version. Usage totals may be delayed or combine SIMs.

## Installation

The signed [5G Guard v1.0.0 release](https://github.com/sahaya-savari/5g-guard/releases/tag/v1.0.0) includes the Android APK, app bundle, and SHA-256 checksums. Downloads require access to the GitHub repository. You can also build a debug APK with the steps below.

On supported direct APK builds, **Settings > Check for updates** checks GitHub Releases. Automatic checks require publicly reachable release metadata and assets. The app verifies the downloaded APK's SHA-256 digest, package ID, version code, and signing certificate before opening Android's installer for confirmation. [Release signing and verification](docs/NATIVE_ANDROID.md#release-signing--checksums)

## Build from source

Use JDK 17 or a compatible Android Studio JBR, Android SDK 37, and Build Tools 36.0.0. From the repository root, run the command for your platform.

Linux and macOS

```sh
./gradlew test lintDebug assembleDebug
```

Windows PowerShell

```powershell
.\gradlew.bat test lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. See the [Android build and release guide](docs/NATIVE_ANDROID.md) for SDK setup and signed builds.

## Privacy

Monitoring history, alert preferences, and budgets stay on your device. The optional connection check sends up to three HTTPS HEAD requests to Google's connectivity check endpoint. Update checks contact GitHub when requested. Those services receive ordinary connection metadata, such as your IP address. [Privacy Policy](https://sahaya-savari.github.io/5g-guard/privacy/)

## Project structure

| Path | Contents |
| --- | --- |
| [`app/`](app/) | Native Android Java code, resources, and unit tests |
| [`website/`](website/) | Static showcase, download guide, and legal pages |
| [`docs/`](docs/) | Android delivery guide and project plans |
| [`assets/`](assets/) | Artwork masters and exported brand assets |
| [`tools/`](tools/) | Website build and artwork generation scripts |

## Contributing and license

See the [contribution guide](CONTRIBUTING.md), [project plans](docs/planning/), and [changelog](CHANGELOG.md). Report bugs and device compatibility through [GitHub Issues](https://github.com/sahaya-savari/5g-guard/issues). Use the [security policy](SECURITY.md) to report vulnerabilities privately.

Maintained by [Sahaya Savari F](https://github.com/sahaya-savari). Project code is available under the [MIT License](LICENSE). Third-party components retain their own terms.
