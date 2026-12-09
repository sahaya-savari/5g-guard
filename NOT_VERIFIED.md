# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope after **v2.0.0 (`versionCode 11`)**.

---

## 1. Verified on Physical Device (`CPH2569`, Android 15, v2.0.0 `versionCode 11`)

- In-place upgrade from `v1.2.0 (versionCode 10)` -> `v2.0.0 (versionCode 11)` preserving history (`8 h 35 min` observed) and Usage Access grant.
- `MonitoringHealth` (`INTERRUPTED` -> `Healthy`), `GuardService` foreground monitoring, `5G SA reported` (`Jio True5G`), `RSRP`/`RSRQ`/`SINR`, and per-callback freshness.
- `Activity -> Overview` donut chart, 24-hour hourly fallback heatmap, stability analytics, and `200%` font scaling.
- `Activity -> Usage` Mobile/Wi-Fi/Combined totals and UID-resolved app-wise usage (`WhatsApp`, `X`, `Amazon`, `ChatGPT`, etc.) with Rx/Tx and FG/BG breakdown.
- Live `LibreSpeedDirectory` server fetch and `Data saver` (20 MB) HTTPS speed test (`21.7 Mbps` DL / `1.85 Mbps` UL / `14.1 MB` consumed) + `Activity -> Speed tests` persistence.
- `Connection check` (`3 of 3`, `53 ms` median) and `Privacy-safe diagnostic report` preview.

---

## 2. Unverified Field Scenarios (Requires Additional Hardware / Carrier / Human Review)

| Area | What is not verified yet | Why / how to verify |
| --- | --- | --- |
| **Voice call suppression** | Suppressing alerts during an active phone call and resuming after the call | Place or receive a real voice call while monitoring is active on 5G/4G. |
| **Dual-SIM active data slot switch** | Switching active data SIM mid-session (`sim_change` event and fresh per-SIM baseline) | Tested device (`CPH2569`) has 1 active SIM (`SIM 2` empty); needs a second active SIM. |
| **Roaming reminder** | Live `roaming_alert` notification when active data SIM enters carrier roaming | Tested in `PolicyTest`; live delivery requires an active roaming network. |
| **Overnight Doze & battery impact** | Multi-hour screen-off monitoring reliability and battery comparison | Compare **Settings -> Battery** after a full night with monitoring **ON** vs a comparable night **OFF**. |
| **Home-screen widget launcher placement** | Live widget state updates (`5G reported`, `4G`, `Paused`, `Stopped`, `Stale`) on physical home screen | Tap **Add** in **Settings -> Monitoring and permissions -> Add home-screen widget** to place and test quick actions. |
| **Tamil & Hindi localization + TalkBack** | Native linguistic review of Tamil/Hindi strings and full spoken TalkBack traversal | Requires native Tamil/Hindi speakers and manual TalkBack swipe-through on physical phone. |
| **Live `AppUpdates` in-app APK upgrade** | End-to-end download + checksum + cert verification from a public GitHub Release | Requires a newer signed release tag published after `v2.0.0`. |

---

## 3. Platform & Infrastructure Limitations (By Design)

- **Automatic preferred-mode `Retry 5G`:** Android restricts programmatic preferred-network writes to system/carrier apps holding `MODIFY_PHONE_STATE`. `5G Guard` keeps **Retry 5G** as an honestly labeled manual recovery guide.
- **Speed test:** Uses `LibreSpeedHttpEngine` against user-configured HTTPS servers or the official LibreSpeed public server directory (`https://librespeed.org/backend-servers/servers.php`) only when explicitly requested by the user.
- **Per-SIM / 4G-vs-5G exact billing split:** Android's `NetworkStatsManager` reports UID-based totals (combining shared UIDs and without 4G-vs-5G billing split).
- **iOS companion app:** Deferred; evaluated separately in `docs/architecture/IOS_FEASIBILITY.md`.
