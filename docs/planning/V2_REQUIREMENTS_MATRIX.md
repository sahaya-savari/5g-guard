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
| P1-01 | Phase 1 | Core 5G/4G monitoring reliability | Automated test passed | `GuardService.java`, `Policy.java` | `PolicyTest`, `CheckInActionTest` | Pending device | Needs CPH2569 live test |
| P1-02 | Phase 1 | Signal accuracy & callback timestamps | Not started | `NetworkSnapshot.java`, `GuardService.java` | `NetworkSnapshotTest` | Pending device | Track separate display/signal/service-state timestamps |
| P1-03 | Phase 1 | Outage & roaming monitoring | Automated test passed | `GuardService.java`, `Policy.java` | `PolicyTest` | Pending device | Review deferred quiet-hours behavior consistency |
| P1-04 | Phase 1 | System integration & interruption handling | Implemented | `BootReceiver.java`, `GuardTile.java`, `GuardWidgetProvider.java` | None | Pending device | Requires physical device for widget/Doze/reboot |
| P1-05 | Phase 1 | Existing usage & history verification | Automated test passed | `Usage.java`, `History.java`, `ActivityData.java` | `UsageTest`, `ActivityDataTest`, `HistoryMigrationTest` | Pending device | Usage Access requires user grant |
| P2-01 | Phase 2 | Three-tab navigation & Home redesign | In progress | `MainActivity.java` | `UiComponentsTest` | Pending device | Consolidate 10 tools into 4 categories |
| P2-02 | Phase 2 | Centralized monitoring health indicator | Not started | - | - | - | - |
| P2-03 | Phase 2 | First-launch skippable onboarding | Not started | - | - | - | - |
| P2-04 | Phase 2 | Activity & Settings redesign | Not started | `MainActivity.java` | - | - | - |
| P2-05 | Phase 2 | Native design, edge-to-edge & themes | In progress | `styles.xml`, `colors.xml` | - | - | Add theme mode & dynamic color |
| P2-06 | Phase 2 | Incremental architectural refactoring | Not started | `com.guard5g.*` | - | - | Separate UI, monitoring, prefs, history, usage |
| P3-01 | Phase 3 | Smart alert profiles (Sensitive/Balanced/Minimal/Custom) | Not started | - | - | - | - |
| P3-02 | Phase 3 | Connection stability analytics | Not started | - | - | - | - |
| P3-03 | Phase 3 | Expandable incident cards | Not started | - | - | - | - |
| P3-04 | Phase 3 | Estimated fallback data consumption | Not started | - | - | - | - |
| P3-05 | Phase 3 | Application-wise internet usage & budgets | Not started | - | - | - | UID attribution & NetworkStatsManager |
| P3-06 | Phase 3 | Weekly connection summary | Not started | - | - | - | - |
| P4-01 | Phase 4 | Local backup & restore | Not started | - | - | - | Versioned JSON, SAF, transactional |
| P4-02 | Phase 4 | History retention & DB reliability | Not started | `History.java` | - | - | 7/30/90/Unlimited days |
| P4-03 | Phase 4 | Privacy-safe diagnostic report | Not started | - | - | - | Preview & redaction |
| P4-04 | Phase 4 | Localization (English, Tamil, Hindi) | Not started | `res/values*/strings.xml` | - | - | Mark translations for human review |
| P4-05 | Phase 4 | Accessibility (TalkBack, 200% font, 48dp) | Not started | - | - | - | Manual TalkBack check requires device |
| P5-01 | Phase 5 | Speed-test provider review | Not started | - | - | - | Evaluate TRAI MySpeed, LibreSpeed, M-Lab |
| P5-02 | Phase 5 | Speed-test engine, modes, UI & history | Not started | - | - | - | Contingent on approved provider |
| P6-01 | Phase 6 | Per-SIM observed radio history | Not started | - | - | - | Dual-SIM hardware needed for live test |
| P6-02 | Phase 6 | Android 12-17 compatibility & iOS feasibility doc | Not started | - | - | - | Document iOS feasibility separately |
| P7-01 | Phase 7 | Security audit, performance & battery | Not started | - | - | - | - |
| P8-01 | Phase 8 | Unit, instrumentation, settings & device QA | Not started | - | - | - | - |
| P9-01 | Phase 9 | Website, docs, NOT_VERIFIED & typography | Not started | `website/`, `docs/` | `tools/build_website.py` | - | - |
| P10-01 | Phase 10 | Versioning, CI/CD & v2.0.0 release | Not started | `app/build.gradle`, `.github/`, `.gitlab-ci.yml` | - | - | - |
