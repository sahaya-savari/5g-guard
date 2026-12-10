# Performance & Battery Report (v2.0.0)

- **Baseline v1.2.0 Debug APK Size**: `2,997,258` bytes.
- **Event-Driven Architecture**: `GuardService` relies on `TelephonyCallback` and `ConnectivityManager.NetworkCallback` rather than tight polling loops. Foreground-only `Live traffic` and `Live signal` dialogs run only while visible and stop on dismiss.
- **Off-Main-Thread I/O**: All SQLite queries, `NetworkStatsManager` app-wise usage queries, backup serialization/parsing, and speed tests execute on dedicated background executors (`io`, `disk`).
- **Database Indexing**: `observations_end_idx` (v5) and `speed_tests_time_idx` (v8) keep history queries bounded.
- **Physical Battery Measurement (Overnight ON vs OFF)**: Pending consolidated Stage 3 physical-device verification on `CPH2569`.
