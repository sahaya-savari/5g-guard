# Changelog

All notable changes to **5G Guard** are documented here.

## [1.0.0] - 2026-12-06

- Published the first stable Android build with version code 6 for repository members.
- Added Android build checks for GitLab and release APK and bundle checks to GitHub CI.

## [0.5.0] - 2026-12-06

- Added verified GitHub Releases update checker (`Check for updates` and `Release history`) with SHA-256 digest and signing-certificate verification.
- Redesigned **Activity** (2×3 `Today` stat tiles, `Tools & export` card, `Recent changes` card) and **Settings** (scannable **Alerts**, **Automatic pause**, **Notifications & history**, **Updates**, and **About** cards with live subtitles and dividers).
- Added customizable **Quiet hours schedule** (`From time` / `To time` pickers) under **Automatic pause**.
- Added **No ads**, **No tracking**, **Open source** badges and plain-language promise labeling on Home and About, plus maintainer/project links.
- Fixed `Alert timing` Cancel navigation, cancelable update checks/downloads, and sticky `Back to Settings` on About.

## [0.4.0] - 2026-12-06

- Separated 4G check-in notification ID (`4`) from fallback/recovery alerts (`2`) and hardened UUID-bound notification actions across brief 5G flickers.
- Added observed connection durations and monitoring gaps to Activity (`ActivityData`, `History` v2 SQLite migration), RFC 4180 CSV escaping, and export field preview.
- Added 4-hour snooze, user-adjustable drop/recovery delays, `Test notification`, and cancellable `ConnectionCheck` with route-change detection.

## [0.3.0] - 2026-12-06

- Added **Network mode** shortcut to Android SIM/network preferences.
- Added **Data usage** (`Today` / `Billing cycle` via `NetworkStatsManager`), mobile data budgets with 80%/100% alerts, and Android data-limit shortcut.
- Added standalone **Settings → About** with offline Privacy Policy, Terms and Conditions, and MIT License.

## [0.2.0] - 2026-12-06

- Added one-time **4G check-in** notification (`I chose 4G` / `Keep alerts on`).
- Added user-triggered HTTPS `ConnectionCheck` and Quick Settings `GuardTile`.
- Adopted MIT License and cleaned up project documentation.

## [0.1.0] - 2026-12-05

- Initial native Android 17 (API 37, minSdk 31) Java build with `GuardService`, `Policy`, `History`, and Home, Activity, and Settings tabs.
