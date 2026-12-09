# 5G Guard v2.0.0 - Edge-Case Verification Matrix

| Category | Edge Case | Code Guard / Behavior | Test Coverage | Status |
| --- | --- | --- | --- | --- |
| Monitoring & Policy | Starting on 4G without prior 5G baseline | Never emits 5G-to-4G fallback without observed 5G baseline | `PolicyTest` | Verified locally |
| Monitoring & Policy | Rapid 5G/4G/5G oscillation | Debounced by `fallbackDelaySec` / `recoveryDelaySec` | `EdgeCaseRegressionTest.oscillationWithinFallbackDelayNeverTriggersAlert` | Verified locally |
| Monitoring & Policy | Quiet hours spanning midnight (`22:00` to `07:00`) | Handles wrap-around window and defers alerts consistently | `EdgeCaseRegressionTest.quietHoursCrossingMidnightSuppressesAndDefersConsistently` | Verified locally |
| Monitoring & Policy | Outage on unvalidated network / captive portal | Separate 30s outage policy; respects quiet hours and pause | `EdgeCaseRegressionTest.outageAlertRespectsSustainedThresholdAndQuietHours` | Verified locally |
| Signal & Dual-SIM | Subscription change (`subId` change) | Resets stale RSRP/RSRQ/SINR/display readings immediately | `NetworkSnapshotTest` | Verified locally |
| Signal & Dual-SIM | Unavailable RSRP/RSRQ/SINR or NR signal | Displayed as `Unavailable`, never `0` | `NetworkSnapshotTest` | Verified locally |
| Usage & Budgets | Shared UID across multiple packages | Aggregated once per UID, never double-counted | `AppUsageRepository`, `AppBudgetStoreTest` | Verified locally |
| Usage & Budgets | Day-31 billing cycle in Feb / 30-day months / leap years | Clamped safely to month end (`28`/`29`/`30`) | `EdgeCaseRegressionTest.billingCycleBoundaryClampsDay31AcrossShortAndLeapMonths` | Verified locally |
| Usage & Budgets | Budget > 100% (e.g. 150%) | Visual bar capped at 100%, text reports actual `%` and exceeded state | `EdgeCaseRegressionTest.budgetFormattingReportsOver100PercentAccurately`, `ChartsTest` | Verified locally |
| Database & Backup | SQLite corruption (`history.db`) | Custom `DatabaseErrorHandler` backs up `history.db.corrupt` before recovery | `History.java` | Verified locally |
| Database & Backup | Oversized, truncated, or future-version backup JSON | Rejected cleanly before modifying DB; transactional replace rollback | `EdgeCaseRegressionTest.backupRejectsOversizedTruncatedAndFutureSchemas`, `BackupManagerTest` | Verified locally |
| Speed Test | Single speed test in history | Sparkline suppressed with friendly guidance instead of misleading line | `ChartsTest`, `EdgeCaseRegressionTest` | Verified locally |
| Speed Test | Non-HTTPS server URL or zero-byte transfer | Rejected by `LibreSpeedDirectory` / `LibreSpeedHttpEngine` | `LibreSpeedHttpEngineTest` | Verified locally |
| App Updates | Missing APK asset, draft, prerelease, or bad SHA-256 | `AppUpdates.validateReleaseAsset` returns `null` safely | `AppUpdatesTest.rejectsMissingUnpublishedOrInvalidReleaseAssets` | Verified locally |
| Network Mode Guide | `*#*#4636#*#*` on restricted/OEM devices | Safety warning gate before guide; `ActivityNotFoundException` / `SecurityException` caught | `NetworkModeGuideTest`, `NetworkModeGuide.java` | Verified locally |
| UI & Localization | Narrow screens & 200% font scale on Activity tabs | `UiComponents.shouldUseScrollableTabs` switches to horizontally scrollable single-line tabs | `UiComponentsTest`, Emulator `08_activity_200pct.png` | Verified locally |
