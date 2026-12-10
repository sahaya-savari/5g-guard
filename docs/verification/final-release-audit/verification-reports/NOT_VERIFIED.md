# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope after **v2.0.0 (`versionCode 11`)**.

---

## 1. Current Local Verification Gate (`polish/v2.0.0-ux`, v2.0.0 `versionCode 11`)

- Unit & regression tests: `64/64` across `25` classes; Android Lint: `0` errors, `0` warnings; Emulator instrumentation (`Medium_Phone_API_37.0`): `6/6` passed (`MainActivityInstrumentationTest` 4/4 including durable file-backed backup recovery + `VisualAuditCaptureTest` 2/2).
- Signed `app-release.apk` (`2,881,590` bytes, SHA-256 `91BD5B99108101447802EFBB0A6E5DFDACBF7C0A06425B4561B37DA8958AD9EE`) and `app-release.aab` (`1,136,785` bytes, SHA-256 `6E2E57B1713F42F97A1F01F8B2B821E411ADF3D0083DA914F4DE873AC1C022BF`) verified locally; hardened `tools/verify_and_package_source.py` export gate verified free of `keystore.properties` and secrets.
- Historical checkpoint: Earlier `CPH2569` smoke test ran on `9D10B853...`; final physical-device acceptance of the `91BD5B99...` APK (in-place upgrade, active monitoring, live signal/traffic, loaded app-wise usage & details, minimal speed test, safe backup export/restore UI) awaits device reconnection.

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
