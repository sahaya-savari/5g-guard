# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet, what release work remains open, and what belongs to future scope after **v2.0.0 (`versionCode 11`)**.

---

## 1. Unverified Field Scenarios (Requires Real Physical Hardware / Carrier / User Action)

| Area | What is not verified yet | Why / how to verify |
| --- | --- | --- |
| **Natural 5G <-> 4G fallback & recovery** | Live notification actions (`Retry 5G` / `Stay on 4G`), reminder intervals, deferred quiet-hours alerts, and stable return to 5G | Switch preferred mode `5G/4G/3G -> 4G/3G` via **Home -> Quick tools -> Network mode**, wait 5 s for alert, test `Stay on 4G` or `Retry 5G`, then restore `5G/4G/3G`. |
| **App-wise & overall Usage Access totals + budgets** | Live daily/monthly Android-reported app-wise & overall charts and 80%/100% threshold alerts on physical phone | Grant **Usage Access** manually under **Activity -> Usage -> Enable Usage Access**; verify mobile/Wi-Fi filters, search, sort, and per-app budget alerts. |
| **Live Speed Test (LibreSpeed-compatible HTTPS)** | End-to-end download/upload/latency/jitter, payload cap enforcement, and cancellation on real 5G/4G/Wi-Fi | Configure an authorized HTTPS LibreSpeed server in **Connection check -> Speed test**, run Data saver (20 MB) and test cancellation mid-download/upload. |
| **Voice call suppression** | Suppressing alerts during an active phone call and resuming after the call | Place or receive a real voice call while monitoring is active on 5G/4G. |
| **Dual-SIM active data slot switch & per-SIM history** | Switching active data SIM mid-session (`sim_change` event, fresh baseline, and Activity SIM filter) | Tested device (`CPH2569`) previously had 1 active SIM (`SIM 2` empty); requires a second active SIM. |
| **Roaming reminder** | Live `roaming_alert` notification when active data SIM enters carrier roaming | Tested in `PolicyTest`; live delivery requires an active roaming network. |
| **Overnight Doze & battery impact** | Multi-hour screen-off monitoring reliability and battery comparison | Compare **Settings -> Battery** after a full night with monitoring **ON** vs a comparable night **OFF**. |
| **Home-screen widget & Quick Settings tile** | Live widget state updates (`5G reported`, `4G`, `Paused`, `Stopped`, `Stale`) and QS tile toggle on physical launcher | Pin widget from **Settings -> Monitoring and permissions -> Add home-screen widget** and verify quick actions. |
| **Backup/Restore & CSV exports (SAF)** | End-to-end Storage Access Framework file creation/import on physical phone | Export backup (`5g-guard-backup.txt`), clear/modify state, and verify Preview + Merge/Replace restore. |
| **Tamil & Hindi localization + TalkBack** | Native linguistic review of Tamil/Hindi strings and full spoken TalkBack traversal | Requires native Tamil/Hindi speakers and manual TalkBack swipe-through on physical phone. |
| **Live `AppUpdates` in-app APK upgrade** | End-to-end download + checksum + cert verification from a public GitHub Release | Requires a newer signed release tag published after `v2.0.0`. |

---

## 2. Platform & Infrastructure Limitations (By Design)

- **Automatic preferred-mode `Retry 5G` (`5G/4G/3G -> 4G/4G -> 5G/4G/3G`):** Android restricts programmatic preferred-network writes to system/carrier apps holding `MODIFY_PHONE_STATE`. `5G Guard` keeps **Retry 5G** as an honestly labeled manual recovery guide.
- **Speed test server:** No unauthorized third-party public server is hardcoded. Users supply their own self-hosted or explicitly authorized LibreSpeed HTTPS server URL.
- **Per-SIM / 4G-vs-5G exact billing split:** Android's `NetworkStatsManager` reports UID-based totals (combining shared UIDs and without 4G-vs-5G billing split); `5G Guard` never claims carrier-billing accuracy.
- **iOS companion app:** Deferred; evaluated separately in `docs/architecture/IOS_FEASIBILITY.md`.

---

## 3. Pending Release Work (Stage 3 & 4)

- Complete consolidated physical-device verification on `CPH2569` once connected via ADB.
- Merge `feat/v2.0.0` into `main`, push to GitHub and GitLab, verify CI passes on both, and tag `v2.0.0` to publish signed `5g-guard.apk`, `5g-guard.aab`, and `SHA256SUMS.txt`.
