# Unverified Scenarios, Pending Work & Future Scope

This document tracks what has **not** been verified on real hardware yet and what belongs to future scope. At maintainer request, prior GitHub Releases (`v1.0.0`, `v2.0.1`) and historical tags (`v1.0.0`, `v2.0.0`, `v2.0.1`) were deleted for a clean reset starting at **v1.0.1 (`versionCode 14`)** on branch `maintenance/v2.0.2`.

---

## 1. Current Verification Checkpoints

### Release Candidate (`maintenance/v2.0.2`, v1.0.1 `versionCode 14`)

- **Unit & integration tests:** `83/83` passing across `30` test classes (including `IntelligentAnalyticsTest`, `IntelligenceMonitoringTest`, `HelpAndSearchTest`, `UiComponentsTest`, `HistoryMigrationTest` v1-v10, `BackupManagerTest` v3 + settings-only export, `DiagnosticReportTest`, `IncidentGroupTest`, `MaintenanceRegressionTest`, and `SpeedTestIntegrationTest`); Android Lint: `0` errors, `0` warnings; `en`/`ta`/`hi` string parity: `0` missing keys across `232` strings.
- **Emulator instrumentation (`Medium_Phone_API_37.0`):** `MainActivityInstrumentationTest` `7/7` passed in `53.014s` (`0` skipped, `0` failed, including `settingsSearchRendersResultsWithoutDuplicateParentCrash` regression test), plus clean production signed APK install & visual verification (`versionCode=14`, `versionName=1.0.1`).
- **Physical device baseline (OnePlus CPH2569, Android 15 / API 35, prior candidate `8086855c...`):** In-place upgrade verified preserving user history; cold/warm/hot startup medians `347 ms` / `176 ms` / `90 ms`; Light/Dark/Dynamic themes, Tamil/Hindi, `100%-200%` font scales, and `2412x1080` landscape Navigation Rail verified; `DEF-PHYS-01` & `DEF-PHYS-02` fixed and verified. Re-verification of the latest UI/UX, Mobile Plan, large-text selector, and Data Saver speed-test changes on CPH2569 is pending device reconnection.
- **Website validation (`tools/verify_website.py`):** Passed (`8` routes x `10` widths = `80` responsive checks, nested 404 `<base>` verified, keyboard skip-link focus verified, `0` console JS errors).
- **Local environment limitation:** Only the `android-37.0\google_apis_playstore\x86_64` emulator system image is installed locally; an `API 31` (`Android 12`) emulator image is not installed locally, so `minSdk 31` runtime testing relies on physical devices or CI/manual installation.
- **Signed release candidate (`v1.0.1`, `versionCode 14`):**
  - `dist/5g-guard.apk`: `3,108,710` bytes (`3.11 MB`), SHA-256 `114aae25e8d142b8dcfc34f7362acb776290be75146c55c92a0db42af4747a6b`
  - `dist/5g-guard.aab`: `1,227,641` bytes (`1.23 MB`), SHA-256 `99f77886724ebd3ea5c45962c07db10ec5cbfdcc6ecd5812c03b5534204af7b6`
  - Signing cert: `CN=5G Guard Release` (`02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`), verified via `apksigner verify` and `jarsigner -verify` (see [PHYSICAL_DEVICE_CHECKLIST.md](docs/release/PHYSICAL_DEVICE_CHECKLIST.md)).

---

## 2. Unverified Field Scenarios (Requires Physical Hardware / Carrier / Human Review)

| Area | What is not verified yet | Why / how to verify |
| --- | --- | --- |
| **Voice call suppression** | Suppressing alerts during an active phone call and resuming after the call | Place or receive a real voice call while monitoring is active on 5G/4G. |
| **Real 5G/4G transitions & live signal metrics** | Real NR SA / NR NSA / LTE signal callbacks (`RSRP`/`RSRQ`/`SINR`, `signal_samples` history) | Observe outdoors/indoors on OnePlus CPH2569 with mobile data active. |
| **Dual-SIM active data slot switch** | Switching active data SIM mid-session (`sim_change` event and fresh per-SIM baseline) | Needs a second active SIM (`CPH2569` SIM 2 was empty in earlier checks). |
| **Roaming reminder** | Live `roaming_alert` notification when active data SIM enters carrier roaming | Tested in `PolicyTest`; live delivery requires an active roaming network. |
| **Overnight Doze & battery impact** | Multi-hour screen-off monitoring reliability and battery comparison | Compare **Settings -> Battery** after a full night with monitoring **ON** vs **OFF**. |
| **App-wise Usage, Plan & Live Speed Test** | Real device UID traffic totals, Mobile Plan allowance tracking, and live LibreSpeed transfer/cancellation | Verify on physical phone under real Wi-Fi and cellular conditions. |
| **Home-screen widget launcher placement & QS Tile** | Live widget state updates (`signalQuality`, daily fallback count) & tile toggles on physical launcher | Pin widget from **Settings -> Monitoring and permissions -> Add home-screen widget**. |
| **Tamil & Hindi Help Center + TalkBack sweep** | Native linguistic review of new Help/Glossary strings and full spoken TalkBack traversal | Requires native Tamil/Hindi speakers and manual TalkBack swipe-through on physical phone. |
| **Live `AppUpdates` in-app APK upgrade** | End-to-end download + checksum + cert verification from a published GitHub Release | Requires publishing `v1.0.1` (and a subsequent tag) after physical acceptance. |

---

## 3. Platform & Infrastructure Limitations (By Design)

- **Automatic preferred-mode `Retry 5G`:** Android restricts programmatic preferred-network writes to system/carrier apps holding `MODIFY_PHONE_STATE`. `5G Guard` keeps **Retry 5G** as an honestly labeled manual recovery guide.
- **Speed test:** Uses `LibreSpeedHttpEngine` against user-configured HTTPS servers or the official LibreSpeed public server directory (`https://librespeed.org/backend-servers/servers.php`) only when explicitly requested by the user.
- **Per-SIM / 4G-vs-5G exact billing split:** Android's `NetworkStatsManager` reports UID-based totals (combining shared UIDs and without 4G-vs-5G billing split) and does not access carrier accounts or billing SMS.
- **iOS companion app:** Deferred; evaluated separately in `docs/architecture/IOS_FEASIBILITY.md`.
