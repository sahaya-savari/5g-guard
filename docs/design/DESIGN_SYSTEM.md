# 5G Guard Design System

5G Guard uses a lightweight native Android Views design system inspired by Android 17 and Material 3 Expressive, built on `ThemePalette`, `UiComponents`, `Charts`, and `res/values/dimens.xml` without external UI frameworks.

## 1. Color Roles (`ThemePalette`)

- **Base & Surface Hierarchy:** `paper` (base canvas), `surface` (elevated card/sheet), `surfaceContainer` (grouped controls and navigation surfaces), `hairline` (subtle 1dp dividers and outlined button strokes).
- **Primary & Expressive Tonal Containers:** `accent` / `onAccent` (Filled primary actions and active headlines), `primaryContainer` / `onPrimaryContainer` (Material 3 active navigation pill indicator and Filled Tonal secondary actions).
- **Typography Ink:** `ink` (high-contrast primary text), `muted` (secondary descriptions, captions, units).
- **Semantic Status:** `ok` (validated/active), `warning` (80% budget threshold / stale caution), `error` / `errorContainer` (exceeded / attention required). Ordinary `4G / LTE` never uses error red.
- **Themes:** Light, Dark, Follow System, and Android 12+ Dynamic Color (`system_neutral*`, `system_accent1*`).

## 2. Typography (`UiComponents.typeface`)

- Uses platform `Roboto` (`/system/fonts/Roboto-Regular.ttf`) with Android's `sans-serif` system fallback for Tamil (`ta`) and Hindi (`hi`) script shaping.
- **Weights:** `400` (body/captions), `500` (emphasized controls/button labels), `600` (screen & section headings >= 20sp).
- **Accessibility:** All text scales cleanly across `100%`, `115%`, `130%`, `150%`, and `200%` font scales with multi-line wrapping and zero forced single-line truncation on important labels.

## 3. Spacing & Shape Tokens (`dimens.xml`)

- **Spacing:** `4dp`, `8dp` (`item_spacing`), `12dp`, `16dp` (`page_padding`, `card_padding`, `section_spacing`), `20dp`, `24dp`, `32dp`.
- **Shapes:** `20dp` (`card_radius`) for cards and dialogs, `12dp` (`control_radius`) for buttons and segmented tracks, `999dp` pill shape for navigation active indicators and status badges.
- **Touch Targets:** Minimum `48dp` (`minimum_touch_target`) on all interactive controls, rows, switches, and navigation items.

## 4. Adaptive Navigation & Edge-to-Edge

- **Edge-to-Edge:** Transparent status and navigation bars with `WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()` so content and search inputs remain safely inset across gesture nav, 3-button nav, cutouts, and IME keyboards.
- **Adaptive Breakpoints:**
  - `screenWidthDp < 600`: 3-destination Bottom Navigation Bar (`Home`, `Activity`, `Settings`) with Material 3 pill active indicator.
  - `screenWidthDp >= 600`: Left Navigation Rail (`84dp`) alongside centered `640dp`-max readable content column.
  - Tool Grids: 1 column (`<320dp` or `fontScale > 1.3`), 2 columns (`320..599dp`), 3 columns (`>=600dp`).

## 5. Button & Surface Hierarchy

1. **Filled Button (`accent` / `onAccent`):** Primary screen CTA (`Start monitoring`, `Run speed test`).
2. **Filled Tonal Button (`primaryContainer` / `onPrimaryContainer`):** Key secondary actions (`Pause`, `Show network details`, `All tools & advanced`).
3. **Outlined Button (`surface` + `1dp hairline`):** Optional tools, filters, and CSV exports.
4. **Restrained Motion:** `LayoutTransition` on content containers is enabled only when `KEY_REDUCED_MOTION` is false.
