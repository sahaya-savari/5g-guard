# 5G Guard

<img src="assets/launcher/app-icon-1024.png" width="80" height="80" alt="5G Guard app icon">

5G Guard is a native Android utility that alerts you when Android reports a sustained switch from 5G to 4G. It also gives you a local connection history and tools to check connectivity and monitor data usage.

**Android 12 or later · MIT licensed · No ads, payments, accounts, or analytics**

[Website](https://sahaya-savari.github.io/5g-guard/) · [Releases](https://github.com/sahaya-savari/5g-guard/releases) · [GitLab mirror](https://gitlab.com/sahaya-savari/5g-guard)

## Features

| Feature | What you can do |
| --- | --- |
| Connection alerts & profiles | Choose **Sensitive**, **Balanced**, **Minimal**, or **Custom** alert profiles, set fallback/recovery delays, schedule quiet hours, or snooze alerts. **Retry 5G** opens a manual recovery guide; **Stay on 4G** suppresses reminders for that incident. Opt-in **Outage alerts** (`30 s` offline), **Roaming reminder**, and **Weekly connection summary** are available in **Settings**. |
| Monitoring health & details | Centralized **Monitoring health** indicator flags missing permissions, disabled channels, battery restrictions, or stale callbacks with direct Android settings shortcuts. Expand **Network details** on Home for carrier/SIM, `5G SA`/`5G NSA`/`LTE` detail, device-reported `RSRP`/`RSRQ`/`SINR`, roaming, per-callback freshness, **Live signal**, and **Live traffic**. Pin the home-screen widget from **Settings**. |
| Stability analytics & incidents | Review **Overview**, **Usage**, **Incidents**, and **Speed tests** in **Activity**. Inspect observed 5G share, fallback frequency, longest stable 5G session, per-SIM observed radio history, monitoring gaps, expandable grouped incident timelines, and RFC 4180 CSV export. |
| Quick tools & speed test | Consolidated 4-category Home tools: **Connection check**, **Network mode**, **Data tools** (Streaming guide & Data calculator), and **Monitoring diagnostics**. User-initiated LibreSpeed-compatible HTTPS **Speed test** supports Data saver (20 MB), Balanced (100 MB), and Full test (300 MB) payload caps with a user-configured HTTPS server. |
| App-wise usage & budgets | Enable Android Usage Access to inspect overall and UID-level mobile/Wi-Fi usage with search, sorting, foreground/background breakdown (where supported), CSV export, and overall or per-app daily/monthly 80%/100% warning budgets. |
| Backup, retention & languages | Local versioned backup & restore (Merge or Replace), configurable history retention (7 / 30 / 90 days / Unlimited), privacy-safe diagnostic report preview, Light/Dark/System themes + optional Dynamic Color, and English, Tamil, and Hindi localization. |

Available readings and network modes depend on your phone, carrier, and Android version. Usage totals may be delayed or combine SIMs.

The current source targets **v2.0.0 (`versionCode 11`)** on `main`. See the [signed v2.0.0 release](https://github.com/sahaya-savari/5g-guard/releases/tag/v2.0.0) (and [GitLab releases](https://gitlab.com/sahaya-savari/5g-guard/-/releases)) for the signed APK, AAB, and SHA-256 checksums.

## Installation

The signed [5G Guard v2.0.0 release](https://github.com/sahaya-savari/5g-guard/releases/tag/v2.0.0) includes the Android APK, app bundle, and SHA-256 checksums. You can also build a debug APK with the steps below.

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

Monitoring history, alert preferences, app usage summaries, and budgets stay on your device. The optional connection check contacts Google's connectivity endpoint; update checks contact GitHub only when requested; speed tests contact only the HTTPS server URL you configure when you start a test. These services receive your IP address and ordinary request metadata and may handle it under their own policies. Passive monitoring makes no app-originated internet requests. [Privacy Policy](https://sahaya-savari.github.io/5g-guard/privacy/)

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
