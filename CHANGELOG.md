# Changelog

All notable changes to **5G Guard** are documented here.

## [1.0.1] - Unreleased Clean-Reset Release Candidate (`versionCode 14`)

Local release candidate prepared on branch `maintenance/v2.0.2` (not yet published). Prior GitHub Releases (`v1.0.0`, `v2.0.1`) and historical tags (`v1.0.0`, `v2.0.0`, `v2.0.1`) were deleted at maintainer request for a clean reset starting at `v1.0.1` (`versionCode 14`, preserving compatible upgrades over prior internal/emulator builds). Initial physical acceptance completed on OnePlus CPH2569 (`8086855c...`); final candidate (`114aae25...`) awaits physical re-verification after independent-review UI/UX corrections.

### Added

- **Dedicated Offline Help Center & Searchable Settings:** Added 9th Settings category **Help and explanations** (`HelpCenter`, `HelpTopicRegistry`, `SettingsSearchRegistry`) with localized **Why features exist**, **Glossary**, and **Troubleshoot** sections, inline "Why?" explanations, and live cross-language Settings search in English, Tamil (`ta`), and Hindi (`hi`).
- **Network Intelligence & Structured Diagnostics:** Added `com.guard5g.net.NetworkIntelligence` and structured `ConnectionCheck.DiagnosticResult` (`NO_ACTIVE_NETWORK`, `UNVALIDATED`, `CAPTIVE_PORTAL`, `DNS_FAILED`, `HTTP_FAILED`, `TIMEOUT`, `ROUTE_CHANGED`) separating active transport, validation, captive portal, IPv4/IPv6, DNS, and Private DNS from cellular radio status.
- **Technology-Aware Signal Quality & Bounded History:** Added `SignalQualityEvaluator` (technology-aware `Strong`/`Good`/`Fair`/`Weak`/`Stale`/`Unavailable` assessment detecting power-vs-interference divergence), `SignalAnalytics`, SQLite v10 `signal_samples` table separating `NR-SS`, `NR-CSI`, and `LTE` measurements, gap-split `Charts.signalLineChart`, and Signal CSV export.
- **Mobile Plan Assistant, Forecasts & Insights:** Added `MobilePlanStore`, `DataForecastEngine`, `Charts.forecastChart`, and optional `UsageInsightsEngine` for local allowance/validity tracking, fallback ratio estimates, and trend projections without carrier account or SMS access.
- **Period Comparison, Reliability, Speed Notes & Selective Backup:** Added `PeriodComparisonAnalytics`, `MonitoringReliability`, `AdaptiveRecommendations`, speed-test transport filters/comparisons/notes, `Before -> Transition -> After` incident evidence, Backup schema **v3** (supporting `signal_samples`, Speed notes, and Settings-only export), backup reminders, Home dashboard customization, and offline release notes.

### Changed & Improved

- Updated `app/build.gradle` to `versionName '1.0.1'` and `versionCode 14`, upgraded SQLite `History.DATABASE_VERSION` to `10`, and migrated `BackupManager` to schema `3` with full v1/v2 backward compatibility.
- Updated `assets/privacy.txt`, `assets/terms.txt`, `README.md`, website pages, and `release-metadata.json` (`releaseStatus: "preparing"`) with honest local-candidate status.
- Simplified Home (`Today's connection` & `Data usage` prioritized above collapsible `Show network details`, compact dismissible recommendation banner, non-redundant `Resume monitoring`), shortened Onboarding to 3 concise bullets, added persistent visible labels + inline validation in `Mobile plan assistant`, replaced beginner `UID` / `HTTPS` jargon on Home/Usage with plain-language descriptions, added adaptive dropdown selectors at `fontScale >= 1.35f`, clarified observed vs projected forecast labels, and expanded Tamil/Hindi string coverage (`232` keys).
- Upgraded UI to official **Material Components for Android** (`com.google.android.material:material:1.12.0`, `Theme.Material3.DayNight.NoActionBar`, `AppCompatActivity`, `DynamicColors`, `BottomNavigationView`, `NavigationRailView`, `MaterialCardView`, `MaterialButton`, `MaterialSwitch`, `MaterialAlertDialogBuilder`, and `TextInputLayout`/`TextInputEditText`).

### Fixed

- `MainActivity.settings()` (`DEF-PHYS-01`): fixed duplicate-parent `IllegalStateException` crash when typing in Settings Search (`cardInto(searchHost)`), with instrumentation regression test coverage.
- `NetworkDialogs.showLiveSignal()` + `UiComponents.styleDialogTree()` (`DEF-PHYS-02`): preserved `onAccent` text color on selected `RSRP`/`RSRQ`/`SINR` buttons so active labels remain legible in Dark and Light themes.
- `LibreSpeedHttpEngine` & speed-test error dialog: set `Connection: close` and `Accept-Encoding: identity`, mapped `EOFException` to a clear server-disconnect message, and added a `Change server` action alongside `Retry`.

- `AppBudgetStore.inspectUidIdentity` / `matchesCurrentUidIdentity`: tightened UID identity verification so `null` `PackageManager`, uninstalled packages, or UID reassignment no longer silently match existing per-app budgets (`MainActivity` also checks UID identity before displaying `Budget active`).
- `LibreSpeedHttpEngine`: added an overall deadline watchdog using a `ScheduledExecutorService` to disconnect active HTTP connections even during blocking uploads, guarded `measureUpload()` against early loop exits before `out.flush()` / HTTP validation, and normalized timeout/cancel/route `IOException` messages.
- `BackupManager.executeRestore()`: guarded upfront against an active `isRestoreInProgress()` journal so an unresolved interrupted restore cannot have its persisted recovery snapshot overwritten.
- `ActivityData.csv()`: hardened CSV formula-injection neutralization when leading ASCII whitespace precedes `=`, `+`, `-`, or `@`.
- `StabilityAnalytics.compute()`: clipped overlapping `5G` intervals against `prevEnd` so `longest5g` cannot over-count overlapping records.
- `History.summary()`: filtered `observation_gaps` using bounded `WHERE end > ? AND start < ?` ranges across clock-offset adjustments.
- `GuardService.onStartCommand()`: ensured immediate foreground promotion followed by `stopForeground(STOP_FOREGROUND_REMOVE)` when invoked via cached widget `PendingIntent.getForegroundService` while `!running`, preventing `ForegroundServiceDidNotStartInTimeException` on Android 12+.
- `UpdateApkProvider` & `AppUpdates`: computed the FileProvider authority dynamically (`<packageName>.update`) instead of assuming `com.guard5g.update`.

### Changed & Improved

- Set `versionName '1.0.1'` and `versionCode 1` in `app/build.gradle` for the clean reset.
- Extracted `com.guard5g.backup.BackupController` and `com.guard5g.update.UpdateController` from `MainActivity` to reduce activity size (`MainActivity` reduced by `+15/-344` lines across maintenance refactoring).
- Replaced hardcoded widget `android:label` in `AndroidManifest.xml` with `@string/app_name` and completed `en`, `ta`, and `hi` localization across widget, Quick Settings tile, and notification strings.
- Updated bundled `assets/privacy.txt` and `assets/terms.txt` header versions to `(v1.0.1)`.
- Added `docs/release/FDROID_READINESS.md` and `docs/release/PHYSICAL_DEVICE_CHECKLIST.md`.

### Tests

- Added `MaintenanceRegressionTest` and `SpeedTestIntegrationTest` (including loopback `ServerSocket` tests), bringing the unit and integration suite to `71/71` passing across `27` classes (`0` lint errors/warnings).
- Verified `MainActivityInstrumentationTest` (`5/5` passing) on `Medium_Phone_API_37.0` emulator.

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
