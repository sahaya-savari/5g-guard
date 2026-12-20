# Product

<!-- impeccable:product-schema 1 -->

## Platform

adaptive

## Users

Everyday Android 5G users who want simple, reliable alerts when their phone drops from 5G to 4G and clear mobile/Wi-Fi data tracking without learning radio jargon. Power users are a secondary audience who dig into stability analytics, signal metrics (`RSRP`/`RSRQ`/`SINR`), diagnostics, backups, and on-demand speed tests.

## Product Purpose

5G Guard helps Android 12+ users know when Android reports a sustained switch from 5G to 4G, inspect network stability and incident timelines, track app-wise mobile and Wi-Fi usage with budget reminders, and keep all monitoring history on the device.

## Positioning

Local-first, open-source (MIT) Android network monitoring with zero ads, zero tracking SDKs, zero accounts, and honest disclosure of Android platform limits (no fake "force 5G", no carrier billing claims, and no silent background speed tests).

## Operating Context

- Native Android 12+ (API 31–37) Java/Views application (`com.guard5g`), with English, Tamil (`ta`), and Hindi (`hi`) localization, Light/Dark/System themes, optional Dynamic Color, home-screen widget, and Quick Settings tile.
- Companion static HTML/CSS/JS website (`website/`) hosted on GitHub Pages with download verification, features, FAQ, privacy, terms, MIT license, and project/support pages.

## Capabilities and Constraints

- Preserve native Java/Views architecture, `com.guard5g` package identity, existing signing certificate, database/backup compatibility, and all six supported mobile plan types.
- Passive monitoring runs locally without internet requests; external traffic happens only on user-initiated connection checks, update checks, or speed tests (20 MB / 100 MB / 300 MB caps).
- Android restricts programmatic preferred-network mode writes to system/carrier apps; 5G Guard keeps network-mode switching as an honest manual guide.
- Usage totals rely on Android `NetworkStatsManager` (UID-based estimates that may differ from carrier billing). Budgets send reminders and do not block traffic.
- Do not fabricate testimonials, benchmarks, coverage claims, or unsupported hardware capabilities.

## Brand Commitments

- Name: **5G Guard** (maintained by Sahaya Savari F under the MIT License).
- Voice: plain, honest, calm, and transparent about Android limitations and estimates.
- Website visual identity: warm paper/terracotta editorial palette (`website/styles.css`); Android app: Material 3–inspired adaptive Views with progressive disclosure.

## Evidence on Hand

- Production and controlled QA screenshots in `website/assets/screenshots/` (WebP) and verification logs under `verification/`.
- Signed release metadata in `release-metadata.json` and checksums in `dist/SHA256SUMS.txt`.
- No beginner usability study has been conducted; do not invent user quotes or ratings.

## Product Principles

1. **Powerful inside, simple outside:** show everyday essentials by default and tuck advanced diagnostics and metrics behind clear progressive disclosure.
2. **Privacy-first by default:** keep history, budgets, and observations on-device with no ads, accounts, or analytics SDKs.
3. **Honest about platform limits:** distinguish Android-reported state, estimates, and user-initiated actions; never promise impossible capabilities like forcing 5G.
4. **Accessible and inclusive:** maintain readable typography, 48 dp / 44 px targets, keyboard navigation, large-text support, and English/Tamil/Hindi clarity.

## Accessibility & Inclusion

- Supports large font scales (including 200% text), landscape layouts, reduced motion, visible keyboard focus, high contrast (`≥4.5:1` body, `≥3:1` large text), and English, Tamil (`ta`), and Hindi (`hi`) languages.
