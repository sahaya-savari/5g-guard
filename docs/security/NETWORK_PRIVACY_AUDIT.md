# 5G Guard v2.0.0 - Network Privacy & Dependency Audit

## 1. Zero-Background-Network Guarantee

5G Guard is an offline-first local monitor. Core 5G/4G monitoring, signal inspection, data usage attribution (`NetworkStatsManager`), budgets, connection analytics, SQLite history, and backup/restore run entirely on-device with zero network traffic.

No analytics SDKs, crash reporters, ad networks, telemetry endpoints, or silent background polls exist in the codebase.

## 2. Programmatic External Endpoints

Every programmatic HTTPS request in `app/src/main/java` is strictly user-initiated:

| Host / Endpoint | Source File | Trigger | Data Sent | Safeguards |
| --- | --- | --- | --- | --- |
| `https://api.github.com/repos/sahaya-savari/5g-guard/releases/latest` | `AppUpdates.java` | User taps "Check for updates" | Standard HTTP GET headers only; no device ID, IMEI, or usage data | 15s timeout, 256 KB metadata cap, draft/prerelease ignored, cancellation supported |
| `https://github.com/sahaya-savari/5g-guard/releases/download/<tag>/5g-guard.apk` | `AppUpdates.java` | User confirms update download | Standard HTTP GET only | Exact URL prefix check, 64 MB cap, SHA-256 digest verification before install prompt |
| `https://connectivitycheck.gstatic.com/generate_204` | `ConnectionCheck.java` | User taps "Connection check" / "Run check" | Standard HTTP 204 probe only | User-initiated only; measures HTTP reachability and latency |
| `https://librespeed.org/backend-servers/servers.php` | `LibreSpeedDirectory.java` | User opens Speed test server picker or runs discovery | Standard HTTP GET only | HTTPS-only entries accepted; 64 KB response cap; cached locally in SharedPreferences |
| User-selected HTTPS LibreSpeed server (`empty.php`, `garbage.php`) | `LibreSpeedHttpEngine.java` | User explicitly taps "Start test" after privacy/data notice | Random non-sensitive test payload bytes for upload; timing/ping bytes | Never runs in background; stops on screen exit/cancel; enforces 20/100/300 MB mode caps; requires HTTPS |

Browser-opened links (only when tapped by the user in About/Settings):
- `https://sahaya-savari.github.io/5g-guard/`
- `https://github.com/sahaya-savari/5g-guard`
- `https://gitlab.com/sahaya-savari/5g-guard`
- `https://github.com/sponsors/sahaya-savari`

## 3. Android Manifest & Data Protection

- `android:allowBackup="false"` in `app/src/main/AndroidManifest.xml` prevents unencrypted cloud backup of local SQLite history and preferences.
- `GuardNotifications.java` sets `Notification.VISIBILITY_PRIVATE` on all notification channels/builders so sensitive carrier or fallback details are not exposed on locked screens.
- `DiagnosticReport.java` includes optional device-model redaction and excludes phone numbers, IMEI, IMSI, subscriber IDs, and private IP addresses.
- `BackupManager.java` writes user-initiated local JSON exports (`5GGUARD-BACKUP-V1`) to user-chosen URIs only.

## 4. Dependency & SBOM Audit

Production APK (`implementation` / `runtime` dependencies in `app/build.gradle`):
- **Zero third-party runtime libraries.** All UI, charts, HTTP clients, JSON handling, and SQLite persistence use standard Android SDK (`compileSdk 37`, `minSdk 31`) and Java 17 APIs.
- No proprietary SDKs, no Firebase, no Google Play Services, no AdMob.

Test-only dependencies (`testImplementation` / `androidTestImplementation`):
- `junit:junit:4.13.2` (EPL-1.0)
- `org.xerial:sqlite-jdbc:3.49.1.0` (Apache-2.0, JVM unit test DB migration verification only)
- `androidx.test:core:1.6.1`, `androidx.test:runner:1.6.2`, `androidx.test.ext:junit:1.2.1` (Apache-2.0, instrumentation tests only)
