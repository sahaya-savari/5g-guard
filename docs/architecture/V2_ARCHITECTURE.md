# 5G Guard v1.0.1 - Architecture Overview

## Package Structure (`com.guard5g`)

- `com.guard5g`: `MainActivity`, `NetworkDialogs`, `GuardService`, `BootReceiver`, `GuardTile`, `GuardWidgetProvider`, `History` (SQLite v10), `Policy`, `NetworkSnapshot`, `ActivityData`, `Usage`, `ConnectionCheck`, `AppUpdates`, `UpdateApkProvider`.
- `com.guard5g.preferences`: `GuardPrefs` (centralized keys and defaults including signal history, plan config, backup reminders, and Home layout), `AlertProfile` (Sensitive, Balanced, Minimal, Custom).
- `com.guard5g.net`: `NetworkIntelligence` (passive `ConnectivityManager`/`LinkProperties` inspection for active transport, validation, captive portal, IPv4/IPv6, DNS, and Private DNS).
- `com.guard5g.monitoring`: `MonitoringHealth` (12-state health evaluator with severity and corrective actions), `MonitoringReliability` (observed coverage vs categorized interruptions), `AdaptiveRecommendations` (optional explainable suggestions).
- `com.guard5g.ui`: `UiComponents`, `Charts` (donut, sparkline, gap-split signal line chart, forecast chart, timeline strip), `HelpCenter`, `HelpTopicRegistry`, `SettingsSearchRegistry`, `AboutAndHelp`, `DialogHelper`, `NetworkModeGuide`, `ThemePalette` (Light, Dark, Follow System, Dynamic Color).
- `com.guard5g.analytics`: `StabilityAnalytics`, `SignalQualityEvaluator`, `SignalAnalytics`, `PeriodComparisonAnalytics`, `DataForecastEngine`, `UsageInsightsEngine`, `WeeklySummary`.
- `com.guard5g.history`: `IncidentGroup` (groups events by `incident_id` with lifecycle state, `Before -> Transition -> After` signal context, and legacy fallback).
- `com.guard5g.usage`: `AppUsageRepository` (`NetworkStatsManager` UID aggregation, shared/system/restricted UID attribution, CSV export), `FallbackTrafficEstimator` (`TrafficStats` baseline/reset handling).
- `com.guard5g.budget`: `AppBudgetStore` (per-UID daily/monthly budgets and deduplicated threshold tracking), `MobilePlanStore` (local plan allowance, validity, and fallback ratio evaluation).
- `com.guard5g.speedtest`: `SpeedTestProvider` (provider abstraction and data modes), `LibreSpeedHttpEngine` (MIT-licensed HTTPS engine with network binding, route-change detection, byte caps, and cancellation), `LibreSpeedDirectory`.
- `com.guard5g.backup`: `BackupManager` (versioned schema `v1`/`v2`/`v3`, Settings-only export, preview, merge/replace, size/schema validation, and restore-journal protection), `BackupController` (SAF export/import orchestration and durable recovery storage).
- `com.guard5g.update`: `UpdateController` (GitHub release check, verified APK download, and FileProvider install flow).
- `com.guard5g.diagnostics`: `DiagnosticReport` (privacy-safe previewable report with optional device model redaction and v10/plan/signal metadata).
- `com.guard5g.util`: `Formatters` (duration, decimal bytes, Mbps).

## SQLite Schema (`history.db`, version 10)

- `events`: incident, transition, gap, user-action, outage, roaming, fallback traffic records, plus `sig_rsrp`, `sig_rsrq`, `sig_sinr`, `sig_source`, and `net_validated` context columns (v10).
- `observations`: monotonic-adjusted connection intervals (`start`, `end`, `connection`, `clock_offset`, `subscription_id`).
- `observation_gaps`: explicit unobserved intervals (`start`, `end`, `clock_offset`).
- `clock_state`: single-row clock reconciliation state (`id=1`).
- `speed_tests` (v8 + v10 `notes`): user-initiated speed-test results (`provider`, `server_name`, `server_url`, `connection_type`, `carrier`, `mode`, `download_mbps`, `upload_mbps`, `latency_ms`, `jitter_ms`, `bytes_transferred`, `duration_ms`, `notes`).
- `sim_labels` (v9): observed subscription IDs and carrier/display labels.
- `signal_samples` (v10): bounded technology-separated cellular signal readings (`time`, `tech`, `source`, `rsrp`, `rsrq`, `sinr`, `level`, `clock_offset`, `subscription_id`).
