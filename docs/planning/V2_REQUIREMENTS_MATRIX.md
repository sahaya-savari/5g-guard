# 5G Guard v2.0.0 - Requirements Traceability Matrix

Status legend:
- `Verified locally`
- `Implemented but not verified`
- `Partially implemented`
- `Not implemented`
- `Hardware-dependent`
- `Environment-blocked`
- `External prerequisite required`
- `Optional recommendation omitted with justification`
- `Not applicable with justification`

| ID | Phase | Requirement | Status | Source Files | Automated Tests | Physical Verification | Limitations / Notes |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P0-01 | Phase 0 | Repository discovery & baseline | Verified locally | `app/build.gradle`, `AndroidManifest.xml` | 33 baseline unit tests | Hardware-dependent (baseline device was `1.2.0`) | Baseline commit `9f506d4`, `1.2.0` (`versionCode 10`) |
| P1-01 | Phase 1 | Core 5G/4G monitoring reliability | Verified locally | `GuardService.java`, `Policy.java` | `PolicyTest`, `CheckInActionTest`, `EdgeCaseRegressionTest` | Hardware-dependent | Needs `CPH2569` live carrier verification |
| P1-02 | Phase 1 | Signal accuracy & callback timestamps | Verified locally | `NetworkSnapshot.java`, `GuardService.java`, `GuardWidgetProvider.java` | `NetworkSnapshotTest` | Hardware-dependent | Per-callback monotonic & wall timestamps, SIM reset, unavailable != 0 |
| P1-03 | Phase 1 | Outage & roaming monitoring | Verified locally | `GuardService.java`, `Policy.java` | `PolicyTest`, `EdgeCaseRegressionTest` | Hardware-dependent | Consistent quiet-hours deferral for fallback/outage/roaming |
| P1-04 | Phase 1 | System integration & interruption handling | Hardware-dependent | `BootReceiver.java`, `GuardTile.java`, `GuardWidgetProvider.java` | Compiled & linted | Hardware-dependent | Requires physical device for widget/Doze/reboot |
| P1-05 | Phase 1 | Existing usage & history verification | Verified locally | `Usage.java`, `History.java`, `ActivityData.java` | `UsageTest`, `ActivityDataTest`, `HistoryMigrationTest` | Hardware-dependent | Usage Access requires manual grant on device |
| P2-01 | Phase 2 | Three-tab navigation & Home redesign | Verified locally | `MainActivity.java`, `UiComponents.java` | `MainActivityInstrumentationTest`, Emulator screenshots | Hardware-dependent | Consolidated 10 tools into 4 categories + Essential shortcuts |
| P2-02 | Phase 2 | Centralized monitoring health indicator | Verified locally | `MonitoringHealth.java`, `MainActivity.java` | `MonitoringHealthTest` | Hardware-dependent | 12 health states with corrective actions |
| P2-03 | Phase 2 | First-launch skippable onboarding | Verified locally | `MainActivity.java`, `GuardPrefs.java` | Emulator launch verified | Hardware-dependent | Upgrade-safe detection for existing users |
| P2-04 | Phase 2 | Activity & Settings redesign | Verified locally | `MainActivity.java`, `UiComponents.java` | `UiComponentsTest`, Emulator screenshots | Hardware-dependent | 4-section Activity, 8-category Settings |
| P2-05 | Phase 2 | Native design, edge-to-edge & themes | Verified locally | `ThemePalette.java`, `styles.xml`, `colors.xml`, `dimens.xml` | Emulator Light/Dark/200% font screenshots | Hardware-dependent | System/Light/Dark + Dynamic Color + Reduced Motion |
| P2-06 | Phase 2 | Incremental architectural refactoring | Verified locally | `preferences/`, `monitoring/`, `ui/`, `util/`, `notifications/` | `FormattersTest`, `MonitoringHealthTest` | Not applicable with justification | Modularized without unnecessary DI frameworks |
| P3-01 | Phase 3 | Smart alert profiles (Sensitive/Balanced/Minimal/Custom) | Verified locally | `AlertProfile.java`, `MainActivity.java` | Compiled, linted, `SETTINGS_MATRIX.md` | Hardware-dependent | Upgrade-safe profile resolution |
| P3-02 | Phase 3 | Connection stability analytics | Verified locally | `StabilityAnalytics.java`, `MainActivity.java` | `StabilityAnalyticsTest`, `EdgeCaseRegressionTest` | Hardware-dependent | Coverage, mobile/total 5G share, fallbacks/hr, longest 5G, peak hour |
| P3-03 | Phase 3 | Expandable incident cards | Verified locally | `IncidentGroup.java`, `MainActivity.java` | `IncidentGroupTest` | Hardware-dependent | Groups by `incidentId` with legacy fallback |
| P3-04 | Phase 3 | Estimated fallback data consumption | Verified locally | `FallbackTrafficEstimator.java`, `GuardService.java` | `FallbackTrafficEstimatorTest` | Hardware-dependent | Handles counter resets & unsupported counters |
| P3-05 | Phase 3 | Application-wise internet usage & budgets | Verified locally | `AppUsageRepository.java`, `AppBudgetStore.java`, `MainActivity.java`, `GuardService.java` | `AppBudgetStoreTest`, `EdgeCaseRegressionTest` | Hardware-dependent | UID-based attribution, Top consumer summary, CSV export, per-app budgets |
| P3-06 | Phase 3 | Weekly connection summary | Verified locally | `WeeklySummary.java`, `GuardService.java` | `WeeklySummaryTest` | Hardware-dependent | Opt-in local summary respecting quiet hours |
| P4-01 | Phase 4 | Local backup & restore | Verified locally | `BackupManager.java`, `History.java`, `MainActivity.java` | `BackupManagerTest`, `EdgeCaseRegressionTest` | Hardware-dependent | `5GGUARD-BACKUP-V1`, preview, merge/replace, transactional rollback |
| P4-02 | Phase 4 | History retention & DB reliability | Verified locally | `History.java`, `GuardPrefs.java`, `MainActivity.java` | `HistoryMigrationTest` | Hardware-dependent | 7/30/90/Unlimited days, `DatabaseErrorHandler` `.corrupt` backup |
| P4-03 | Phase 4 | Privacy-safe diagnostic report | Verified locally | `DiagnosticReport.java`, `MainActivity.java` | `DiagnosticReportTest` | Hardware-dependent | Preview, optional model redaction, share/copy |
| P4-04 | Phase 4 | Localization (English, Tamil, Hindi) | Verified locally | `values/strings.xml`, `values-ta/strings.xml`, `values-hi/strings.xml` | Compiled & linted | Hardware-dependent (native speaker review) | Tamil & Hindi strings present for all resources |
| P4-05 | Phase 4 | Accessibility (TalkBack, 200% font, 48dp) | Verified locally | `MainActivity.java`, `UiComponents.java`, `dimens.xml` | `UiComponentsTest`, Emulator `08_activity_200pct.png` | Hardware-dependent (TalkBack gesture sweep) | 48dp min touch targets + non-color-only indicators |
| P5-01 | Phase 5 | Speed-test provider review | Verified locally | `docs/security/SPEED_TEST_PROVIDER_REVIEW.md` | Documented review | Not applicable with justification | Evaluated TRAI MySpeed, LibreSpeed, M-Lab |
| P5-02 | Phase 5 | Speed-test engine, modes, UI & history | Verified locally | `SpeedTestProvider.java`, `LibreSpeedHttpEngine.java`, `LibreSpeedDirectory.java`, `History.java`, `MainActivity.java` | `LibreSpeedHttpEngineTest`, `LibreSpeedDirectoryTest`, `HistoryMigrationTest` | Hardware-dependent | Official HTTPS server discovery + 20/100/300 MB caps + cancel safety |
| P6-01 | Phase 6 | Per-SIM observed radio history | Verified locally | `History.java`, `GuardService.java`, `MainActivity.java` | `HistoryMigrationTest` | Hardware-dependent (Dual-SIM) | DB v9 `sim_labels` & Activity SIM filter |
| P6-02 | Phase 6 | Android 12-17 compatibility & iOS feasibility doc | Verified locally | `docs/architecture/IOS_FEASIBILITY.md`, `DEVICE_COMPATIBILITY.md` | Compiled & linted | Hardware-dependent | iOS companion deferred with justification |
| P7-01 | Phase 7 | Security, network privacy & dependency audit | Verified locally | `docs/security/NETWORK_PRIVACY_AUDIT.md`, `GuardNotifications.java`, `AppUpdates.java` | `AppUpdatesTest` | Hardware-dependent (overnight battery) | Zero third-party runtime deps; `VISIBILITY_PRIVATE` notifications |
| P8-01 | Phase 8 | Unit tests, instrumentation tests & emulator QA | Verified locally | `app/src/test/`, `app/src/androidTest/`, `SETTINGS_MATRIX.md` | 50 unit tests + `connectedDebugAndroidTest` | Hardware-dependent | Executed on `Medium_Phone_API_37.0` (`emulator-5554`) |
| P9-01 | Phase 9 | Website, docs, NOT_VERIFIED & typography | Verified locally | `website/`, `README.md`, `CHANGELOG.md`, `NOT_VERIFIED.md` | `tools/build_website.py` | Not applicable with justification | 0 em/en-dashes in maintained files |
| P10-01 | Phase 10 | Versioning & signed release candidate | Implemented but not verified | `app/build.gradle`, `docs/release/V2_RELEASE_CHECKLIST.md` | Signed RC APK & AAB verified locally | Hardware-dependent (`CPH2569` acceptance) | Publication on hold pending user device verification |
| P11-01 | Enhancement | Intelligent data visualization & UX | Verified locally | `Charts.java`, `StabilityAnalytics.java`, `VISUALIZATION_VERIFICATION_MATRIX.md` | `ChartsTest`, `StabilityAnalyticsTest` | Hardware-dependent | Added `observedHours`, `mobileFiveGSharePercent`, single-test guard, Top consumer |
| P12-01 | Polish | UI/UX repair, discoverability, Safe 5G Only guide, About/FAQ/Sponsor | Verified locally | `UiComponents.java`, `NetworkModeGuide.java`, `AboutAndHelp.java`, `SCREEN_BY_SCREEN_MATRIX.md` | `UiComponentsTest`, `NetworkModeGuideTest`, `AboutAndHelpTest`, Emulator screenshots | Hardware-dependent (OnePlus `*#*#4636#*#*` screenshots) | Tab word-wrap fixed; `*#*#4636#*#*` warning gate; Sponsors HTTP 200 |
| P12-02 | Phase J | Complete edge-case, visualization, screen & privacy audit matrices | Verified locally | `EDGE_CASE_VERIFICATION_MATRIX.md`, `VISUALIZATION_VERIFICATION_MATRIX.md`, `SCREEN_BY_SCREEN_MATRIX.md`, `NETWORK_PRIVACY_AUDIT.md` | `EdgeCaseRegressionTest`, `AppUpdatesTest` | Hardware-dependent | All gaps closed locally |
