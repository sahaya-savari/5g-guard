# Device & Android Compatibility

- **Minimum SDK**: Android 12 (API 31) - required for `TelephonyCallback`.
- **Compile / Target SDK**: Android 17 (API 37).
- **Verified Emulator**: `Medium_Phone_API_37.0` (Android 17 emulator) - UI launch, navigation, theme/persistence, and DB instrumentation checks.
- **Physical Device Target**: `CPH2569` (Android 15) - scheduled for consolidated Stage 3 real-device verification.
- **Known Hardware/Carrier Limitations**:
  - Dual-SIM live slot switching requires physical hardware with 2 active SIMs.
  - Roaming alerts require an active roaming carrier state.
  - Usage Access app-wise stats require manual grant in Android Settings.
