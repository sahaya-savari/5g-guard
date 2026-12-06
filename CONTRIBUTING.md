# Contributing to 5G Guard

Thank you for helping improve **5G Guard**. The official app is free, open-source under the [MIT License](LICENSE), and has no ads, payments, accounts, or tracking SDKs.

## Scope & Principles

- Keep monitoring, history, and alerts **local-first** and offline-capable.
- Do not introduce advertising SDKs, analytics, user tracking, or hidden/private Android telephony APIs.
- Keep permissions narrow (`READ_PHONE_STATE`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `INTERNET` for user-triggered checks, `PACKAGE_USAGE_STATS` for optional Usage Access, and `REQUEST_INSTALL_PACKAGES` for verified self-updates).
- Preserve existing user history and preferences across app upgrades.

## Building Locally

1. Install **JDK 17 or a compatible Android Studio JBR**, Android SDK 37 (`platforms;android-37.0`), and Build Tools 36.0.0.
2. Run unit tests, build, and lint:
   ```bash
   ./gradlew test lintDebug assembleDebug
   ```
3. On Windows PowerShell, see [NATIVE_ANDROID.md](docs/NATIVE_ANDROID.md) for `JAVA_HOME` and `ANDROID_HOME` setup.

## Pull Requests

- Keep changes focused and include unit tests in `app/src/test/java/com/guard5g/` for policy, history, usage, or update logic.
- Verify `./gradlew test lintDebug assembleDebug` passes with 0 errors before submitting.
- Never commit keystores, `keystore.properties`, `local.properties`, APKs, AABs, or personal device logs.
- Use synthetic/redacted data in bug reports and screenshots.
