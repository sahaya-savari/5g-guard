# 5G Guard v2.0.2 - Physical Device Acceptance Checklist

Use this single consolidated checklist when your physical Android device (such as OnePlus CPH2569, plus any Android 12 / API 31 device if available) is connected via ADB or ready for in-place acceptance testing of the `v2.0.2` (`versionCode 13`) release candidate.

> Do NOT install `.qa` test builds on your personal phone. Install only the signed production `com.guard5g` candidate (`dist/5g-guard.apk`, SHA-256 `1bca89142e48088004cc00ae55771a2651ff4b34cdd5fa5897dde8fe867c9882`) over existing data.

## Pre-Install & Compatibility

1. Confirm device connection (`adb devices -l`) and preserve all existing personal data, history, and preferences.
2. Record existing `com.guard5g` database counts, preferences, and app budgets before upgrading.
3. Install `dist/5g-guard.apk` in-place (`adb install -r dist/5g-guard.apk`) and verify `versionCode=13`, `versionName=2.0.2`, matching signing certificate `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`, and a single production launcher icon.
4. Launch 5G Guard and confirm all prior history, budgets, SIM labels, speed-test records, and preferences migrated intact with zero crashes.

## Real 5G / 4G Monitoring & Notifications

5. Start monitoring and verify ongoing status notification shows localized status without OEM suppression issues.
6. Observe real NR SA / NR NSA / LTE states and verify live RSRP, RSRQ, SINR, band/EARFCN/NRARFCN, and live DL/UL traffic updates when expanding Network Details.
7. Move between 5G and 4G (or run safe signal degradation indoors/outdoors) to confirm sustained fallback alert, recovery alert, and Pause / Stop notification actions.
8. Verify screen-off monitoring reliability and battery drain over a realistic period, plus dual-SIM selector behavior (if dual-SIM is active).

## Application-Wise Usage, Budgets & Analytics

9. Grant / confirm Usage Access and open **Activity -> Usage**; test Combined, Mobile, and Wi-Fi filters, Today / 7 days / Billing cycle ranges, search, empty search, sort order, and Show System Apps toggle.
10. Open an individual app detail sheet (including any configured app budget and verified UID identity badge), edit/remove a budget, and inspect foreground/background + RX/TX breakdowns.
11. Open **Activity -> Overview** and **Activity -> Incidents**; confirm charts render accurately across date/SIM filters and expanded incident timelines match logged events.
12. Test CSV export and confirm exported cells safely escape values starting with whitespace + `=`, `+`, `-`, or `@`.

## Speed Test & Diagnostics

13. Open **Activity -> Speed** and run a real LibreSpeed test on Wi-Fi or mobile data: verify live progress, latency/jitter/DL/UL persistence in history, and custom server URL entry validation.
14. Start a second speed test and tap Cancel mid-transfer; confirm immediate cancellation with no leftover active connection or partial false record.
15. Open Connection Check, Monitoring Diagnostics, Data Calculator, and Streaming Guide; verify accurate live connectivity checks and network guidance (including safe `*#*#4636#*#*` guide disclosure).

## Widgets, Quick Settings, Backup, Localization & Accessibility

16. Place or refresh the home screen widget (`5G Guard`) while monitoring is **stopped** and while **running**: tap Toggle on the widget when stopped and verify clean toggle start without `ForegroundServiceDidNotStartInTimeException`.
17. Toggle the **5G Guard** Quick Settings tile in `en`, `ta`, and `hi` system locales and verify localized state labels and service start/stop behavior.
18. Export a `v2` JSON backup via SAF (`BackupController`), verify file creation, and test Safe Preview / Merge (do NOT run destructive replace against personal history without keeping an independent backup copy).
19. Verify localized UI, notifications, dialogs, widget, and error messages in English, Tamil (`ta`), and Hindi (`hi`).
20. Test Light, Dark, and Dynamic (Material You) themes, portrait and landscape orientation, and 200% font scale readability without clipped text or overlapping tabs.
21. Verify TalkBack focus order, content descriptions, and keyboard/touch navigation on primary screens and dialogs.

## Security, Updater & Android 12 Compatibility

22. Confirm `Check for updates` queries GitHub Releases cleanly and prompts / verifies cleanly when a newer release exists (or reports up to date on `2.0.2`).
23. Verify zero unexpected network connections, zero leaked logs/secrets in `adb logcat`, and normal OEM battery optimization exemption prompt behavior.
24. If an Android 12 (API 31) physical device is available, confirm notification permissionless startup, dynamic-color fallback, widget, and Quick Settings compatibility on API 31 (API 31 emulator image is not installed locally).
