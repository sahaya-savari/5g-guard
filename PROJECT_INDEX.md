# 5G Guard - Production Project & File Index

This index documents the complete production repository structure of **5G Guard** (`com.guard5g`, `v1.0.1`, `versionCode 14`, native Java 17 / Android Views). Every Gradle, CI, website, and Android resource path is preserved for reproducible builds.

---

## 1. Repository Root

| File / Folder | Purpose |
|---|---|
| `app/` | Native Android application module (`com.guard5g`, `minSdk 31`, `targetSdk 37`) |
| `assets/` | Source vector icons, brand tokens, adaptive/legacy launcher icons, and splash marks |
| `docs/` | Architecture, design system, troubleshooting, release, and security documentation |
| `gradle/` | Gradle wrapper JAR and `gradle-wrapper.properties` |
| `tools/` | Build, asset-generation, website-verification, and source-security packaging scripts |
| `website/` | Static GitHub Pages site (`index.html`, `download/`, `features/`, `faq/`, `privacy/`, `terms/`, `license/`, `project/`) |
| `.github/` | GitHub Actions CI (`android-ci.yml`), Pages workflow (`website-pages.yml`), issue/PR templates |
| `.gitlab-ci.yml` | GitLab CI pipeline configuration |
| `.gitignore` | Excludes `.gradle/`, `build/`, `app/build/`, `dist/`, `docs/verification/`, `verification/`, `keystore.properties` |
| `README.md` | Project overview, features, build instructions, and privacy commitments |
| `CHANGELOG.md` | Version history and `v1.0.1` (`versionCode 14`) release-candidate notes |
| `CONTRIBUTING.md` | Contribution rules, code style, and pull request guidelines |
| `SECURITY.md` | Responsible vulnerability disclosure policy and signing-key safety rules |
| `LICENSE` | MIT License text |
| `NOT_VERIFIED.md` | Honest tracker of verified vs hardware/carrier-pending scenarios |
| `PROJECT_INDEX.md` | This folder-by-folder and file-by-file production index |
| `release-metadata.json` | Single source of truth for version, sizes, SHA-256 digests, and website release state |
| `settings.gradle` | Gradle root project and `:app` module declaration |
| `gradlew` / `gradlew.bat` | Cross-platform Gradle wrapper scripts |

### Local-Only (Gitignored) Folders & Files

- `keystore.properties` - Local release signing configuration (never committed or exported)
- `dist/` - Local signed `5g-guard.apk`, `5g-guard.aab`, and `SHA256SUMS.txt`
- `build/`, `app/build/`, `.gradle/` - Gradle build intermediates and generated website output (`build/website-dist`)
- `verification/` - Private physical-device screenshots, logs, PDFs, and audit archives
- `docs/verification/` - Local A-Z acceptance reports

---

## 2. Android Application (`app/`)

- `app/build.gradle` - Module configuration, `versionName '1.0.1'`, `versionCode 14`, signing hooks, test dependencies
- `app/proguard-rules.pro` - R8 / ProGuard keep rules for release builds
- `app/src/main/AndroidManifest.xml` - Permissions, `MainActivity`, `GuardService`, `BootReceiver`, `GuardTile`, `GuardWidgetProvider`, `UpdateApkProvider`

### Java Source (`app/src/main/java/com/guard5g/`)

| Package / File | Responsibility |
|---|---|
| `MainActivity.java` | Single-activity host for Home, Activity (`Overview`, `Usage`, `Incidents`, `Speed`), Settings, All Tools Hub, Onboarding, and Speed Test dialogs |
| `GuardService.java` | Foreground cellular/connectivity monitoring service, fallback/recovery timers, cooldowns, call/battery pause |
| `GuardTile.java` | Android Quick Settings tile (`TileService`) for toggling monitoring |
| `GuardWidgetProvider.java` | Home-screen `AppWidgetProvider` showing 5G/4G state, signal quality, and toggle action |
| `BootReceiver.java` | Restores monitoring state cleanly after device reboot or app update |
| `History.java` | Local SQLite database (v10): `events`, `observations`, `observation_gaps`, `signal_samples`, `speed_tests`, `sim_labels` |
| `ActivityData.java` | Aggregated activity queries and CSV injection-safe exports |
| `NetworkSnapshot.java` | Immutable telephony/signal snapshot (`NR-SS`, `NR-CSI`, `LTE`) and freshness helpers |
| `NetworkDialogs.java` | Interactive dialogs for Connection Info, Live Signal, Live Traffic, Mobile Plan Assistant, and Home Layout |
| `Policy.java` | Pure fallback, recovery, cooldown, outage, and roaming alert decision logic |
| `Usage.java` | Period start/end helpers and device traffic formatting |
| `ConnectionCheck.java` | Active HTTPS 204 reachability check and structured `DiagnosticResult` |
| `AppUpdates.java` | GitHub Release metadata and APK verification constants |
| `UpdateApkProvider.java` | `FileProvider`-backed local update URI provider |
| `analytics/` | `DataForecastEngine`, `PeriodComparisonAnalytics`, `SignalAnalytics`, `SignalQualityEvaluator`, `StabilityAnalytics`, `UsageInsightsEngine`, `WeeklySummary` |
| `backup/` | `BackupManager` (schema v3, full + settings-only export, durable recovery) and `BackupController` (SAF flows) |
| `budget/` | `AppBudgetStore` (UID-verified per-app budgets) and `MobilePlanStore` (allowance & cycle tracking) |
| `diagnostics/` | `DiagnosticReport` privacy-safe diagnostic summary builder |
| `history/` | `IncidentGroup` transition grouping (`Before -> Transition -> After`) |
| `monitoring/` | `AdaptiveRecommendations`, `MonitoringHealth`, `MonitoringReliability` |
| `net/` | `NetworkIntelligence` (active transport, validation, captive portal, DNS, Private DNS) |
| `notifications/` | `GuardNotifications` (channels, fallback/recovery/budget/weekly alerts) |
| `preferences/` | `GuardPrefs` and `AlertProfile` (`sensitive`, `balanced`, `minimal`, `custom`) |
| `speedtest/` | `SpeedTestProvider`, `LibreSpeedHttpEngine`, `LibreSpeedDirectory` |
| `ui/` | `ThemePalette`, `UiComponents`, `Charts`, `DialogHelper`, `HelpCenter`, `HelpTopicRegistry`, `SettingsSearchRegistry`, `NetworkModeGuide`, `AboutAndHelp` |
| `update/` | `UpdateController` (release check, SHA-256 + signing cert validation) |
| `usage/` | `AppUsageRepository` (`NetworkStatsManager` UID aggregation) and `FallbackTrafficEstimator` |
| `util/` | `Formatters` (decimal/binary units, durations, speeds) |

### Android Resources & Assets (`app/src/main/`)

- `assets/` - Bundled offline `privacy.txt`, `terms.txt`, `license.txt`
- `res/values/` - Base English `strings.xml`, `help_strings.xml`, `colors.xml`, `dimens.xml`, `styles.xml`
- `res/values-night/` - Dark theme `colors.xml` and `styles.xml`
- `res/values-ta/` - Tamil (`ta`) `strings.xml` and `help_strings.xml`
- `res/values-hi/` - Hindi (`hi`) `strings.xml` and `help_strings.xml`
- `res/drawable*/`, `res/layout/`, `res/mipmap-anydpi-v21/`, `res/xml/` - Vector icons, widget layout, adaptive icons, backup/locale XMLs

### Automated Tests (`app/src/test/` & `app/src/androidTest/`)

- `app/src/test/java/com/guard5g/` - 30 JUnit unit & integration test suites (`83` tests covering policy, analytics, backup recovery, SQLite migrations v1-v10, UID budgets, speed-test engine, Help/Search, and UI components)
- `app/src/androidTest/java/com/guard5g/` - `MainActivityInstrumentationTest` (`7` tests) and `VisualAuditCaptureTest` (`2` QA screenshot capture tests)

---

## 3. Documentation (`docs/`), Tools (`tools/`), & Website (`website/`)

- `docs/NATIVE_ANDROID.md` - Native Java build & SDK guide
- `docs/architecture/` - `V2_ARCHITECTURE.md`, `IOS_FEASIBILITY.md`
- `docs/design/` - `DESIGN_SYSTEM.md` (Material 3 tonal roles, typography, spacing, adaptive rail)
- `docs/guides/` - `TROUBLESHOOTING.md`
- `docs/release/` - `PHYSICAL_DEVICE_CHECKLIST.md`, `LOCAL_RELEASE_GUIDE.md`, `FDROID_READINESS.md`, `CUSTOM_DOMAIN_MIGRATION.md`, `SEARCH_CONSOLE_GUIDE.md`
- `docs/security/` - `NETWORK_PRIVACY_AUDIT.md`, `SPEED_TEST_PROVIDER_REVIEW.md`
- `tools/build_website.py` - Builds `build/website-dist` from `website/` + `release-metadata.json`
- `tools/verify_website.py` - Runs 80 responsive layout checks, 404/base checks, keyboard/copy checks, and JS console error checks
- `tools/verify_and_package_source.py` - Fail-closed source export allowlist and secret scanner
- `tools/generate_assets.py` - Generates icon/launcher assets from `assets/brand/`
