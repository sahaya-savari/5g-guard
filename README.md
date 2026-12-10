<div align="center">

<img src="assets/launcher/app-icon-1024.png" width="88" height="88" alt="5G Guard app icon">

# 5G Guard

**Privacy-focused Android network monitor with 5G/4G fallback alerts, stability analytics, app-wise data usage, and local history.**

[![Latest Release](https://img.shields.io/github/v/release/sahaya-savari/5g-guard?label=release)](https://github.com/sahaya-savari/5g-guard/releases/latest)
[![Android CI](https://github.com/sahaya-savari/5g-guard/actions/workflows/android.yml/badge.svg)](https://github.com/sahaya-savari/5g-guard/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Minimum Android](https://img.shields.io/badge/Android-12%2B%20(API%2031)-3ddc84.svg)](https://github.com/sahaya-savari/5g-guard/releases/tag/v2.0.1)

[Website](https://sahaya-savari.github.io/5g-guard/) · [Download v2.0.1](https://github.com/sahaya-savari/5g-guard/releases/tag/v2.0.1) · [GitHub](https://github.com/sahaya-savari/5g-guard) · [GitLab Mirror](https://gitlab.com/sahaya-savari/5g-guard)

</div>

---

## Overview

5G Guard is a free, open-source native Android utility built for people who want clear visibility into when Android reports a sustained switch from 5G to 4G, how stable their cellular connection is over time, and which apps consume mobile data and Wi-Fi.

- **Why sustained fallback monitoring matters:** Brief radio handovers are normal on mobile networks. 5G Guard applies a configurable delay before alerting so you get a useful heads-up on sustained 5G-to-4G drops without noisy false alarms.
- **Android-reported boundaries:** Radio labels (`5G SA`, `5G NSA`, `LTE`), signal readings (`RSRP`, `RSRQ`, `SINR`), and usage totals reflect what Android's standard telephony and network APIs expose on your device and carrier.
- **Privacy-first and local-first:** Monitoring observations, incident history, budgets, and speed-test records stay on your device in private storage. There are no ads, accounts, subscriptions, or analytics SDKs.

## Download

Current published stable release: **[5G Guard v2.0.1 (`versionCode 12`)](https://github.com/sahaya-savari/5g-guard/releases/tag/v2.0.1)** (published 10 December 2026).

| Artifact | Purpose | Link | SHA-256 |
| --- | --- | --- | --- |
| **Signed APK (`5g-guard.apk`)** | Direct installation and in-place updates on Android 12+ (`2,881,670` bytes) | [Download APK](https://github.com/sahaya-savari/5g-guard/releases/download/v2.0.1/5g-guard.apk) | `ee571384fdcc9fb8886d83fdb560f22a1a93bb38b4d92f9347336de9455cc59a` |
| **Signed AAB (`5g-guard.aab`)** | Store distribution bundle format (`1,136,762` bytes) | [Download AAB](https://github.com/sahaya-savari/5g-guard/releases/download/v2.0.1/5g-guard.aab) | `702a077371f7c8edfcd579c95802427bef7cdd0ad78da734446f48fffbcc7534` |
| **Checksums (`SHA256SUMS.txt`)** | Verify artifact integrity before installing | [View Checksums](https://github.com/sahaya-savari/5g-guard/releases/download/v2.0.1/SHA256SUMS.txt) | Signing cert (`CN=5G Guard Release`): `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae` |

- **Official Website & Install Guide:** [sahaya-savari.github.io/5g-guard/download/](https://sahaya-savari.github.io/5g-guard/download/)
- **GitLab Source Mirror:** [gitlab.com/sahaya-savari/5g-guard](https://gitlab.com/sahaya-savari/5g-guard)

On direct APK builds, **Settings > About and updates > Check for updates** checks GitHub Releases on demand and verifies the downloaded APK's SHA-256 digest, package ID (`com.guard5g`), `versionCode`, and signing certificate before opening Android's installer.

## Screenshots

| Home Monitoring (Controlled QA Fixture) | Activity Overview (`CPH2569` Production) | App-Wise Usage (`CPH2569` Production) |
| :---: | :---: | :---: |
| <img src="website/assets/screenshots/home-monitoring.webp" width="220" alt="5G Guard Home screen showing monitoring active status, today's summary, and shortcuts"> | <img src="website/assets/screenshots/activity-overview.webp" width="220" alt="5G Guard Activity Overview showing observed 5G share, connection distribution, and fallback analytics"> | <img src="website/assets/screenshots/app-data-usage.webp" width="220" alt="5G Guard App-wise data usage screen showing ranked mobile and Wi-Fi consumption"> |

| Incident History (Controlled QA Fixture) | Speed Test History (`CPH2569` Production) | Settings (`CPH2569` Production) |
| :---: | :---: | :---: |
| <img src="website/assets/screenshots/incident-history.webp" width="220" alt="5G Guard dark theme Incident history timeline showing fallback and recovery events"> | <img src="website/assets/screenshots/speed-test.webp" width="220" alt="5G Guard Speed test screen showing payload modes and local speed history"> | <img src="website/assets/screenshots/settings-dark.webp" width="220" alt="5G Guard Settings screen organized by alerts, monitoring, data, appearance, backup, and about"> |

*Note: Showcase screenshots were captured on the `v2.0.0` (`versionCode 11`) UI/UX verification build (there are no UI changes in `v2.0.1`). Production captures on a OnePlus CPH2569 have sensitive identifiers removed; Home and Incident screens marked as Controlled QA Fixtures use synthetic `com.guard5g.qa` data to demonstrate populated states.*

## Features

- **Network monitoring:** Foreground monitoring of Android-reported `5G SA`, `5G NSA`, `LTE`, and offline transitions with centralized 12-state monitoring health diagnostics, expanded `Network details`, and foreground `RSRP`/`RSRQ`/`SINR` signal and live byte-counter dialogs.
- **Alerts and profiles:** **Sensitive**, **Balanced**, **Minimal**, and **Custom** alert profiles, configurable fallback/recovery delays, quiet hours, snooze, call-state suppression, and opt-in `30 s` outage, roaming, and weekly summary alerts. Notification actions include **Stay on 4G** and **Retry 5G** (manual recovery guide).
- **Stability analytics:** Observed 5G share, connection distribution charts, fallback frequency/duration, longest stable 5G session, per-SIM observed radio breakdowns, monitoring coverage and gap reasons, and fallback heatmaps.
- **Incident history:** Expandable grouped fallback and recovery timelines with date and SIM filtering plus RFC 4180 CSV export.
- **Data usage:** Optional Android Usage Access for combined, mobile, and Wi-Fi usage rankings, search, sorting, foreground/background breakdowns (where supported), custom date ranges, and CSV export.
- **Budgets:** Daily and billing-cycle mobile data budgets plus per-app mobile data budgets with 80% warning and 100% exceeded reminders.
- **Network tools:** One-tap **Connection check**, **Network mode** shortcut with an honest manual **Safe 5G Only** instructional guide, **Streaming guide**, **Data calculator**, and **Monitoring diagnostics**.
- **Speed tests:** On-demand LibreSpeed-compatible HTTPS speed testing with **Data saver** (20 MB), **Balanced** (100 MB), and **Full test** (300 MB) payload caps, optional official LibreSpeed directory discovery or custom HTTPS server URL, and local test history.
- **Backup and restore:** Versioned schema v2 backup format (`5GGUARD-BACKUP-V1` Base64-escaped records, 8 MiB limit) supporting Merge or Replace restore with pre-commit validation, best-effort file-backed rollback recovery, configurable retention (`7`, `30`, `90` days, or `Unlimited`), and privacy-safe diagnostic report previews.
- **Widgets and Quick Settings:** Pin-ready home-screen widget and Quick Settings tile for glanceable status and toggling monitoring.
- **Privacy:** Zero ads, zero tracking SDKs, zero mandatory accounts, no VPN service, no root access, and no continuous location tracking.
- **Themes and languages:** Light, Dark, and System themes with optional Android 12+ Dynamic Color, 200% font-scale responsiveness, landscape support, and English, Tamil (`ta`), and Hindi (`hi`) localization (core UI and safety warnings translated; some technical/diagnostic labels remain English).

## Technical Architecture

- **Native Android Java 17:** Built without external UI or telemetry bloat (`minSdk 31`, `compileSdk 37`, `targetSdk 37`).
- **Foreground monitoring service:** `GuardService` runs with `FOREGROUND_SERVICE_SPECIAL_USE`, listening to Android telephony (`TelephonyCallback`) and connectivity (`ConnectivityManager.NetworkCallback`) events while enforcing `Policy` state transitions.
- **Local storage:** SQLite (`History.java`, schema v9) stores observations, grouped incidents, monitoring gaps, SIM labels, and speed-test history with automatic corruption recovery and `BackupManager` restore locking.
- **Usage & budgets:** `AppUsageRepository` queries Android's `NetworkStatsManager` per transport and UID, paired with `AppBudgetStore` for overflow-safe budget thresholds.
- **User-initiated HTTPS tools:** Connection checks (`connectivitycheck.gstatic.com`), GitHub release checks (`AppUpdates`), and LibreSpeed HTTPS tests (`LibreSpeedHttpEngine`) execute only when explicitly triggered by the user.

See [docs/architecture/V2_ARCHITECTURE.md](docs/architecture/V2_ARCHITECTURE.md) for the full module map.

## Limitations

- **Cannot automatically force 5G:** Android restricts programmatic preferred-network writes (`MODIFY_PHONE_STATE`) to system and carrier apps. **Retry 5G** and **Network mode** provide honest manual steps and system settings shortcuts.
- **Cannot boost physical signal strength or bypass carrier limits:** Radio performance depends on tower coverage, modem hardware, and carrier provisioning.
- **Usage and billing differences:** Android `NetworkStatsManager` totals may be delayed, aggregate shared UIDs, and do not provide an exact carrier-billed 4G-vs-5G split.
- **Device-dependent readings:** Availability of `RSRP`, `RSRQ`, `SINR`, and foreground/background usage splits varies by manufacturer and Android build.
- **Field-only scenarios:** Multi-hour overnight Doze battery comparisons, dual-SIM active slot switching, live carrier roaming, voice-call suppression, physical home-screen widget placement, and native Tamil/Hindi linguistic & TalkBack sweeps are tracked in [NOT_VERIFIED.md](NOT_VERIFIED.md).

## Privacy

Monitoring observations, incident history, usage summaries, budgets, and speed-test results remain on your device. Passive monitoring makes **no** app-originated internet requests.

External requests occur only when you trigger them:
- **Run connection check:** Up to three HTTPS `HEAD` requests to `connectivitycheck.gstatic.com`.
- **Check for updates / Download update:** Requests to GitHub Releases API and GitHub release assets.
- **Speed test:** Optional server list lookup from the official LibreSpeed directory (`librespeed.org/backend-servers/servers.php`) and HTTPS test traffic to the server you select or configure.

These external services receive your public IP address and ordinary HTTP request metadata under their own policies. See the [Website Privacy Policy](https://sahaya-savari.github.io/5g-guard/privacy/) and [Network Privacy Audit](docs/security/NETWORK_PRIVACY_AUDIT.md).

## Developer Information

### Build Requirements

- **JDK 17** (or Android Studio JBR)
- **Android SDK 37** (`platforms;android-37.0`) and **Build Tools 36.0.0**
- **Python 3** (for website validation and source-export hygiene scripts)

### Build & Test Commands

**Linux / macOS:**

```sh
./gradlew test lintDebug assembleDebug
```

**Windows PowerShell:**

```powershell
.\gradlew.bat test lintDebug assembleDebug
```

**Website static validation:**

```sh
python tools/build_website.py
```

See [docs/NATIVE_ANDROID.md](docs/NATIVE_ANDROID.md) for SDK environment variables and [docs/release/LOCAL_RELEASE_GUIDE.md](docs/release/LOCAL_RELEASE_GUIDE.md) for the signed local release workflow.

### Repository Structure

| Path | Contents |
| --- | --- |
| [`app/`](app/) | Native Android Java 17 source, resources, unit tests, and instrumentation tests |
| [`website/`](website/) | Static showcase, download guide, FAQ, and legal pages hosted on GitHub Pages |
| [`docs/`](docs/) | Architecture, security audits, release checklists, and verification evidence |
| [`tools/`](tools/) | Website validator, asset generator, and source-export security gate |
| [`assets/`](assets/) | Source icon artwork and brand assets |
| [`release-metadata.json`](release-metadata.json) | Single source of truth for published `v2.0.1` release metadata and checksums |

### Contributing, Security & License

- **Contribute:** Read [CONTRIBUTING.md](CONTRIBUTING.md) and use the [GitHub Issue Templates](https://github.com/sahaya-savari/5g-guard/issues/new/choose).
- **Security:** Report vulnerabilities privately following [SECURITY.md](SECURITY.md).
- **Maintainer:** [Sahaya Savari F](https://github.com/sahaya-savari)
- **License:** Original project code is licensed under the [MIT License](LICENSE). Third-party libraries retain their respective licenses.
