# 5G Guard v2.0.0 - UI/UX Repair, Discoverability & Network Safety Report

## 1. Screens & Components Repaired

- **Activity Segmented Tabs (`MainActivity.sectionChoices`, `UiComponents.shouldUseScrollableTabs`)**:
  - **Issue**: 4 equal-width tabs (`Overview`, `Usage`, `Incidents`, `Speed tests`) wrapped mid-word (`Overvie/w`, `Incident/s`) on standard 360-411dp phones.
  - **Repair**: Enforced `setSingleLine(true)`, `setMaxLines(1)`, equal tab heights (`-1`), auto-scrolling `HorizontalScrollView` via `shouldUseScrollableTabs`, and concise `Speed` tab label while retaining `Speed-test history` heading.
- **Home Feature Discoverability (`MainActivity.buildTools`)**:
  - **Issue**: `App-wise usage` and `Speed test` required navigating into `Activity` or `Connection check`.
  - **Repair**: Surfaced `App usage & budgets`, `Speed test`, `Network mode & 5G guide`, and `Connection & data tools` directly in Home's `Essential shortcuts` grid.
- **Safe 5G Only & `*#*#4636#*#*` Guide (`NetworkModeGuide.java`)**:
  - Added prominent `Important: Advanced network settings` warning gate *before* showing NR Only / `*#*#4636#*#*` instructions.
  - Added 7-step illustrated offline tutorial, Copy `*#*#4636#*#*` button, safe `ACTION_DIAL` launcher (never `ACTION_CALL`), optional user-entered original-mode reminder note, and `Restore normal network mode` troubleshooting guide.
- **Visualizations & Math (`StabilityAnalytics.java`, `Charts.java`)**:
  - Separated `mobileFiveGSharePercent` (`5G` / `5G+4G+Other cellular`) from total `fiveGSharePercent` (`5G` / `observed`).
  - Updated 24-hour hourly fallback heatmap to distinguish `Observed, 0 fallbacks` (teal) from `Not monitored` (hairline).
  - Enforced non-zero DL/UL byte validation and single-active-test guard in `LibreSpeedHttpEngine` / `MainActivity`.
- **About, Help, Contribute & Sponsor (`AboutAndHelp.java`, `.github/FUNDING.yml`)**:
  - Grouped About screen with app icon, package `versionName`/`versionCode`, offline 18-item FAQ, `Contribute to 5G Guard`, verified optional `Support 5G Guard` (`https://github.com/sponsors/sahaya-savari`, HTTP 200 verified), and updated offline `privacy.txt` & `terms.txt`.

## 2. Publication Hold & Versioning Strategy

- Remote `v2.0.0` tag already exists on GitHub/GitLab from `f086ade` (where the GitHub Release workflow failed due to missing `GUARD_KEYSTORE_BASE64` secret).
- **Recommended safe release strategy**: Once physical-device verification completes and `GUARD_KEYSTORE_BASE64` is configured in GitHub Secrets, either publish **v2.0.1 (`versionCode 12`)** as a clean new tag (never force-moving an existing public tag) or manually upload the signed `v2.0.0` assets if you choose to keep `v2.0.0`.
- Website download links were restored to `v1.0.0` until `v2.0.0`/`v2.0.1` assets are actually published.
