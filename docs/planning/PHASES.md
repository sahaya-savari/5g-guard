# 5G Guard roadmap

Planning baseline on 6 December 2026. The current Android build is 0.5.0. This roadmap tracks what exists, what needs verification, and what comes next. The official app stays free and MIT licensed, with no ads, payments, accounts, or tracking.

## Current baseline

- **Monitoring and alerts.** Native foreground monitoring, one-time 4G check-in, snooze, manual 4G mode, adjustable delays, quiet hours, recovery, and a test notification.
- **Activity and tools.** Observed connection time and monitoring gaps, a migrated SQLite history, CSV export preview, data budgets, network settings shortcuts, a connection check, and a Quick Settings tile.
- **App experience.** Updated 5G splash, three tabs, grouped Settings, and an About page with offline privacy, terms, license, and project links.
- **Release groundwork.** MIT and contributor docs, GitHub CI, external signing configuration, unsigned release builds, and device smoke tests. Repo visibility remains private where configured. The in-app updater has been checked against the unavailable-release state.

## Next phases

| Phase | Status | Scope | Exit evidence |
|---|---|---|---|
| **4. Open-source release setup** | Mostly complete | Review source and asset rights, keep CI and contributor docs current, and prepare the repository for public access when authorized. | Fresh clone builds from the README, GitHub Actions passes, and the source review is complete before visibility changes. |
| **5. First production release** | In progress | Use the production signing key, sign and verify release artifacts, test a signed upgrade with retained history, and complete physical-device checks. | A signed APK installs and upgrades in place, hashes and signer match, and the release notes link to the matching source tag. |
| **6. Connection details and history** | Planned | Add a collapsed Network details panel for carrier, active data SIM, supported signal readings, and freshness. Make incident and gap details easier to inspect in Activity. | Supported readings are tested by device and unavailable values are clearly marked. Home remains easy to scan with details collapsed. |
| **7. Optional network alerts and widget** | Planned | Add opt-in outage and roaming reminders and a glanceable home-screen widget with the last update time. | Alerts respect quiet hours and cooldown. The widget distinguishes live, paused, stale, and stopped states. |
| **8. Diagnostics experiments** | Explore after release | Test a signal finder and a bounded throughput check. Explore better usage estimates where Android exposes sufficient evidence. | Device tests demonstrate useful readings, a visible data and time budget, and honest handling of ambiguous or missing measurements. |

## Release checks still open

- Observe a real 5G → 4G fallback and stable return. Check the one-time prompt through brief flicker, both notification actions, and recovery.
- Verify the 80% and 100% usage notifications, duplicate suppression, and behavior after changing the budget. Compare totals against Android over matched periods.
- Confirm dual SIM, screen-off operation, interruption recovery, and battery overhead. Finish manual TalkBack traversal and saved CSV verification.
- Test a signed in-app upgrade using a compatible published artifact. Validate checksum rejection, signer mismatch, install cancellation, and data preservation.
- Prepare a Play distribution build with Play-managed updates and complete the applicable store declarations. Keep GitHub direct APK distribution on its own verified signing and update channel.

Keep the release checks ahead of new feature work. Detailed acceptance criteria remain in the [production redesign plan](OPEN_SOURCE_REDESIGN_PLAN.md) and [release instructions](../NATIVE_ANDROID.md).
