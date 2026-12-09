# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet, what release work remains open, and what belongs to future releases after **v1.2.0 (`versionCode 10`)**.

---

## 1. Unverified Field Scenarios (Requires Real Carrier / User Action)

| Area | What is not verified yet | Why / how to verify |
| --- | --- | --- |
| **Natural 5G ↔ 4G fallback & recovery** | Live notification actions (`Retry 5G` / `Stay on 4G`), reminder intervals, and stable return to 5G | Switch preferred mode `5G/4G/3G -> 4G/3G` via **Home -> Network mode**, wait 5 s for the alert, test `Stay on 4G` or `Retry 5G`, then restore `5G/4G/3G` and wait 10 s. |
| **Usage Access totals & 80%/100% budgets** | Live daily/monthly Android-reported charts and threshold alerts on physical phone | Android 15 blocks `adb appops set`; grant **Usage Access** manually under **Activity -> Usage -> Enable Usage Access**. |
| **Voice call suppression** | Suppressing alerts during an active phone call and resuming after the call | Place or receive a real voice call while monitoring is active on 5G/4G. |
| **Dual-SIM active data slot switch** | Switching active data SIM mid-session (`sim_change` event and fresh baseline) | Tested device (`CPH2569`) has 1 active SIM (`SIM 2` empty); needs a second active SIM. |
| **Roaming reminder** | Live `roaming_alert` notification when active data SIM enters carrier roaming | Tested in `PolicyTest`; live delivery requires an active roaming network. |
| **Overnight Doze & battery impact** | Multi-hour screen-off monitoring reliability and battery comparison | Compare **Settings -> Battery** after a full night with monitoring **ON** vs a comparable night **OFF**. |
| **Home-screen widget launcher placement** | Live widget state updates (`5G reported`, `4G`, `Paused`, `Stopped`, `Stale`) on home screen | Launcher pin dialog verified on `CPH2569`; tap **Add** in **Settings -> Monitoring -> Add home-screen widget** to place and test quick actions. |
| **Live `AppUpdates` in-app APK upgrade** | End-to-end download + checksum + cert verification from a public GitHub Release | Requires a newer signed release tag published after `v1.2.0`. |

---

## 2. Platform & Infrastructure Limitations (By Design)

- **Automatic preferred-mode `Retry 5G` (`5G/4G/3G -> 4G/3G -> 5G/4G/3G`):** Android restricts programmatic preferred-network writes to system/carrier apps holding `MODIFY_PHONE_STATE`. `5G Guard` keeps **Retry 5G** as an honestly labeled manual recovery guide instead of faking automation.
- **Speed test:** Stays `Unavailable - no reviewed server`. No public or third-party speed-test server is contacted until a private, zero-telemetry, byte-capped HTTPS endpoint is approved and hosted.
- **Per-SIM / 4G-vs-5G exact billing split:** Android's `NetworkStatsManager` reports combined or delayed totals depending on OEM/Android version; `5G Guard` never claims carrier-billing accuracy.
- **iOS companion app:** Deferred; this repository is native Android Java (`minSdk 31`, `targetSdk 37`).

---

## 3. Pending Release Work

- Confirm GitHub Actions CI passes on latest `main`.
- Update `Unreleased` in [CHANGELOG.md](CHANGELOG.md), update release links in [README.md](README.md) and [website/download/index.html](website/download/index.html), and publish a signed `v1.2.0` release on GitHub Releases (and mirror on GitLab Releases).
- Complete Play Store listing / Foreground Service (`specialUse`) declaration if publishing on Google Play.

---

## 4. Future Scope (Post-v1.2.0)

- **Expandable Multi-Event Incident Cards:** Group full incident timelines (`Switched to 4G` -> user action -> `Recovered to 5G` with total fallback duration) into collapsible Activity rows.
- **Bounded Throughput / Speed Check:** Add a cancellable, strict-byte-cap throughput check once a reviewed private server is deployed.
- **iOS Companion App:** Swift/SwiftUI companion within iOS cellular/background limits when macOS/Xcode and iOS hardware are available.
- **Per-SIM Radio History Breakdown:** Separate observed 5G/4G timelines per SIM slot for Dual-SIM users.
