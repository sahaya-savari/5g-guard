# 5G Guard v2.0.0 - Requirements Traceability Matrix

Status legend:
- `Not started`
- `In progress`
- `Implemented`
- `Automated test passed`
- `Physical-device verified`
- `Blocked by platform`
- `Requires user action`
- `Deferred with justification`

| ID | Phase | Requirement | Status | Source Files | Automated Tests | Physical Verification | Limitations / Notes |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P0-01 | Phase 0 | Repository discovery & baseline | Automated test passed | `app/build.gradle`, `AndroidManifest.xml` | 33 baseline unit tests | Not connected | Baseline commit `9f506d4`, `1.2.0` (`versionCode 10`) |
| P1-01 | Phase 1 | Core 5G/4G monitoring reliability | Automated test passed | `GuardService.java`, `Policy.java` | `PolicyTest`, `CheckInActionTest` | Pending Stage 3 | Needs CPH2569 live test |
| P1-02 | Phase 1 | Signal accuracy & callback timestamps | Automated test passed | `NetworkSnapshot.java`, `GuardService.java`, `GuardWidgetProvider.java` | `NetworkSnapshotTest` | Pending Stage 3 | Per-callback monotonic & wall timestamps, SIM reset |
| P1-03 | Phase 1 | Outage & roaming monitoring | Automated test passed | `GuardService.java`, `Policy.java` | `PolicyTest` | Pending Stage 3 | Consistent quiet-hours deferral for fallback/outage/roaming |
| P1-04 | Phase 1 | System integration & interruption handling | Implemented | `BootReceiver.java`, `GuardTile.java`, `GuardWidgetProvider.java` | Compiled & linted | Pending Stage 3 | Requires physical device for widget/Doze/reboot |
| P1-05 | Phase 1 | Existing usage & history verification | Automated test passed | `Usage.java`, `History.java`, `ActivityData.java` | `UsageTest`, `ActivityDataTest`, `HistoryMigrationTest` | Pending Stage 3 | Usage Access requires manual grant |
| P2-01 | Phase 2 | Three-tab navigation & Home redesign | Implemented | `MainActivity.java` | Compiled & linted | Pending Stage 3 | Consolidated 10 tools into 4 categories |
| P2-02 | Phase 2 | Centralized monitoring health indicator | Automated test passed | `MonitoringHealth.java`, `MainActivity.java` | `MonitoringHealthTest` | Pending Stage 3 | 12 health states with corrective actions |
| P2-03 | Phase 2 | First-launch skippable onboarding | Implemented | `MainActivity.java`, `GuardPrefs.java` | Compiled & linted | Pending Stage 3 | Upgrade-safe detection for existing users |
| P2-04 | Phase 2 | Activity & Settings redesign | Implemented | `MainActivity.java` | Compiled & linted | Pending Stage 3 | 4-section Activity, 8-category Settings |
| P2-05 | Phase 2 | Native design, edge-to-edge & themes | Implemented | `ThemePalette.java`, `styles.xml`, `colors.xml` | Compiled & linted | Pending Stage 3 | System/Light/Dark + Dynamic Color + Reduced Motion |
| P2-06 | Phase 2 | Incremental architectural refactoring | Automated test passed | `preferences/`, `monitoring/`, `ui/`, `util/` | `FormattersTest`, `MonitoringHealthTest` | - | Modularized without unnecessary DI frameworks |
| P3-01 | Phase 3 | Smart alert profiles (Sensitive/Balanced/Minimal/Custom) | Implemented | `AlertProfile.java`, `MainActivity.java` | Compiled & linted | Pending Stage 3 | Upgrade-safe profile resolution |
| P3-02 | Phase 3 | Connection stability analytics | Automated test passed | `StabilityAnalytics.java`, `MainActivity.java` | `StabilityAnalyticsTest` | Pending Stage 3 | Coverage, 5G/4G %, fallbacks/hr, longest 5G, peak hour |
| P3-03 | Phase 3 | Expandable incident cards | Automated test passed | `IncidentGroup.java`, `MainActivity.java` | `IncidentGroupTest` | Pending Stage 3 | Groups by `incidentId` with legacy fallback |
| P3-04 | Phase 3 | Estimated fallback data consumption | Automated test passed | `FallbackTrafficEstimator.java`, `GuardService.java` | `FallbackTrafficEstimatorTest` | Pending Stage 3 | Handles resets & unsupported counters |
| P3-05 | Phase 3 | Application-wise internet usage & budgets | Automated test passed | `AppUsageRepository.java`, `AppBudgetStore.java`, `MainActivity.java`, `GuardService.java` | `AppBudgetStoreTest` | Pending Stage 3 | UID-based attribution, CSV export, per-app budgets |
| P3-06 | Phase 3 | Weekly connection summary | Automated test passed | `WeeklySummary.java`, `GuardService.java` | `WeeklySummaryTest` | Pending Stage 3 | Opt-in local summary respecting quiet hours |
| P4-01 | Phase 4 | Local backup & restore | Automated test passed | `BackupManager.java`, `History.java`, `MainActivity.java` | `BackupManagerTest` | Pending Stage 3 | `5GGUARD-BACKUP-V1`, preview, merge/replace, rollback |
| P4-02 | Phase 4 | History retention & DB reliability | Automated test passed | `History.java`, `GuardPrefs.java`, `MainActivity.java` | `HistoryMigrationTest` | Pending Stage 3 | 7/30/90/Unlimited days, independent clear |
| P4-03 | Phase 4 | Privacy-safe diagnostic report | Automated test passed | `DiagnosticReport.java`, `MainActivity.java` | `DiagnosticReportTest` | Pending Stage 3 | Preview, optional model redaction, share/copy |
| P4-04 | Phase 4 | Localization (English, Tamil, Hindi) | Implemented | `values/strings.xml`, `values-ta/strings.xml`, `values-hi/strings.xml` | Compiled & linted | Requires native review | Tamil & Hindi translations marked for native review |
| P4-05 | Phase 4 | Accessibility (TalkBack, 200% font, 48dp) | Implemented | `MainActivity.java`, `UiComponents.java` | `UiComponentsTest` | Pending Stage 3 | Manual TalkBack swipe-through requires physical phone |
| P5-01 | Phase 5 | Speed-test provider review | Implemented | `docs/security/SPEED_TEST_PROVIDER_REVIEW.md` | - | - | Evaluated TRAI MySpeed, LibreSpeed, M-Lab |
| P5-02 | Phase 5 | Speed-test engine, modes, UI & history | Automated test passed | `SpeedTestProvider.java`, `LibreSpeedHttpEngine.java`, `History.java`, `MainActivity.java` | `LibreSpeedHttpEngineTest`, `HistoryMigrationTest` | Pending Stage 3 | User-configured HTTPS server; 20/100/300 MB modes |
| P6-01 | Phase 6 | Per-SIM observed radio history | Automated test passed | `History.java`, `GuardService.java`, `MainActivity.java` | `HistoryMigrationTest` | Pending Dual-SIM | DB v9 `sim_labels` & Activity SIM filter |
| P6-02 | Phase 6 | Android 12-17 compatibility & iOS feasibility doc | Implemented | `docs/architecture/IOS_FEASIBILITY.md`, `DEVICE_COMPATIBILITY.md` | Compiled & linted | Pending Stage 3 | iOS companion deferred with justification |
| P7-01 | Phase 7 | Security audit, performance & battery | Implemented | `docs/verification/PERFORMANCE_REPORT.md` | `AppUpdatesTest` | Pending Stage 3 | Overnight battery check requires physical device |
| P8-01 | Phase 8 | Unit, instrumentation, settings & device QA | Automated test passed | `app/src/test/`, `app/src/androidTest/`, `SETTINGS_MATRIX.md` | 43 unit tests + androidTest APK | Pending Stage 3 | Emulator `Medium_Phone_API_37.0` available |
| P9-01 | Phase 9 | Website, docs, NOT_VERIFIED & typography | Automated test passed | `website/`, `README.md`, `CHANGELOG.md`, `NOT_VERIFIED.md` | `tools/build_website.py` | - | 0 em/en-dashes in maintained files |
| P10-01 | Phase 10 | Versioning, CI/CD & v2.0.0 release | Implemented | `app/build.gradle`, `docs/release/V2_RELEASE_CHECKLIST.md` | Signed RC build | `CPH2569` verified | `2.0.0` (`versionCode 11`) |
| P11-01 | Enhancement | Intelligent data visualization & UX | Automated test passed | `Charts.java`, `StabilityAnalytics.java`, `MainActivity.java` | `ChartsTest`, `StabilityAnalyticsTest` | Re-verify heatmap & mobile % on device | Added `observedHours`, `mobileFiveGSharePercent`, single-test guard |
| P12-01 | Polish | UI/UX repair, discoverability, Safe 5G Only guide, About/FAQ/Sponsor | Automated test passed | `UiComponents.java`, `NetworkModeGuide.java`, `AboutAndHelp.java`, `MainActivity.java` | `UiComponentsTest`, `NetworkModeGuideTest` | Pending Stage 3 | Tab word-wrap fixed; `*#*#4636#*#*` guide + warning gate; HTTP 200 verified Sponsors |
