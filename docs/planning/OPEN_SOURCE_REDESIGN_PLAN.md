# 5G Guard production redesign plan

See [PHASES.md](PHASES.md) for the current status and upcoming phases. The requirements and acceptance criteria below remain the design reference.

This is the proposed Android 1.0 scope. It builds on the native prototype and expands the [network feature plan](NETWORK_FEATURE_PLAN.md). The current APK demonstrates the foreground monitor and basic screens. Device behavior and release gates below determine readiness.

## Product promise

5G Guard tells you which connection Android reports, what changed, and what you can do about it. It is free to install and use, with no ads, purchases, subscriptions, accounts, analytics, or tracking SDKs. Every feature is available to everyone. Monitoring, alerts, help, and history work offline. Optional connection tests run only when requested.

## The production feature set

| Feature | What the user gets | Acceptance for 1.0 |
|---|---|---|
| Live connection | At a glance, see the internet route and the reported cellular state | Wi-Fi, validated mobile internet, offline, captive portal, VPN, unknown, and stale observations have distinct wording where detectable |
| 4G check-in | One actionable prompt after a sustained switch | “I chose 4G” silences this incident, “Keep alerts on” clears the question, and ignoring it creates no repeat prompt |
| Recovery | Optional notice once reported 5G stabilizes | One recovery per incident, with configurable delivery using system notification controls |
| Incident timeline | See when a connection changed, how long it stayed there, and which alerts were paused | Include unknown endings and monitoring gaps, group flapping, and preserve history through upgrades |
| Connection check | Check whether requests to a known endpoint succeed and how long they take | User initiated, cancellable, bounded by bytes and time, with endpoint and method shown. Label the result as request latency |
| Quick Settings tile | Reach the monitor quickly from the shade | Show running or stopped and open the relevant control when Android requires an app screen |
| Local summary | See observed time on 5G, 4G, Wi-Fi, and unknown | Show the observed duration next to percentages and exclude unobserved time |
| Permission recovery | Understand why an alert or reading is missing | Explain denied phone access, muted notifications, unsupported hardware, and service interruptions with a relevant action |
| Local data controls | Export or clear your history | Preview export fields, use Android's document picker, and preserve preferences when clearing events |
| About and privacy | Inspect the source, build version, and permissions | Include source links, licensing, limitations, and a plain-language privacy statement |

### Additional utility after the core is stable

- **Roaming change notice.** Tell users when Android reports roaming, with a shortcut to network settings. Carrier plan coverage stays a separate question.
- **Network details.** Offer supported signal readings with units, a SIM label, and evidence freshness. Keep detailed readings behind an expandable panel.
- **Outage alerts.** Optional sustained loss and recovery alerts with separate settings and cooldown. Distinguish local connectivity from a test endpoint outage.
- **Home-screen widget.** Show the last observed status with a timestamp and an explicit paused or stopped state.
- **Download check and usage estimates.** Gate both on measured utility. A download test needs a visible data budget. Usage estimates need counter validation on dual SIM, VPN, tethering, and mixed LTE/NR. Carrier billing totals and 5G byte attribution remain outside the promise.

## Interaction design

**Home** starts with one line such as “5G reported · Monitoring on.” The connection card pairs a status label with its relevant action. The first control starts or stops monitoring. The second opens Pause alerts. Show Check connection below the main controls. Link to network settings when the current state gives a reason to go there.

**Activity** opens on Today. Show time observed, a compact connection summary, and a readable timeline. Expand incidents to see duration, recovery, and why an alert was suppressed. Use an empty state on first run and a visible gap when monitoring did not cover the entire day.

**Settings** groups Alerts, Monitoring, Data and privacy, and About. Include a test notification so people can check sound and visibility. Offer manual 4G mode, timed snooze, quiet hours, optional recovery, and a simple delay control. Use Android notification channels for user-controlled sound.

**Visual style** uses the existing ivory, graphite, and burnt-orange 5G identity. Use system fonts, high-contrast light and dark palettes, consistent spacing, and responsive layouts. Status pairs text with shape or icon. Verify TalkBack, large fonts, landscape, small screens, and system navigation insets. Keep focused controls stable as live status changes.

**First run** opens directly to Home. Ask for phone access and notifications when enabling monitoring, with a short reason for each. If notifications are blocked, show the limitation next to monitoring status. The user can pause or stop from the ongoing notification.

## Make the 4G check-in worth using

1. Establish a stable 5G baseline on the active data SIM before treating 4G as a drop.
2. Use the existing five-second drop and ten-second recovery defaults. Preview user-adjusted timing in Settings.
3. Record one incident and expose two actions in the notification. Bind action IDs to that incident so an old notification cannot change a new one.
4. Manual confirmation mutes the active incident until stable 5G returns. A Home override resumes normal alert policy. A separate manual pause still works before someone changes network mode.
5. Respect Wi-Fi, call suppression when observable, quiet hours, and snooze. During quiet hours, log eligible incidents silently. A SIM change, uncertain route, or restart invalidates old baselines.
6. Verify intentional switches and natural fallback on the connected Android phone before treating the journey as passed. “User confirmed” and “cause unknown” remain separate history states.

## Architecture and data

- Build on the current native Android project. Keep the foreground service authoritative for radio observations, policy, timers, and notification actions. Keep the UI subscribed to typed state with a lifecycle-aware listener. Adopt UI tooling only if it helps the redesign and keeps the build maintainable.
- Model radio evidence, internet route, observation freshness, service lifecycle, and alert policy independently. Public radio and carrier display labels describe observed evidence. They cannot identify which radio carried each byte.
- Keep one SQLite owner and perform disk work off the main thread. Extend the current schema with incident IDs, start and end times, suppression reason, and observation gaps. Add and test an upgrade migration from the current APK.
- Use monotonic time for debounce and elapsed durations. Store UTC event times and define local-day behavior for timezone and clock changes.
- Keep a default 30-day retention window. Let users delete history and export it on demand. Add retention alternatives only after migration and deletion are verified.
- Create a small diagnostics module that can run only a user-initiated HTTPS test. Use a documented endpoint with an explicit byte and time budget. Explain that it receives ordinary request metadata. Reject untrusted endpoint inputs and avoid collecting URLs or identifiers from other apps.
- Resolve toolchain warnings before the release candidate. Verify both the minimum supported Android version and Android 17 with the chosen SDK and Gradle plugin pair.

## Open-source and privacy commitments

- Use MIT for project code. Review contributor rights and dependency licenses before public distribution. Document icon, screenshot, documentation, and font rights separately. [Project license](../../LICENSE)
- Prepare a public-facing README, LICENSE, dependency notices where applicable, CONTRIBUTING, SECURITY, changelog, and templates for bugs and device compatibility. Explain how to build with stock Android tools and how to run checks.
- Review tracked files and Git history for secrets, private logs, personal paths or identifiers, and artwork provenance before changing repository visibility. Use GitHub as the proposed canonical repository and GitLab as its mirror. Publication follows the owner's explicit authorization for public visibility.
- Publish source tags with versioned release notes and signed artifacts or checksums. Record source commit, toolchain versions, build instructions, and signing ownership. Document how to verify that a build corresponds to a tag. Claim reproducibility only after independent builds verify it.
- Keep permissions narrow. Start with phone access, notifications, network state, and the justified foreground service. Add internet access for the optional connection check. Handle unsupported radio fields without widening access solely to fill the UI.
- Store history on device. Exclude sensitive data from diagnostics, logs, and exports by default. Publish a privacy statement describing each permission, local retention, deletion, and the optional check endpoint. Use synthetic examples for bug reports.
- Consider Play, direct signed APKs, and an open-source app catalog as separate distribution channels. Verify each channel's eligibility, release rules, signing, and upgrade paths before promising availability. Users receive the same features across supported channels.

## Delivery and acceptance

| Phase | Deliverable | Exit evidence |
|---|---|---|
| 1. Monitoring reliability | Typed state, incident lifecycle, check-in actions, quiet recovery, permission handling | Policy tests and device results for no false alert on startup, one prompt, intentional mute, no retroactive alert, and stable recovery |
| 2. UI and history | Redesigned Home, Activity, Settings, accessible layout, and a migrated timeline | Device screenshots, complete critical journeys, data-preserving upgrade, large text, and TalkBack verification |
| 3. Daily tools | Quick Settings tile, bounded check, help, export, and privacy controls | Offline journeys, timeout and cancellation checks, and evidence that diagnostics run only after user action |
| 4. Public source preparation | License and provenance review, contributor docs, CI, privacy copy, and tagged release workflow | A fresh clone builds from the docs and passes checks. No signing material is tracked |
| 5. Release verification | Signed candidate, device matrix, permission and policy documentation, release notes | Install and upgrade the exact signed candidate, record its hash, verify critical journeys and battery results, and resolve release blockers |

### Required physical device scenarios

Test reported 5G and LTE on the connected phone. Record both manual switching and an unprompted fallback where practical. Cover sustained and brief drops, notification actions after screen lock, swipe-away, restart, permission revocation, muted channels, airplane mode, cellular disabled, no SIM, dual SIM data changes, Wi-Fi with and without valid internet, calls, VPN, Battery Saver, timezone shifts, and an upgrade preserving history. Compare monitoring battery use with a matched idle baseline. Use emulators for UI and deterministic policy fixtures. Mark untested hardware cases explicitly.

### Release handoff

The release candidate needs a passed build and lint run, reproducible setup instructions, a signed APK and distribution bundle where required, a device test report, accessible screenshots, privacy disclosures, and a documented foreground-service justification. Keep supported-device limitations visible in the app and release notes. Any missing critical device or signing evidence leaves the build in testing.
