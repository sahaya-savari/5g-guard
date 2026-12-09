# Material UI verification - 9 December 2026 (v1.1.0 / code 9)

## Delivered
- Native Java UI with shared `ui/UiComponents`, centralized warm light/dark color resources (`values/colors.xml`, `values-night/colors.xml`), dimensions, and splash/theme styles (`#F3EEE4`/`#171815` background, `#FFFAF1`/`#252720` surface, `#21231F`/`#F4EFE5` text, `#575950`/`#C0BCB0` muted, `#AD351C`/`#FFAC91` accent, `#FFFFFF`/`#2B0C04` on-accent). Removed `system_accent1` wallpaper overrides.
- Home displays the connection card, monitoring/pause controls, Mobile data budgets card, and the complete nine-tool collection organized into four groups (`Connection`, `Planning`, `Data`, `Availability`) using square-style `12dp`-rounded tiles (`136dp` min height, equalized row heights via `equalHeightRow()`, `8dp` tile gaps, `16dp` group gaps, one accessible action per tile, decorative outline vector icons excluded from TalkBack traversal). Removed collapsed "quick tools" and "All tools" navigation.
- Responsive Home tool grid via `UiComponents.toolColumns`: 1 column (`<320dp` content width or `>130%` font scale), 2 columns (standard phones), 3 columns (`>=600dp` content width). Speed test remains visible with `Unavailable · no reviewed server`.
- Activity consists of `Overview` / `Usage` only with compact equal-width segmented controls (`4dp` inner padding, `0dp` external gaps, `48dp+` touch targets, `selected` accessibility state, horizontal scrolling when `<320dp` or `>130%` font scale). Restored legacy `activitySection == 2` ("Tools") state redirects to Home scrolled to `Tools`.
- Bottom navigation uses equal-width items without raised backgrounds or oversized pill styling.
- Warm accent used for usage bars and active controls; connection categories keep distinguishable colors and labels; monitoring gaps remain visually separated and missing data (`—`) remains distinct from measured zero.
- No database, service, permission, dependency, or public API changes. Updated plan saved in `docs/planning/MATERIAL_UI_ANDROID_17_PLAN.md`.

## Passed
- Final build command: `./gradlew.bat -PrequireReleaseSigning=true test --rerun-tasks lintDebug assembleDebug assembleRelease bundleRelease --console=plain` (`BUILD SUCCESSFUL`, 99 actionable tasks executed).
- **30 unit tests across 7 suites, 0 failures, 0 errors, 0 skipped**:
  - `ActivityDataTest`: 5, `AppUpdatesTest`: 4, `CheckInActionTest`: 3, `HistoryMigrationTest`: 1, `PolicyTest`: 10, `UiComponentsTest`: 1, `UsageTest`: 6.
- `lintDebug`: `No issues found.` (0 errors, 0 warnings). `git diff --check`: exit 0 (existing LF/CRLF working-copy notices only).
- `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`: `Verifies` (v2 scheme, signer `CN=5G Guard Release`, SHA-256 `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`).
- `jarsigner -verify app/build/outputs/bundle/release/app-release.aab`: `jar verified.`
- **Android 17/API 37 emulator (`Medium_Phone_API_37.0`)**:
  - Light & Dark themes verified across Home, Home Tools, Activity Overview/Usage, and Settings (`home-light.png`, `home-tools-light.png`, `home-tools-bottom-light.png`, `activity-overview-light.png`, `activity-usage-light.png`, `settings-light.png`, `home-dark.png`, `home-tools-dark.png`, `activity-overview-dark.png`, `settings-dark.png`).
  - Standard phone 2-column tool grid measured `185.5dp x 136dp` with equal row heights; all 9 Home tools opened and closed cleanly (`Live traffic`, `Connection check`, `Network mode`, `Monitoring diagnostics`, `Streaming guide`, `Data calculator`, `Data usage and budgets`, `Export activity`, `Speed test` showing `Unavailable`).
  - Activity `Overview` / `Usage` and `Today` / `7 days` / `Billing cycle` verified (`48dp` segment height, `selected` accessibility announcement, chart details expand/collapse, `View all activity` -> `All activity` -> Android `Back` scroll restoration).
  - Settings categories (`Alerts and sounds` -> `Alert timing`, `Quiet hours and pauses` -> `Quiet hours schedule`, `Data and budgets` -> `Daily and monthly budgets`, `History and privacy` -> `Export activity`, `About and updates` -> `Check for updates` and `About` showing `1.1.0 (9)`) verified with Android `Back` and `Back to Settings`.
  - Responsive layouts verified: narrow `<320dp` width (`720x1520 @ 440dpi`) stacked to 1 column (`narrow-home.png`, `narrow-activity.png`), `600dp+` content width (`2000x1200 @ 320dpi`, `608dp` content) rendered 3 columns (`wide-tools.png`), and `200%` font scale in landscape stacked to 1 column with scrollable unclipped segmented tabs (`large-text-home.png`, `large-text-activity.png`, `large-text-settings.png`).
  - Zero `AndroidRuntime` crashes in emulator `logcat`.

- **Physical device (`CPH2569` / `5a1f8528`, Android 15)**:
  - Upgraded in place from `v1.1.0/code 8` to release-signed `v1.1.0/code 9` (`app-release.apk`) with user data and runtime permissions (`READ_PHONE_STATE`, `POST_NOTIFICATIONS`) preserved.
  - Verified live Home connection card (`5G reported`, `Monitoring · Data SIM: Jio True5G — Jio`), `Start monitoring`, `Pause alerts` (`30 minutes`), `Resume alerts`, 2-column square tool grid (`160dp x 149.7dp`, equal row height), and all 9 Home tools (`Live traffic` `48 kB/s`, live HTTPS `Connection check` `3 of 3 requests succeeded` / `93 ms` median, `Network mode`, `Monitoring diagnostics`, `Streaming guide`, `Data calculator` `2.25 decimal GB/hour`, `Data usage and budgets`, `Export activity` CSV preview, `Speed test` `Unavailable`).
  - Verified `Activity` `Overview` (`48dp` segmented bar, `selected` accessibility state, preserved `Observed: 2 h 46 min`, `5G share: 62%`, `Monitoring gaps: 9 h 15 min`, `Show chart details`, `7 days`, `All activity` -> Android `Back` scroll restoration) and `Usage` (`Usage Access is off`).
  - Verified `Settings` categories, `Alerts and sounds` + `Test notification` (posted notification ID `5` on `drops` channel, importance `4`) + Android `Back`, `Quiet hours and pauses` + `Quiet hours schedule`, `About` showing `1.1.0 (9)`, foreground `GuardService` (`isForeground=true foregroundId=1`, `status` channel), and zero `AndroidRuntime` crashes in `logcat`.

## Limits and pending release gates
- Real 5G/4G incidents/actions (`Retry 5G` / `Stay on 4G`), repeated recovery notification taps, audible alerts, call/dual-SIM behavior, quiet-hour/reminder boundaries, Usage Access totals/80% budget stages, and long Doze/battery comparisons remain pending on physical hardware.
- Saved-route legacy `activitySection == 2` restoration was verified in code (`MainActivity.onCreate` / `render`) rather than simulated via an OS process-death `Bundle` injection.
- The speed-test endpoint remains unavailable (`Unavailable · no reviewed server`).
- No commit, push, tag, publish, or release was created.

## Artifacts
- Release APK: `app/build/outputs/apk/release/app-release.apk`
  SHA-256: `A8C872F456A76C8AAE7F0F4B62AEE60EE180042DE6A5AA5F36F124A1715A6A5D`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`
  SHA-256: `B85704182CA55BB8AA56EB00052438442C88C51A5328342D2C0C9DD9F9C0FB0A`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
  SHA-256: `D2448FB0E652567320ABD6099A6F7DE6A30B2244DD287A786439226D8415816B`
- Signer SHA-256: `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae` (`CN=5G Guard Release`)
- Emulator screenshots (`docs/verification/material-ui-v9/`): `home-light.png`, `home-tools-light.png`, `home-tools-bottom-light.png`, `activity-overview-light.png`, `activity-usage-light.png`, `settings-light.png`, `home-dark.png`, `home-tools-dark.png`, `activity-overview-dark.png`, `settings-dark.png`, `narrow-home.png`, `narrow-activity.png`, `wide-tools.png`, `large-text-home.png`, `large-text-activity.png`, `large-text-settings.png`.
- Physical device screenshots (`docs/verification/material-ui-v9-device/`): `device-home.png`, `device-home-active.png`, `device-home-tools.png`, `device-home-tools-bottom.png`, `device-activity-overview.png`, `device-activity-usage.png`, `device-settings.png`.
