# Prebuild readiness and iOS without a physical iPhone

Date: 5 December 2026

## What can proceed now

- Shared Flutter UI, models, fixtures, accessibility checks, and automated policy tests can be developed on Windows.
- Original launcher artwork, splash marks, interface SVGs, and design tokens are prepared under `assets/`.
- Android native implementation and emulator checks can proceed after the toolchain is verified.
- Simulated network fixtures must be clearly labeled test data and must not appear as real radio observations in production.

## iOS validation without an iPhone

Use a Mac with supported Xcode/iOS Simulator, or a macOS CI runner. A physical iPhone is not required to compile a simulator app. A macOS runner can also compile an unsigned device build; signed distribution additionally requires Apple signing/provisioning and the appropriate developer membership.

Planned checks once an iOS project exists:

```text
flutter analyze
flutter test
flutter build ios --simulator
flutter build ios --release --no-codesign
# Execute integration tests on a selected booted iOS Simulator.
# Signed IPA export is a separate, configured release check.
```

Use simulator fixtures for route changes, unknown cellular data, permission outcomes, errors, and foreground/background UI state. Check native Swift compilation and plugin compatibility on macOS for each relevant change. Test small and large iPhone layouts, dark/light mode, large text, and VoiceOver support.

Passing these checks is evidence of compilation and simulated behavior, not proof of real 5G/4G monitoring. Physical iPhone radio transitions, carrier differences, actual energy consumption, and real-world background behavior remain pending until a device is available. A borrowed device or authorized tester can supply that evidence later; no need to purchase an iPhone just to start.

No workflow guarantees zero errors. Keep build failures distinct from runtime defects and unavailable hardware validation. Do not show a release-ready claim while required device evidence is missing.

## Local toolchain check

`flutter doctor -v` completed on 5 December 2026: Flutter 3.47.7/Dart 3.13.5 and Android SDK 36.1.0 were detected. Android build readiness is blocked by Flutter's existing configured JDK path pointing to an unavailable temporary Java installation. Select a persistent compatible JDK and rerun the check before the first Android build. No global Flutter settings were changed during asset preparation. No physical mobile device was detected by Flutter; Windows and browsers were available. iOS compilation was not run on this Windows host.

Asset validation passed: all generated PNGs decode, all SVGs parse, and the iOS launcher PNG sources are opaque RGB. Launcher mask and native splash integration testing remains pending project scaffolding.

## Preparation boundary

This preparation adds assets and documentation. It does not scaffold the application, create a remote CI account, upload code, spend cloud credits, submit a store build, or claim an iOS build has passed.

## Sources

- [Flutter iOS setup](https://docs.flutter.dev/platform-integration/ios/setup): Xcode and simulator/device development requirements.
- [Apple: simulated versus physical devices](https://help.apple.com/simulator/mac/current/en.lproj/devb0244142d.html): hardware and API differences require device-specific validation.
