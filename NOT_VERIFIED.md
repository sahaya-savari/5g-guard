# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope. At maintainer request, prior GitHub Releases (`v1.0.0`, `v2.0.1`) and historical tags (`v1.0.0`, `v2.0.0`, `v2.0.1`) were deleted for a clean reset starting at **v1.0.1 (`versionCode 1`)** on branch `maintenance/v2.0.2`.

---

## 1. Current Verification Checkpoints

### Clean-Reset Release Candidate (`maintenance/v2.0.2`, v1.0.1 `versionCode 1`)

- Unit & integration tests: `71/71` passing across `27` test classes (including `MaintenanceRegressionTest` and `SpeedTestIntegrationTest`); Android Lint: `0` errors, `0` warnings.
- Emulator instrumentation (`Medium_Phone_API_37.0`): `connectedDebugAndroidTest` `7/7` passed (`5` in `MainActivityInstrumentationTest` + `2` in `VisualAuditCaptureTest`, `0` skipped, `0` failed), plus clean production APK install & launch (`versionCode=1`, `versionName=1.0.1`, `EMU_CRASH_LEN=0`).
- Local environment limitation: only the `android-37.0\google_apis_playstore\x86_64` emulator system image is installed locally; an `API 31` (`Android 12`) emulator image is not installed locally, so `minSdk 31` runtime testing relies on physical devices or CI/manual installation.
- Signed `v1.0.1` (`versionCode 1`) candidate `5g-guard.apk` (`2,891,810` bytes, SHA-256 `234709ea205ec1f737585ea437c3c69954bfe77bf7e2b6e81d72f0f08101ec71`) and `5g-guard.aab` (`1,140,855` bytes, SHA-256 `0a8587df4d70c0825fb21bbec3cc3b2c2d78212d059a753ed17bff3c8d768c1a`) verified locally with `CN=5G Guard Release` (`02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`), not yet tested on physical hardware (see [V2_0_2_PHYSICAL_DEVICE_CHECKLIST.md](docs/release/V2_0_2_PHYSICAL_DEVICE_CHECKLIST.md)).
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
