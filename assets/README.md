# Prebuild visual assets

Custom graphite 5G lettering and two burnt-orange framing corners on warm ivory form the launcher icon. No third-party artwork or fonts are bundled. These are editable project assets, not final store approval or trademark clearance.

- `brand/`: SVG masters and initial light/dark design tokens.
- `icons/`: original 24-unit outline SVGs, using `currentColor`. Apply meaningful labels at the consuming control; decorative SVGs should not be separately announced.
- `launcher/`: opaque 1024px master, iOS size sources, Android legacy icons, adaptive foreground/background/monochrome artwork, and Play artwork.
- `splash/`: transparent dark/light launch marks; integrate with native launch-screen configuration during scaffolding.
- `preview/brand-sheet.png`: size comparison.

Regenerate with `python tools/generate_assets.py` (Pillow required). Vector and raster geometry are defined in that script. The launcher, adaptive, monochrome and splash variants share the same vector geometry. The earlier ImageGen exploration is retained as reference in `brand/launcher-artwork.png`.

Use the supplied warm ivory background with the graphite and burnt-orange mark. Do not pre-round launcher artwork; platform masks supply the silhouette. Keep adaptive foreground at its supplied padding and validate circular, squircle, and other masks after integration. Android monochrome and notification artwork use white alpha shapes, not a colored square. Notification artwork is a source: generate/test density-specific small-icon resources before shipping.

iOS PNGs are opaque RGB. Generate the exact Xcode asset catalog required by the selected deployment targets during project creation; this folder is source artwork, not an integrated `AppIcon.appiconset`. New OS-specific icon appearance variants require separate validation.

Mint is an accent on dark surfaces. Use the darker light-theme action token for controls on white. Verify final component text/icon contrast and disabled states; palette selection alone does not establish accessibility compliance.

No illustrations, photos, marketing screenshots, custom fonts, or sound files are necessary for MVP. Use system fonts and system notification sounds initially. Actual app screenshots must come from the implemented app.
