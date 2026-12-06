# 5G Guard network controls, usage, and About plan

Keep the three existing tabs. Add **Network mode** under Home’s Connection tools, **Data usage** inside Activity, and **About** immediately after **On-device history** in Settings. The official app remains free, with no ads, payments, accounts, or tracking.

## 1. Network mode controls

The [5G Only listing](https://5g-only.en.uptodown.com/android) describes manual access to network modes. Use that as a feature reference. Build an original 5G Guard screen that shows the currently observed connection, the active data SIM when available, and a clear way to open Android’s network preference screen.

- **Open network settings** is the primary action. Use Android’s documented settings destinations and fall back to general network settings when an OEM does not expose a narrower screen.
- Explain the choices the phone may offer. Prefer **Automatic** for everyday use. Allow the user to select available 5G or LTE preferences in Android. Where the system exposes an advanced mode such as NR Only, explain that availability and service behavior depend on the device and carrier. Include how to return to Automatic since an unavailable forced mode can leave a phone without ordinary mobile service.
- An optional **Pause alerts before switching** action reuses the existing intentional 4G flow. On return, distinguish the observed connection from the configured preferred mode. Display the preferred mode only where reliably readable.
- Direct radio changes require privileged access or carrier privileges. Ship the supported system settings path. Evaluate any manufacturer-specific shortcut separately on actual hardware before exposing it. [Android telephony API](https://developer.android.com/reference/android/telephony/TelephonyManager#setAllowedNetworkTypesForReason(int,long)) · [Android settings actions](https://developer.android.com/reference/android/provider/Settings)

**Acceptance:** Verify the path and recovery steps on the connected phone, then verify a second OEM and Android 17. Test dual SIM, absent settings targets, and whether the one-time 4G check-in behaves correctly after a manual switch.

## 2. Data usage monitor and limiter

Add one card under Activity with a **Today / Billing cycle** selector, separate mobile and Wi-Fi totals where supported, the last refresh time, and a budget bar when configured. Keep per-app breakdown as a later opt-in enhancement.

1. **Validate the totals.** Prototype Android's network usage APIs. Request Usage Access only if the chosen device-wide query needs it and only after the user enables the feature. Handle denial, revocation, stale results, and unavailable counters. State when the mobile total covers all SIMs rather than a specific plan. Never infer an exact 4G/5G byte split from radio labels. [Android network stats API](https://developer.android.com/reference/android/app/usage/NetworkStatsManager)
2. **Ship data budgets.** Support a daily allowance or monthly reset day. Show units, reset date, and the measured period. Offer optional one-time warnings at 80% and 100%. Save threshold delivery per cycle, suppress duplicates after restart, and explain that alerts may follow delayed usage updates.
3. **Offer a system limit shortcut.** Label the 5G Guard control **Data budget** and the separate action **Open Android data limit settings**. Where Android exposes a system limit, the user sets and controls it there. If only general network settings resolve, provide instructions. Keep VPN-based blocking outside this release scope.

**Acceptance:** Compare readings against Android’s own usage display over the same period. Exercise downloads, Wi-Fi, multiple SIMs, hotspot, VPN, usage access denial, billing month boundaries, clock and timezone changes, skipped thresholds, and restarts. Verify that clearing connection history does not silently clear budgets or alter Android's usage totals. Show unavailable readings as unavailable.

## 3. About after On-device history

Provide a compact About section with the app version and these rows. Keep legal text readable offline and route external links through the browser.

| Row | Contents |
|---|---|
| Privacy policy | Phone and notification permissions, optional Usage Access, on-device history and retention, export and deletion, and the connection check endpoint and request metadata |
| Terms and conditions | Scope of the utility, supported controls, measurement limitations, and how to reach the maintainer. Use versioned terms and review the final wording for distribution |
| Open-source details | MIT text for project code, component and asset notices as applicable, GitHub and GitLab links with visibility verified before promising public access |
| Version and support | App version/build, changelog, known device limitations, and support or bug report link |

**Acceptance:** Verify placement directly after On-device history, offline reading, large text, TalkBack, dark theme, back navigation, source-link access, and policy wording that matches the installed app. Keep the packaged copies aligned with the public versions when published.

## Delivery order

1. Build and test About and Network mode. These can ship independently of usage permissions.
2. Run the usage API experiment on physical hardware. Ship the usage card and budget reminders when totals and permissions behave predictably.
3. Verify the system limit shortcut and the manual-switch alert journey, then rebuild and run app upgrade, signing, and release checks from the production plan.
