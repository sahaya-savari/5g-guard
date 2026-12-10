# Phase 4 Plan - Connection Insights, Widget & Field Hardening (`v1.2.0` candidate)

**Baseline:** `v1.1.0` (`versionCode 9`) completed the native Android 17 UI refresh (warm light/dark palette, 9-tool Home grid, compact `Overview` / `Usage` Activity segmented tabs, 6-category Settings, release signing, emulator responsive matrix, and in-place `CPH2569` verification).

**Goal of Phase 4:** Deliver the deferred user-facing visibility features (collapsible Network details, glanceable home-screen widget, richer incident inspection, opt-in outage/roaming alerts) while closing every real-world RF, Dual-SIM, Usage Access, and battery-benchmark gate carried over from Phases 1-3.

**Non-goals & rules:** Stay 100% free, open source (MIT), ad-free, tracker-free, and offline-first. Never claim carrier-billing accuracy, fake-5G detection, or unverified speed-test capacity.

---

## 1. Carryover Verification & Hardening Gates (Priority 0)

Before adding new features, close the real-world field gates from `v1.1.0`:

| Gate | What to verify on physical hardware (`CPH2569`+) | Exit criteria |
|---|---|---|
| **Natural 5G ↔ 4G transitions** | Real carrier fallback (`5G → 4G`), `Retry 5G` guide, `Stay on 4G` suppression, and stable recovery | Correct notification channels (`drops`, `recovery`), accurate incident timeline, no duplicate alerts |
| **Calls & Dual SIM** | Active voice call suppression + post-call grace window; switching active data SIM | No false drop during call; SIM switch resets baseline and records slot label cleanly |
| **Usage Access & Budgets** | Grant `GET_USAGE_STATS`, compare daily/monthly totals against Android Settings, trigger 80% & 100% alerts | Separate daily (`ID 3`) and monthly (`ID 6`) alerts; no duplicate alert in same cycle |
| **Overnight Doze & Battery** | 8+ hour screen-off monitoring run vs baseline night with monitoring OFF | `GuardService` recovers cleanly or records honest gap; battery delta documented |
| **Accessibility & CSV** | Full manual TalkBack traversal across Home, Activity, Settings, dialogs; save CSV via SAF | Zero unlabeled controls, proper heading order, valid UTF-8/CRLF CSV file |
| **In-app Updater (`AppUpdates`)** | Upgrade test from `v1.1.0 (9)` to a published `v1.2.0` GitHub release APK | SHA-256 + signing cert verified; rejection tested on bad hash/cert |

---

## 2. Collapsed "Network details" Panel on Home

Keep Home calm by keeping technical radio details **collapsed by default** inside the Connection card (one `Show network details` / `Hide network details` toggle):

- **Carrier & Data SIM:** Display carrier name and active data subscription slot (e.g., `SIM 1 · Jio`).
- **Radio & Override Detail:** Show exact Android-reported state (`5G SA`, `5G NSA reported`, `LTE / 4G`, `Offline`, or `Unavailable`) without claiming physical tower verification.
- **Signal Readings (Device-Dependent):** Read `SignalStrength` (`CellSignalStrengthNr` / `CellSignalStrengthLte`) for `RSRP` (dBm), `RSRQ` (dB), and `SINR` (dB) **only while expanded/foreground**, displaying `"Unavailable"` when Android or the modem omits them.
- **Roaming & Freshness:** Show factual roaming flag (`Home network` / `Roaming`) and last callback timestamp (`Updated 6 s ago` / `Stale`).

---

## 3. Richer Incident & Gap Inspection in Activity

Upgrade Activity history from flat event rows into clearer troubleshooting:

- **Grouped Incident Cards:** Link a `5G → 4G` drop, user response (`Retry 5G`, `Stay on 4G`, or `No action`), and `Recovered to 5G` (with total 4G duration) under one expandable incident summary while keeping raw events accessible.
- **Explicit Gap Reasons:** Label why observation stopped (`Stopped by user`, `System/Doze interruption`, `Phone rebooted`, `Clock adjusted`, `Permission revoked`).
- **Expanded Filters:** Filter Activity by `All`, `Switches & incidents`, `Monitoring gaps`, and `User actions` (no spinner flash on initial load).

---

## 4. Glanceable Home-Screen Widget (`AppWidgetProvider`)

Add a lightweight, warm-themed Android home-screen widget (supporting `2×1` and `4×1` sizes):

- **Honest States:** Distinctly display `5G · Monitoring`, `4G · Monitoring`, `Alerts paused`, `Monitoring stopped`, or `Stale` with the last observed timestamp.
- **Quick Actions:** One tap to open `5G Guard`, plus an optional quick `Pause 1 h` / `Resume` action when monitoring is active.
- **Zero Extra Background Polling:** Updated directly by `GuardService` on state transitions and periodic widget refresh only when placed.

---

## 5. Opt-In Outage & Roaming Alerts + Boot Clarity

All new alerts are **off by default** in Settings and respect quiet hours, snooze, and cooldowns:

- **Sustained Outage Alert (Opt-In):** Notify once when mobile/internet connectivity stays lost (`No internet` / `No signal`) longer than a user-selected delay (e.g., 30 s / 1 min / 5 min), plus optional recovery notice.
- **Roaming Reminder (Opt-In):** Notify once per roaming session when `ServiceState` / `TelephonyManager` reports `isNetworkRoaming == true`. Never estimate roaming charges or plan coverage.
- **Post-Reboot Transparency:** After `BOOT_COMPLETED`, record whether monitoring resumed automatically or needs user attention due to Android background/battery restrictions.

---

## 6. Bounded Diagnostics & Speed-Test Gate

- **Live Signal Trend (Foreground Only):** Optional in-dialog signal strength meter (`dBm` over the last 60 seconds while open) to help users check indoor reception without background polling.
- **Speed / Throughput Check Gate:** Keep `Speed test` clearly labeled `Unavailable · no reviewed server` until a reviewed, zero-tracking, rate-limited HTTPS test endpoint is approved. Only enable if it enforces a strict byte cap (e.g., `<= 5 MB`), warns before starting on cellular, and aborts cleanly on cancel or network switch.

---

## 7. Technical Guardrails

- **Database:** If grouped incident metadata or outage/roaming preferences require new columns, add an explicit SQLite migration (`v6 → v7`) with a populated-fixture test in `HistoryMigrationTest`.
- **Single Writer & Permissions:** Keep `GuardService` as the single SQLite writer; do not add new dangerous permissions (`ACCESS_FINE_LOCATION` remains **unrequested**).
- **Testing & Release Discipline:** Maintain 100% unit-test pass rate (`PolicyTest`, `HistoryMigrationTest`, `ActivityDataTest`, `UsageTest`, `CheckInActionTest`, `AppUpdatesTest`, `UiComponentsTest`, plus new widget/roaming/outage tests), `lintDebug` with 0 errors/warnings, and full Light/Dark/200% font/narrow/600dp+ verification before any `v1.2.0` tag.
