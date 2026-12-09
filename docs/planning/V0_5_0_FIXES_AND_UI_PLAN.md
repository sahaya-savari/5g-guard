# 5G Guard v0.5.0 — Bug Fixes, Logic Fixes, UI/UX Polish & Release Plan

**Status:** Verified baseline on `CPH2569` (Android 15); fixes below are ready for implementation before committing and pushing `v0.5.0`.  
**Git note:** Keep this file local/untracked — do **not** stage, commit, or push it.

---

## 1. Current Verified Baseline (`0.5.0`, versionCode `5`)

- **Unit tests:** 16 tests across 6 suites passed (`ActivityDataTest`: 2, `AppUpdatesTest`: 2, `CheckInActionTest`: 3, `HistoryMigrationTest`: 1, `PolicyTest`: 5, `UsageTest`: 3).
- **Build & lint:** `assembleDebug`, `bundleRelease`, and `lintDebug` passed with **0 errors** and **6 advisory warnings**.
- **Physical device (`CPH2569`, Android 15):** Home trust badges, foreground monitoring (`GuardService`), 4-hour snooze/resume, live Connection check (`3 of 3 requests succeeded`, 38 ms median), Network mode dialog, Activity observed time & monitoring gaps, CSV export field preview, Data usage (Today & Billing cycle), Settings (`Alert timing`, `Test notification`, `Clear activity` cancel), `About` offline docs (Privacy policy, Terms, MIT license, Contribute), `Check for updates` (`No APK available` on private repo), Android Back from About, Stop monitoring, and `logcat` (0 crashes).

---

## 2. Logical & Bug Fixes

| # | Area | Current Issue | Fix | Target |
|---|---|---|---|---|
| 1 | `Alert timing` Cancel | `pickDelay()` re-opens `alertTiming()` when a delay is chosen, but tapping `Cancel` drops back to `Settings`. | Make `Cancel` in `pickDelay()` also call `alertTiming()`. | `MainActivity.java` (`pickDelay`) |
| 2 | Update check / download cancel | Dismissing `Checking for updates` or `Downloading update` with `Close` leaves the background task running and `updating = true` until it finishes. | Track the active `Future<?>` and call `future.cancel(true)` in the dialog's `OnDismissListener`, resetting `updating = false` immediately. | `MainActivity.java` (`checkForUpdates`, `downloadUpdate`), `AppUpdates.java` (`download`) |
| 3 | `About` Back button scroll | `Back to Settings` is inside the `ScrollView`, so scrolling down to `Updates` hides it off-screen. | Pin `Back to Settings` in a fixed top bar above the `ScrollView` when `showingAbout` is `true` (or mirror it at the bottom). | `MainActivity.java` (`render`, `about`) |
| 4 | `OnBackInvokedCallback` guard | `unregisterOnBackInvokedCallback(aboutBack)` is called without a null check. | Guard with `if (aboutBack != null)` before unregistering. | `MainActivity.java` (`updateAboutBack`) |
| 5 | Lint `SetTextI18n` warnings | `budget()` triggers 3 `SetTextI18n` lint warnings (`Long.toString`, `Integer.toString`, `"Reset daily"`). | Format numbers with `String.format(Locale.getDefault(), "%d", ...)` and clean up the label/string resource. | `MainActivity.java` (`budget`) |

---

## 3. UI/UX, Promise Labeling & Settings Optimization

- **Clear App Promise (Home & About):**
  - Keep Home trust badges crisp and readable at 200% font scale and on narrow screens: **No ads · No tracking · No payments · Open source**.
  - Mirror the same plain-language promise at the top of **About** alongside `5G Guard · 0.5.0 (5)` and `Sahaya Savari F · Maintainer`.
- **Settings Page Optimization:**
  - Show live configuration summaries directly on action rows so users don't have to tap just to check current values:
    - `Alert timing` → show current drop & recovery seconds (e.g., `5 s drop · 10 s recovery`).
    - `About` → show version and promise summary (e.g., `5G Guard · 0.5.0 · Free & open source`).
  - Keep **Settings** grouped into clean, scannable cards (**Alerts**, **On-device history**, **About**) with consistent row styling, chevrons, and 48dp+ touch targets.

---

## 4. Verification Checklist (After Fixes)

1. **Automated:**
   - Run `./gradlew.bat test assembleDebug bundleRelease lintDebug` — 0 errors, all unit tests pass.
2. **Physical Phone (`CPH2569`):**
   - Home trust badges & 200% text scaling.
   - `Settings → Alert timing → Drop delay → Cancel` returns to `Alert timing`.
   - `Settings → Test notification` delivers notification.
   - `Settings → About` keeps `Back to Settings` reachable after scrolling to `Updates`, and `Check for updates` can be closed cleanly.
   - `logcat` shows 0 `AndroidRuntime` fatal exceptions and 0 `GuardService` warnings.
3. **Remaining Live RF & Release Gates (Post-Push / Pre-Public Release):**
   - Natural **5G → 4G RF drop & recovery** (`NOTIFY_CHECKIN = 4` vs `NOTIFY_ALERT = 2` isolation).
   - Automatic **80% / 100% mobile data budget** notification delivery.
   - Mid-run **Connection check** cancellation & live route-change warning.
   - Public GitHub release **in-app APK self-update** end-to-end test (same signing key).
   - Production signing for `app-release.aab` / release APK.

---

## 5. Git & Push Plan

- Keep `V0_5_0_FIXES_AND_UI_PLAN.md` **untracked / local only**.
- Stage only verified app code, resources, tests, and existing tracked docs (`README.md`, `app/build.gradle`, `AndroidManifest.xml`, `privacy.txt`, `MainActivity.java`, `AppUpdates.java`, `UpdateApkProvider.java`, `AppUpdatesTest.java`).
- Commit `v0.5.0` and push `main` to both `origin` (GitHub) and `gitlab` (GitLab), then verify both remotes match `HEAD`.
