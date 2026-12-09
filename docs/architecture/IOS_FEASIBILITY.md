# iOS Companion Application Feasibility Evaluation

## 1. Summary

An iOS companion application is **not** a blocker for the Android v2.0.0 release. This document evaluates technical feasibility on iOS without fabricating Android feature parity.

## 2. Platform Limitations on iOS

- **CoreTelephony**: `CTTelephonyNetworkInfo` exposes `serviceCurrentRadioAccessTechnology` (e.g. `CTRadioAccessTechnologyNR`, `CTRadioAccessTechnologyNRNSA`, `CTRadioAccessTechnologyLTE`), which reflects iOS-reported radio access technology while the app is active. Carrier name properties are deprecated/redacted on modern iOS versions (`CTCarrier` returns placeholders on iOS 16+).
- **Background Execution**: iOS does not permit an Android-style persistent foreground service for continuous passive cellular radio monitoring. `BGAppRefreshTask` and `BGProcessingTask` are system-scheduled, opportunistic, and cannot guarantee timely 5G-to-4G fallback notifications within 5-15 seconds.
- **Signal Strength (RSRP/RSRQ/SINR)**: Public iOS SDKs do **not** expose cell signal dBm values to third-party App Store applications.
- **Application-wise Usage**: iOS provides no public API equivalent to Android's `NetworkStatsManager` for per-app mobile/Wi-Fi byte breakdown.
- **Network Mode Shortcut**: Third-party iOS apps cannot open deep cellular 5G/4G mode settings directly or toggle preferred radio modes.

## 3. Feasible iOS Scope (Future)

- Foreground-only Swift / SwiftUI network inspector (`NWPathMonitor` + `CTTelephonyNetworkInfo`).
- User-initiated LibreSpeed-compatible HTTPS speed testing and local result history.
- Manual connection diagnostics and data calculator.

## 4. Prerequisites

- macOS host with Xcode 16+, Apple Developer account, and physical iOS test hardware (5G-capable iPhone).
