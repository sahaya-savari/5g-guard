# 5G Guard

<img src="assets/launcher/app-icon-1024.png" width="80" height="80" alt="5G Guard app icon">

5G Guard is a native Android utility that alerts you when Android reports a sustained switch from 5G to 4G. It also gives you a local connection history and tools to check connectivity and monitor data usage.

**Android 12 or later · MIT licensed · No ads, payments, accounts, or analytics**

[Website](https://sahaya-savari.github.io/5g-guard/) · [Releases](https://github.com/sahaya-savari/5g-guard/releases) · [GitLab mirror](https://gitlab.com/sahaya-savari/5g-guard)

## Features

| Feature | What you can do |
| --- | --- |
| Connection alerts | Set fallback and recovery delays, schedule quiet hours, or snooze alerts. **Retry 5G** opens an honestly labeled manual recovery guide; **Stay on 4G** suppresses reminders for that incident. Opt-in **Outage alerts** (`30 s` offline) and **Roaming reminder** are available in **Settings**. |
| Network details & widget | Expand **Network details** on Home for carrier/SIM, `5G SA`/`5G NSA`/`LTE` detail, device-reported `RSRP`/`RSRQ`/`SINR`, roaming, and freshness. Pin the warm-themed home-screen widget from **Settings → Monitoring → Add home-screen widget**. |
| Activity and CSV export | Review **Overview** / **Usage** segmented views, observed connection time, separate monitoring gaps with explicit gap reasons, incident outcomes, filtered history, and RFC 4180 CSV export via Android's file picker. |
| Connection tools | Use the 10-tile Home grid: **Live traffic**, foreground-only **Live signal**, cancellable **Connection check**, **Network mode**, **Monitoring diagnostics**, **Streaming guide**, **Data calculator**, **Data usage and budgets**, **Export activity**, and **Speed test** (honestly marked unavailable). |
| Data usage and budgets | Enable Android Usage Access to view Android-reported totals and set independent daily/monthly warning budgets. Android controls any supported hard data limit. |
| Settings and information | Six categorized settings pages with unique icons, test notification, reboot/update gap recovery (`BootReceiver`), manual GitHub Releases update check, and offline Privacy Policy, Terms, and MIT License. |

Available readings and network modes depend on your phone, carrier, and Android version. Usage totals may be delayed or combine SIMs.

The current source targets **v1.2.0 (`versionCode 10`)** on the `main` branch. Speed test remains unavailable until an audited engine and private endpoint pass the privacy, hosting-retention, cancellation, and data-cap gates. The published stable release remains v1.0.0 until v1.2.0 is released.

## Installation

The signed [5G Guard v1.0.0 release](https://github.com/sahaya-savari/5g-guard/releases/tag/v1.0.0) includes the Android APK, app bundle, and SHA-256 checksums. You can also build a debug APK with the steps below.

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

Monitoring history, alert preferences, and budgets stay on your device. The optional connection check contacts Google's connectivity endpoint; update checks contact GitHub only when requested. These services receive your IP address and ordinary request metadata and may handle it under their own policies. The app sends no local history, usage, budget, SIM, or test-result data. Passive monitoring makes no app-originated internet requests. Speed test is unavailable and contacts no server. [Privacy Policy](https://sahaya-savari.github.io/5g-guard/privacy/)

## Project structure

| Path | Contents |
| --- | --- |
| [`app/`](app/) | Native Android Java code, resources, and unit tests |
| [`website/`](website/) | Static showcase, download guide, and legal pages |
| [`docs/`](docs/) | Android delivery guide and project plans |
| [`assets/`](assets/) | Artwork masters and exported brand assets |
| [`tools/`](tools/) | Website build and artwork generation scripts |

## Contributing and license

See the [contribution guide](CONTRIBUTING.md), [project plans](docs/planning/), [unverified scenarios and future scope](NOT_VERIFIED.md), and [changelog](CHANGELOG.md). Report bugs and device compatibility through [GitHub Issues](https://github.com/sahaya-savari/5g-guard/issues). Use the [security policy](SECURITY.md) to report vulnerabilities privately.

Maintained by [Sahaya Savari F](https://github.com/sahaya-savari). Project code is available under the [MIT License](LICENSE). Third-party components retain their own terms.
