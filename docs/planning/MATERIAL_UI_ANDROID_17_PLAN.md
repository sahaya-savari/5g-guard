# 5G Guard Material UI and Android 17 implementation plan

Approved direction: native Java Android Views, Material styling, all existing features retained.
Local candidate: 1.1.0/code 9; package com.guard5g; min SDK 31; target/compile SDK 37; Java 17.

## References
- https://opensourceui.in/components - recreate useful component patterns natively, not React/WebView.
- https://code.tutsplus.com/ui-kits-for-beautiful-mobile-apps--cms-27779a - inspiration only; no unlicensed premium assets/code.
- User screenshot - compact grouped surfaces, rounded daily bars and clear metrics; retain Android interaction conventions.
- https://developer.android.com/about/versions/17/behavior-changes-17

## Shared design and restored warm theme
Centralize light/dark tokens in `res/values/colors.xml` and `res/values-night/colors.xml` and remove wallpaper/system-accent overrides. Preserve system light/dark selection and user font settings across Home, Activity, Settings, charts, dialogs, switches, tabs, splash backgrounds, and navigation:

| Token | Light | Dark |
|---|---|---|
| Background | `#F3EEE4` | `#171815` |
| Surface | `#FFFAF1` | `#252720` |
| Primary text | `#21231F` | `#F4EFE5` |
| Supporting text | `#575950` | `#C0BCB0` |
| Accent | `#AD351C` | `#FFAC91` |
| Text on accent | `#FFFFFF` | `#2B0C04` |

System sans-serif, 28sp screen titles, 20sp sections, 32sp key metric, 16sp body and 14sp support. 16dp page horizontal padding, 20dp cards, 12dp controls and at least 48dp touch targets. Scalable wrapping text, native feedback, meaningful loading/empty/error/permission states. Use the warm accent for usage bars and selected controls. Connection categories retain distinguishable colors and text labels. Keep missing data, monitoring gaps, and measured zero visually distinct. No color-only meaning or fabricated zeros.
Reusable UI building blocks live under `ui`; preserve the Java service/data interfaces, preference keys, SQLite schema, request limits, permissions and signing identity. Runtime dependencies stay unchanged.

## Home
Home content order:
1. Connection status and data SIM.
2. Monitoring and pause controls (Start/Stop and Pause/Resume).
3. Usage/budget summary linking to Activity Usage.
4. Complete **Tools** collection, directly visible without collapsing/expanding “Quick tools” or “All tools”.

Nine tools in four groups, reusing existing tool handlers:
- Connection: Live traffic, Connection check, Network mode, Monitoring diagnostics.
- Planning: Streaming guide, Data calculator.
- Data: Data usage and budgets, Export activity.
- Availability: Speed test (with “Unavailable” clearly stated; tapping explains the limitation).

Square-style tool tiles:
- 2 columns on standard phones (`>= 320dp` content width), 3 columns when content width reaches `600dp`, and 1 column below `320dp` content width or above `130%` font scaling.
- Each tile has an icon (excluded from TalkBack), short title, and concise supporting text; 12dp corners, subtle border, native ripple/focus, minimum height 136dp (growing as text wraps without clipping), equal height per row, 8dp between tiles, 16dp between tool groups, and one accessible action per tile.
- Restoring an older saved Activity “Tools” destination (`activitySection == 2`) redirects cleanly to Home at its Tools heading.

Privacy/open-source information remains in About. Remove artificial splash delay.

## Activity
Secondary sections: **Overview / Usage** (two compact equal-width segments with 4dp internal padding, no external gaps, 48dp+ touch targets, horizontal scrolling at large font sizes). Restored scroll state per destination.
Period selector: **Today / 7 days / Billing cycle** (equal widths when labels fit, horizontal scrolling at large font sizes).
Page rhythm: 8dp between section and period selectors, 12dp between selectors and first card, 12dp between content cards, 16dp page horizontal padding. Bottom navigation uses equal-width items without separate raised backgrounds or oversized pill styling.

### Overview
Today / 7 days / Billing cycle controls. Observed time, 5G share (observed denominator only), and gaps. Stacked connection chart with legend and expandable text details; gaps remain separate. Respect clock-adjustment semantics. Recent activity displays five newest events across the existing 30-day window independent of chart period. Compact rows open full event metadata. More than five events shows View all activity; five or fewer omits the action. No stored history is deleted or truncated.
All activity uses date grouping, existing filters, first 20 matches, then Load more activity in batches of 20 within the existing 30-day/up-to-200-record limit. Filter changes reset the displayed count. Back returns to the original Overview scroll. Export opens the shared CSV preview/save flow.

### Usage
Period controls affect both totals and daily chart: one daily bucket for Today, seven for 7 days, all cycle days for Billing cycle. Rounded mobile/Wi-Fi bars using the warm accent, horizontal scrolling, tap details, expandable text table. Missing values remain unavailable and visually distinct from measured zero. Explain Android-reported/carrier limits. Daily/monthly budget progress shows used/limit and actual percentage; drawn progress capped at 100. No budget shows setup action. Permission-off card has one Enable Usage Access action. Edit budgets and Android data-limit shortcuts remain reachable. Budgets are reminders, not hard limits.

## Settings
Landing page has six compact categories with saved-state summaries and dedicated subpages:
Monitoring (status, permissions, tile, background help); Alerts and sounds (fallback/recovery, timing, reminders, test alert, Android channel controls); Quiet hours and pauses (schedule, calls, battery); Data and budgets (Usage Access, totals, budgets/reset, Android limit); History and privacy (export, privacy/disclosures, confirmed clear); About and updates (version, manual update, releases, privacy/terms/license/project/contribute). Preserve every previous control and default. Back restores parent scroll. Switch rows must not double toggle or duplicate accessibility actions.

## Dialogs and lifecycle
Shared native styling for recovery, permission, calculator, budget, tools, export and update flows. Persistent field labels and units. Clear stale calculator estimates on edits/invalid input. Blank budget fields disable budgets. Preserve manual Retry 5G and Stay on 4G suppression, request cancellation, update staging and repeated notification intent handling. Speed-test endpoint remains blocked. Respect disabled animations; no continuously animated decoration.

## Verification and delivery
Preserve the dirty worktree. Build v1.1.0/code 9 with the same production signing identity.
Run tests, lint, debug/release APK, signed AAB and diff check. Test emulator layouts at narrow phone width, standard phone width, and 600dp content width; verify light/dark, landscape, and 200% text. Verify all nine Home tools, both Activity sections, saved-route fallback, Settings shortcuts, history pagination, chart details, Back/scroll restoration, touch targets, contrast, and selected-state accessibility.
While the physical phone is disconnected, label physical installation and device checks pending. Deliver APK/AAB, signer, hashes, screenshots, and updated verification report. No publish, push, tag, visibility change, purchases, backend, accounts, ads or analytics.
