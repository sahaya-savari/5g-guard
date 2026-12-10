# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope after **v2.0.1 (`versionCode 12`)**.

---

## 1. Current Local Verification Gate (`polish/v2.0.0-ux`, v2.0.1 `versionCode 12`)

- Unit & regression tests: `64/64` across `25` classes; Android Lint: `0` errors, `0` warnings; Emulator instrumentation (`Medium_Phone_API_37.0`): `MainActivityInstrumentationTest` `4/4` passed on the `v2.0.1` (`versionCode 12`) build.
- Signed `5g-guard.apk` (`2,881,670` bytes, SHA-256 `ee571384fdcc9fb8886d83fdb560f22a1a93bb38b4d92f9347336de9455cc59a`) and `5g-guard.aab` (`1,136,762` bytes, SHA-256 `702a077371f7c8edfcd579c95802427bef7cdd0ad78da734446f48fffbcc7534`) verified locally with `CN=5G Guard Release` (`02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`).
- Historical checkpoints: `CPH2569` screenshot suite (`01_home` through `09_themes_landscape`, including `04_app_data_usage/01-06` with Usage Access loaded) was captured on `6C904B12...`, and `VisualAuditCaptureTest` (`2/2`) passed on `Medium_Phone_API_37.0` at an earlier checkpoint.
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
