# 5G Guard v2.0.0 - Architecture Overview

## Package Structure (`com.guard5g`)

- `com.guard5g`: `MainActivity`, `GuardService`, `BootReceiver`, `GuardTile`, `GuardWidgetProvider`, `History` (SQLite v9), `Policy`, `NetworkSnapshot`, `ActivityData`, `Usage`, `ConnectionCheck`, `AppUpdates`, `UpdateApkProvider`.
- `com.guard5g.preferences`: `GuardPrefs` (centralized keys and defaults), `AlertProfile` (Sensitive, Balanced, Minimal, Custom).
- `com.guard5g.monitoring`: `MonitoringHealth` (12-state health evaluator with severity and corrective actions).
- `com.guard5g.ui`: `UiComponents`, `ThemePalette` (Light, Dark, Follow System, Dynamic Color).
- `com.guard5g.analytics`: `StabilityAnalytics` (observed 5G/4G %, coverage, fallback frequency, longest 5G session, peak instability hour), `WeeklySummary`.
- `com.guard5g.history`: `IncidentGroup` (groups events by `incident_id` with legacy fallback).
- `com.guard5g.usage`: `AppUsageRepository` (`NetworkStatsManager` UID aggregation, shared/system/restricted UID attribution, CSV export), `FallbackTrafficEstimator` (`TrafficStats` baseline/reset handling).
- `com.guard5g.budget`: `AppBudgetStore` (per-UID daily/monthly budgets and deduplicated threshold tracking).
- `com.guard5g.speedtest`: `SpeedTestProvider` (provider abstraction and data modes), `LibreSpeedHttpEngine` (MIT-licensed HTTPS engine with network binding, route-change detection, byte caps, and cancellation).
- `com.guard5g.backup`: `BackupManager` (versioned schema `5GGUARD-BACKUP-V1` / `5GGUARD-BACKUP-V2`, preview, merge/replace, size/schema validation, and restore-journal protection), `BackupController` (SAF export/import orchestration and restore-journal coordination extracted from `MainActivity`).
- `com.guard5g.update`: `UpdateController` (GitHub release check, verified APK download, and FileProvider install flow extracted from `MainActivity`).
- `com.guard5g.diagnostics`: `DiagnosticReport` (privacy-safe previewable report with optional device model redaction).
- `com.guard5g.util`: `Formatters` (duration, decimal bytes, Mbps).

## SQLite Schema (`history.db`, version 9)

- `events`: incident, transition, gap, user-action, outage, roaming, and fallback traffic records.
- `observations`: monotonic-adjusted connection intervals (`start`, `end`, `connection`, `clock_offset`, `subscription_id`).
- `observation_gaps`: explicit unobserved intervals (`start`, `end`, `clock_offset`).
- `clock_state`: single-row clock reconciliation state (`id=1`).
- `speed_tests` (v8): user-initiated speed-test results (`provider`, `server_name`, `server_url`, `connection_type`, `carrier`, `mode`, `download_mbps`, `upload_mbps`, `latency_ms`, `jitter_ms`, `bytes_transferred`, `duration_ms`).
- `sim_labels` (v9): observed subscription IDs and carrier/display labels.
