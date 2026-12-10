# Changelog

All notable changes to **5G Guard** are documented here.

## [2.0.1] - 2026-12-10

- **Security & Export Hygiene**: Replaced source-review packaging with a strict allowlist and automated secret-scanning gate (`tools/verify_and_package_source.py`) excluding `keystore.properties`, private keystores, and sensitive files.
- **Backup Atomicity & Interruption Recovery**: Implemented Backup Schema v2 (`speed_tests`, `sim_labels`, `clock_state`, `observations.subscription_id`, `events.clock_offset`), pre-mutation validation, durable private recovery snapshot persistence (`filesDir/guard_restore_recovery.bak`), exclusive `History` locking during restore, verified rollback return checks, journal-clear guards (`DEF-15`), and automatic interrupted-restore recovery on startup.
- **Speed-Test & Usage Accuracy**: Added HTTP 2xx upload/download status validation, chronological jitter calculation (marking `< 2` samples unavailable), even-sample median averaging, strict remaining-byte payload caps, pure-Java RFC-8259 directory JSON parsing, independent Mobile/Wi-Fi availability tracking, transport-specific FG/BG stats, sort-independent `topConsumer` selection, bounded `> 32`-day date-range aggregation, UID/package identity validation on per-app budgets, collision-free budget notification IDs, and continuous weekly summary scheduling.
- **UI/UX & Compatibility**: Refined Activity segmented tab and date-filter (`Today / 7 days / Billing cycle`) alignment, wrapped budget dialogs in `ScrollView` with non-truncating 200% hints, isolated QA builds as `5G Guard QA` (`com.guard5g.qa`), and verified single `'5G Guard'` launcher on `com.guard5g`.
- **Known Limitations**: Real-world carrier NR handover, voice-call suppression, dual-SIM data switching, roaming alerts, overnight Doze battery impact, and native Tamil/Hindi & TalkBack review remain documented in `NOT_VERIFIED.md`.

## [2.0.0] - 2026-12-09

- **Monitoring & Freshness**: Tracked per-callback monotonic/wall timestamps (`display`, `signal`, `serviceState`) in `NetworkSnapshot`, reset stale readings on SIM changes, and unified deferred quiet-hours delivery across fallback, outage, and roaming alerts.
- **UI/UX Simplification**: Added skippable first-launch onboarding, centralized 12-state `MonitoringHealth` indicator, simplified Home with today's summary and 4 consolidated tool categories (integrating Live signal & Live traffic into Network details), 4-section Activity (`Overview`, `Usage`, `Incidents`, `Speed tests`), and 8-category Settings with Light/Dark/System + Dynamic Color + Reduced Motion.
- **Intelligent Monitoring & App Usage**: Added `AlertProfile` presets (`Sensitive`, `Balanced`, `Minimal`, `Custom`), local `StabilityAnalytics`, expandable grouped `IncidentGroup` cards, `FallbackTrafficEstimator`, `AppUsageRepository` (UID-level Mobile/Wi-Fi/Combined stats, search, sort, foreground/background breakdown, CSV export), `AppBudgetStore` (per-app daily/monthly budgets), and opt-in `WeeklySummary`.
- **Privacy, Backup & Localization**: Added `BackupManager` (versioned `5GGUARD-BACKUP-V1` export/preview/merge/replace), configurable history retention (7 / 30 / 90 days / Unlimited), privacy-safe `DiagnosticReport`, and English, Tamil, and Hindi string resources.
- **Speed Testing & Per-SIM History**: Added `SpeedTestProvider` abstraction with MIT-licensed `LibreSpeedHttpEngine` (user-configured HTTPS server, 20/100/300 MB payload modes, route-change detection, cancellation, DB v8 `speed_tests` history & CSV export) and DB v9 per-SIM observed radio history (`sim_labels` & SIM filter).

## [1.2.0] - Unreleased

- Added a collapsible **Network details** panel on Home (carrier/data SIM, `5G SA` / `5G NSA` / `4G` detail, device-reported `RSRP`/`RSRQ`/`SINR`, roaming, and callback freshness) plus a foreground-only **Live signal** Home tool.
- Added a glanceable home-screen widget (`GuardWidgetProvider`) and **Settings → Monitoring → Add home-screen widget** launcher pin shortcut.
- Added opt-in **Outage alerts** (`30 s` offline) and **Roaming reminder** toggles under **Alerts and sounds**, plus `BootReceiver` reboot/update gap logging and resume notifications.
- Added explicit Activity monitoring-gap reason labels, incident outcome summaries, expanded history filters (`All activity`, `Switches & incidents`, `Monitoring gaps`, `User actions`), and 6 unique Settings category icons.

## [1.1.0] - Unreleased

- Redesigned Home, Activity, Settings, tools, permission explanations, and recovery guidance while preserving existing preferences and history.
- Added manual Retry 5G guidance, Stay on 4G incident suppression, bounded fallback reminders, system notification-channel sound controls, and structured transition/action history.
- Added accessible observed-time and Android-reported daily usage charts, independent daily/monthly warning budgets, streaming guidance, live traffic, data calculator, and monitoring diagnostics.
- Speed test remains unavailable until a reviewed engine and private endpoint meet privacy, hosting-retention, cancellation, and data-cap gates. No speed-test server is contacted.
- Updated privacy wording to disclose transient IP exposure from user-started connection and update requests.

## [1.0.0] - 2026-12-06

- Published the first stable Android build with version code 6.
- Added Android build checks for GitLab and release APK and bundle checks to GitHub CI.

## [0.5.0] - 2026-12-06

- Added verified GitHub Releases update checker (`Check for updates` and `Release history`) with SHA-256 digest and signing-certificate verification.
- Redesigned **Activity** (2×3 `Today` stat tiles, `Tools & export` card, `Recent changes` card) and **Settings** (scannable **Alerts**, **Automatic pause**, **Notifications & history**, **Updates**, and **About** cards with live subtitles and dividers).
- Added customizable **Quiet hours schedule** (`From time` / `To time` pickers) under **Automatic pause**.
- Added **No ads**, **No tracking**, **Open source** badges and plain-language promise labeling on Home and About, plus maintainer/project links.
- Fixed `Alert timing` Cancel navigation, cancelable update checks/downloads, and sticky `Back to Settings` on About.

## [0.4.0] - 2026-12-06

- Separated 4G check-in notification ID (`4`) from fallback/recovery alerts (`2`) and hardened UUID-bound notification actions across brief 5G flickers.
- Added observed connection durations and monitoring gaps to Activity (`ActivityData`, `History` v2 SQLite migration), RFC 4180 CSV escaping, and export field preview.
- Added 4-hour snooze, user-adjustable drop/recovery delays, `Test notification`, and cancellable `ConnectionCheck` with route-change detection.

## [0.3.0] - 2026-12-06

- Added **Network mode** shortcut to Android SIM/network preferences.
- Added **Data usage** (`Today` / `Billing cycle` via `NetworkStatsManager`), mobile data budgets with 80%/100% alerts, and Android data-limit shortcut.
- Added standalone **Settings → About** with offline Privacy Policy, Terms and Conditions, and MIT License.

## [0.2.0] - 2026-12-06

- Added one-time **4G check-in** notification (`I chose 4G` / `Keep alerts on`).
- Added user-triggered HTTPS `ConnectionCheck` and Quick Settings `GuardTile`.
- Adopted MIT License and cleaned up project documentation.

## [0.1.0] - 2026-12-05

- Initial native Android 17 (API 37, minSdk 31) Java build with `GuardService`, `Policy`, `History`, and Home, Activity, and Settings tabs.
