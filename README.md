# 5G Guard

5G Guard is a native Android utility that tells you when Android reports a sustained switch from 5G to 4G. The official app has no ads, paid features, accounts, or tracking. Monitoring and history stay on the device. An optional connection check sends three HTTPS HEAD requests to Google's connectivity check endpoint after you confirm. The endpoint receives normal request metadata such as your IP address.

- Android 12 or later. Build target Android 17.
- Pause or resume from the app or notification.
- Review, export, or clear local connection history.
- Open monitoring controls from the optional Quick Settings tile.
- View Android-reported mobile and Wi-Fi totals with optional Usage Access. Set a budget for warnings and open Android's settings for supported hard limits.
- Open offline privacy, terms, and license documents from Settings → About.

Open the project in Android Studio with SDK 37 installed, or use the commands in [Native Android delivery](NATIVE_ANDROID.md). The [redesign plan](OPEN_SOURCE_REDESIGN_PLAN.md) tracks the production release work and device checks.

Project code is available under the [MIT License](LICENSE). Third-party components retain their own terms.
