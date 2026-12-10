# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope after **v2.0.0 (`versionCode 11`)**.

---

## 1. Current Local Verification Gate (`polish/v2.0.0-ux`, v2.0.0 `versionCode 11`)

- Unit & regression tests: `64/64` across `25` classes; Android Lint: `0` errors, `0` warnings; Emulator instrumentation (`Medium_Phone_API_37.0`): `6/6` passed (`MainActivityInstrumentationTest` 4/4 including durable file-backed backup recovery + `VisualAuditCaptureTest` 2/2).
- Signed `app-release.apk` (`2,881,654` bytes, SHA-256 `6C904B12EC20003997C9E31045CF15253CD4B4C1E164E9A8526356DA928CED56`) and `app-release.aab` (`1,136,732` bytes, SHA-256 `FA2A681A848A3F218A01CB4018C6BE5F75677DB792BE17802BBB55A5D420F52F`) verified locally; `app-release.apk` installed in-place on `CPH2569` with matching `base.apk` SHA-256, Usage Access loaded (`04_app_data_usage/01-06`), `GuardService` foreground active (`isForeground=true`), and `0` fatal exceptions in `logcat`.
- Remaining field-only hardware/carrier scenarios are listed below.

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
