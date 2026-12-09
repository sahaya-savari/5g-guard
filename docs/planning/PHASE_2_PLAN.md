# 5G Guard v1.0.2: Phase 2 redesign and feature plan

Prepared 8 December 2026. Planning only; no release, push, or app implementation is implied.

## Goal and baseline

Redesign and reorganize the whole app for the proposed v1.0.2 release: Home, Activity, Settings, diagnostics, onboarding, permission explanations, and recovery journeys. Add useful features while preserving every existing capability, preference, and on-device history record. Help users notice sustained 5G fallback, retry 5G where technically authorized, understand their allowance, and trust the measurements.

Non-negotiable product promise: no ads, no tracking, no analytics or advertising SDKs, no sale or remote collection of personal data or test results. Local monitoring/history is user-controlled on-device processing, not remote collection. Internet tests necessarily exchange traffic with a server that can see the source IP; never describe that as anonymous or zero network exposure. Shipping a speed test requires verified infrastructure behavior, not just an open-source client.

The inspected source is native Android Java, minimum Android 12, version 1.0.0 (6). Remotes identify sahaya-savari/5g-guard on GitHub and GitLab. This is a source review, not a fresh device or release verification. Older planning files still refer to 0.5.0; reconcile those during release preparation without overwriting existing local edits.

Already present:
- Telephony callbacks, sustained fallback alerts, recovery preference, quiet hours, snooze, and call/Battery Saver suppression.
- Notification actions `I chose 4G` and `Keep alerts` with stale incident checks.
- SQLite connection observations, monitoring gaps, incident history, and CSV export.
- Optional Usage Access, mobile/Wi-Fi totals, daily/monthly mobile budgets, 80%/100% reminders.
- Grouped Settings, notification test, network settings shortcut, bounded HTTPS connection check, Quick Settings tile, and APK updater.

Phase 2 redesigns the experience around these foundations. Inventory all existing actions before implementation and maintain an old-to-new destination checklist. Proposed release version is 1.0.2; do not change build metadata until implementation/release work begins.

## 1. Notification sound and actions

### Sound
- Default to Android's notification sound. This avoids distributing someone else's audio.
- Offer Silent, system sound selection through Android channel settings, vibration where supported, and Test alert.
- Optional branded tone: create an original short chime, retain its source and authorship record, and explicitly license the audio for redistribution. Alternatively use a verified CC0 asset with its original source, license evidence, and asset hash in third-party notices. Free download alone is insufficient evidence.
- Keep foreground monitoring status silent; separate fallback, recovery, and budget channels only where users need separate controls.
- Respect channel mute, DND, quiet hours, and snooze. Do not bypass mute through media playback.
- Existing channel behavior belongs to the user. Open channel settings to change sound; do not repeatedly recreate channels to undo user preferences. Use stable sound URIs if bundling audio and verify upgrades.

### Fallback journey
1. Confirm Android reports sustained 4G using the configured delay; ignore brief flicker and suppress ineligible alerts.
2. Show `Android reports 4G` with two actions: `Retry 5G` and `Stay on 4G`. Replace the redundant `Keep alerting` choice; continued monitoring is the normal behavior.
3. `Stay on 4G` preserves the existing intentional-4G capability: suppress reminders for this incident while monitoring/history continue. Reset after stable 5G recovery or data-SIM change; provide Resume alerts. It acknowledges the present network; it does not silently force LTE-only mode.
4. `Retry 5G` requests the actual automatic preferred-mode cycle in section 2, not merely a settings shortcut. If authorized execution is unavailable, explicitly explain that and offer `Open network settings`; never silently substitute a shortcut for an automatic attempt. After an attempt, continue monitoring and eligible reminders if 4G persists. Proposed reminder default: at most once per 5 minutes, configurable, respecting quiet hours and snooze. Suppress duplicates during an active attempt and revalidate the incident before each action.
5. Notification body opens incident details, retry availability, last result, elapsed fallback time, and snooze. Keep two primary notification actions readable.
6. Stable recovery closes the incident, logs the return, clears stale fallback notifications, and optionally alerts once.

Acceptance: locked screen, denied permission, muted channel, repeated taps, old notification after recovery/SIM change/restart, DND, quiet hours, and notification dismissal cannot corrupt state or restart monitoring unexpectedly.

## 2. Retry 5G: requested automatic cycle and feasibility gate

The requested sequence is:
`5G/4G/3G preferred -> 4G/3G -> 5G/4G/3G preferred`.

This changes the allowed/preferred network mode. It differs from a phone falling back to LTE while 5G is still allowed. A normal installed Android app cannot perform this sequence using the restricted telephony setter; it requires MODIFY_PHONE_STATE or carrier privileges. Ordinary Phone permission is insufficient. Returning to a 5G-preferred mode also cannot guarantee 5G service.

### Requested automatic behavior
- One deliberate tap on `Retry 5G` performs `5G/4G/3G -> 4G/3G -> 5G/4G/3G` on the active data SIM when a tested, authorized integration supports it. This is a temporary preferred-mode cycle, not an NR-only lock and not just opening settings.
- Establish capability before offering automatic execution. Prototype system/carrier privileges and separately evaluate explicitly enabled root or ADB/Shizuku access; none is assumed available. Do not ask for privileged setup as ordinary onboarding.
- Read and persist the original allowed-network configuration and target SIM before any write. Require a supported initial configuration and restore that exact original configuration rather than hard-coding obsolete modes or changing carrier restrictions.
- Execute one serialized attempt with bounded waits and verification after each step. Prevent repeated taps, loops, and background retries. Skip active calls and abort safely on SIM changes, revoked access, or service loss.
- Restore the original configuration after cancellation, timeout, crash/restart where the integration permits recovery, and partial failure. Persist a recovery journal before modification. If restoration cannot be verified, show a prominent manual recovery path and do not retry automatically. A prototype that cannot restore reliably fails the shipping gate.
- Log command requested, applied/verified mode changes, restoration result, and observed radio outcome separately. A successful command is not proof of recovered 5G.
- Result states: `5G reported again`, `Retry completed; still reporting 4G`, `Retry unavailable on this phone`, or `Could not restore network preference; open settings`.

### Standard-access fallback, explicitly labeled
- Where automatic mode changes are unavailable, show `Automatic retry requires supported privileged access` and a separate `Open network settings` action. Preserve this useful fallback without calling it automatic execution.
- Show the manual sequence, ask the user to choose the correct data SIM, and open the narrowest supported system settings intent with a general network-settings fallback.
- Explain that changing modes can briefly interrupt data; avoid directing a reset during an active call.
- Temporarily suppress repetitive prompts during the guided attempt while retaining observations.
- On return, resume observation and report `Android reports 5G`, `Still reporting 4G`, or `Status unavailable`; timeout cleanly without inventing success.
- Record `Recovery guide opened` as an app action. Do not record the preferred-mode sequence as observed unless it can actually be read reliably on that device. A settings visit does not prove the user changed anything.

### Delivery decision
Automatic Retry 5G is an explicit requested feature with a feasibility gate, not a claim that it is already possible. Bridge installation alone does not guarantee access. Advance only after a physical-device prototype proves authorization, correct SIM targeting, restoration after failure, and distribution suitability. If it fails, document the blocker and ship only the honestly labeled manual fallback; do not mark automatic retry complete. Do not use accessibility-driven settings automation to simulate privileged API support.

### 5G-only mode and phone calls
The quoted warning from other apps describes a real risk, but is not universal. NR-only mode can prevent ordinary incoming/outgoing calls when the device/carrier needs LTE fallback for voice; supported VoNR on 5G standalone can carry calls over 5G. NSA also relies on LTE infrastructure. Availability depends on device, provisioning, carrier, coverage, and roaming.

Do not make NR-only locking a default v1.0.2 feature. Retry 5G ends in the original automatic/preferred configuration with fallback available. This reduces the risk introduced by permanently forcing NR-only, but does not guarantee uninterrupted calls while changing modes. Existing network-settings access remains. If advanced mode guidance is retained, explain call/data risks and how to return to Automatic. Test normal incoming/outgoing calls before and after retry on supported devices; do not place test calls to emergency numbers or claim emergency-call reliability from normal-call testing.

## 3. Activity: charts, complete transitions, and budgets

### Proposed screen order
1. Today / 7 days / Billing cycle selector, measured period, and last refresh.
2. Mobile data used and remaining budget with a progress bar.
3. Daily mobile/Wi-Fi usage bars; accessible values available in a list.
4. Donut chart for observed connection time: reported 5G, 4G, other cellular, Wi-Fi, offline, unknown, and monitoring gaps. Label this `Observed connection time`, not data usage. Distinguish unknown while monitoring from periods with no monitoring.
5. Recent activity timeline with filters: All, Network changes, Alerts, User actions, Monitoring.

### Timeline changes
- Log both directions: 5G -> 4G and 4G -> 5G, plus relevant other-network, Wi-Fi, offline, SIM, monitoring start/stop, and gap events.
- Separate raw/debounced connection transitions from sustained alert incidents. Recovery appears even when recovery notifications are disabled.
- Store structured event type, timestamp, old/new reported state, active subscription reference where available, observation source, and linked incident ID; do not depend on parsing display strings.
- Keep radio report, default internet transport, and configured preferred mode as separate concepts. Wi-Fi can carry traffic while cellular still reports 5G.
- Filter duplicate callback reports. Retain short transitions in detailed history only if useful; do not notify on every flicker.
- Example: `10:02 reported 5G -> 4G`; `10:03 recovery guide opened`; `10:04 reported 4G -> 5G`. The app must not fabricate the user's unseen preferred-mode changes.

### Data accuracy and limits
- Retain Android-reported mobile/Wi-Fi totals as the primary accounting view. Missing or denied access is unavailable, never zero.
- Use historical Android usage queries for day bars; radio history alone cannot reconstruct past byte usage.
- Standard Phase 2 budget: total mobile data, e.g. 1 GB/day, with 50% optional and 80%/100% default warnings. Define decimal GB/MB clearly and offer billing-cycle reset day.
- Android usage reporting and background execution can delay alerts. The current source checks budgets every 15 minutes while monitoring; show this limitation. Evaluate supported usage-threshold callbacks before increasing polling.
- Persist delivery state per budget, period, and threshold. Handle jumping across thresholds, edits, restart, revoked access, midnight, timezone changes, and short months without duplicate alerts.
- Separate exact 4G/5G byte limits are not a standard-release promise. Aggregate mobile totals plus radio labels do not establish the carrier's 4G quota or unlimited-5G entitlement. NSA display information can indicate 5G capability without proving all bytes traveled over NR.
- Optional later experiment: attribute counter deltas to observed radio intervals, explicitly labeled estimates, with unclassified bytes at transitions/gaps/SIM or route ambiguity. Never present these as carrier billing or use them for an exact hard limit.
- Open Android data-limit settings for supported system-enforced mobile limits. App budgets warn; they do not block data or guarantee prevention of charges.

Acceptance: compare matched periods with Android Settings; test dual SIM, Wi-Fi/mobile changes, VPN, hotspot accounting, counter resets, unavailable historical bins, missing access, and no monitoring. Validate export and migration from the existing database without deleting history or preferences.

## 4. Whole-app redesign: preserve and organize every option

### App-wide information architecture
- Home: clear reported network and active transport, monitoring/permission freshness, one start/stop control, compact budget summary, and contextual Retry 5G. Keep detailed metrics behind an expandable panel.
- Activity: the usage/charts/timeline layout in section 3, with complete bidirectional changes and clear accounting labels.
- Settings: category navigation below, with summaries and focused subpages instead of a long page of controls.
- Tools: a consistent destination reachable from Home and Activity for Speed test, Live traffic, Connection check, streaming guide, and data calculator. Keep the existing three main tabs unless user testing demonstrates a better structure.
- Onboarding and help: explain the app's value, request permissions only at the relevant feature, and distinguish ordinary monitoring from optional privileged retry setup.
- Shared design: consistent type, spacing, colors, cards, button hierarchy, empty/loading/error/stale states, and accessible charts. Review splash, navigation, dialogs, notifications, and About as part of the redesign.
- Every existing feature needs a documented destination, retained behavior, and regression check. No deletion disguised as simplification; preserve updater, tile, export, connection check, pauses, legal pages, and all current preferences.

Use a short category list with summaries, then focused subpages. Keep the existing three main tabs and every current setting.

| Category | Contents |
|---|---|
| Monitoring | Status, start/stop, intentional 4G behavior, permissions, reliability help, tile help |
| Alerts & sounds | Check-in, fallback/recovery timing, reminder interval, recovery notification, tone, vibration, test, Android channels |
| Quiet hours & pauses | Schedule, snooze, call suppression, Battery Saver suppression |
| Data & budgets | Usage Access, daily/monthly allowance, thresholds, reset date, Android hard-limit shortcut |
| History & privacy | Retention, export, clear activity, local data explanation |
| About & updates | Version, updater, changelog, support, source, privacy, terms, license and asset credits |

Show current values on rows, consistent spacing, accessible headings, persistent subpage Back navigation, and explicit confirmation for deletion. Before changing layout, inventory every existing row and map it to a destination so no option disappears. Keep dangerous actions separated from routine controls. Verify small screens, dark theme, TalkBack, 200% text, and scroll-position restoration. Screenshots are needed during implementation to confirm the visual outcome; source grouping alone is not visual verification.

## 5. Speed, streaming, and useful extra features

### Distinguish three tools
- `Live traffic`: observed current transfer rate, not maximum connection capacity. Refresh only while the relevant screen is visible; verify counter scope and mark unavailable or combined-interface readings.
- `Connection check`: retain the existing bounded HEAD-request diagnostic. Its request duration is a connectivity measurement, not a download-speed test or pure radio latency.
- `Speed test`: a planned v1.0.2 feature, not merely a later idea. Measure download, upload, request round-trip latency, and jitter using an audited engine and controlled endpoints. Show data/time budgets before starting, cancellation, bytes consumed, route, server, and timestamp. Never run automatically in the background. Privacy and measurement gates below are mandatory.

### Open-source engine and server selection
- Evaluate self-hosted LibreSpeed as a candidate, not an automatic winner. Review its Android client and server code, maintenance, license obligations, measurement implementation, and reproducible integration before selection. Keep the app's MIT code and third-party license obligations clearly distinguished.
- Open source alone does not guarantee privacy: the public LibreSpeed service documents collection of test information. Do not embed its public website or select arbitrary community servers under a no-collection promise.
- Preferred design: audited client with project-controlled self-hosted endpoint(s), no telemetry/results upload, IP/ISP/geolocation lookups, share-result services, analytics, ads, remote fonts, tracking cookies, persistent identifiers, or unnecessary third-party requests. Disable features in code/configuration and verify their absence in captured traffic.
- Server, reverse proxy, CDN, hosting platform, crash reporting, and application logs must be reviewed together. Disable request/access logs containing IPs, result storage, and persistent request-level data; ensure the host does not retain equivalent data outside app control. Use only non-identifying aggregate operational counters if needed and document them.
- A server necessarily processes IP and test traffic transiently to respond. Explain this accurately: no tracking and no retained personal/test data, not invisibility from the server or ISP. If a provider's retention cannot be verified, it fails the endpoint gate; do not quietly relax the user's privacy requirement.
- Keep results on the phone only; make local history optional, clearable, and exportable through an explicit user action. Do not send carrier, SIM identifiers, device IDs, local history, or budget settings to the endpoint.
- Select the engine through a written comparison of privacy, license fit, Android support, throughput accuracy, infrastructure cost, and maintenance. No provider subscription, hosting purchase, or deployment is authorized by this plan. If suitable infrastructure is unavailable, show the feature as unavailable rather than using an unreviewed public server.

### Accuracy and data-cost gate
- Use monotonic timing, a documented warm-up, appropriately sized payloads, cache prevention, verified response sizes, and a documented connection/concurrency strategy. Separate download/upload phases. Label HTTPS request latency as such; do not call it pure radio ping or claim packet loss without a method that measures it.
- Offer a small-data quick estimate and a fuller test with explicit hard byte/time caps. Count both download and upload toward the cap; show transfer progress. Stop at the cap or cancellation and report `sample too short` when fast 5G cannot be assessed credibly within the allowance.
- Avoid claiming 100% accurate speed: results represent this route/server/time and can be limited by server capacity, congestion, VPN, phone temperature, or radio conditions. Detect route/SIM changes and invalidate mixed results.
- Validate on controlled bandwidth-limited links and physical Wi-Fi/4G/5G devices against an independent tool under comparable conditions. Define acceptable tolerance and methodology before testing; include slow links and high-speed cases where caps prevent convergence.
- Verify endpoint capacity, cancellation, timeout, unavailable server, TLS errors, backgrounding, data cap enforcement, repeated runs, and measured byte counts. Provide manual server choice only among audited endpoints; no silent third-party failover.

### Privacy release proof
- Inspect dependency tree and packaged APK for analytics/ad SDKs; audit permissions and all outbound domains.
- Capture traffic for launch, passive monitoring, retry, usage display, diagnostics, updates, and a speed test. Verify no history/results/identifiers are uploaded and monitoring remains local.
- Review server/host retention configuration and inspect stored data after tests. Check that telemetry, results databases, ISP enrichment, and access logs remain disabled after deployment/restart.
- Reconcile existing Google connectivity checks and GitHub update checks with the promise: disclose third-party IP exposure and request triggers; make external requests user-controlled and review/replace endpoints that conflict with the no-retention requirement. Do not claim whole-app zero collection while ignoring these existing paths.
- Publish plain-language privacy wording matching verified behavior. If any requirement is unverified, record it as a release blocker, not a completed privacy guarantee.

### Streaming guide
- Provide source-linked guidance with provider and review date. Netflix currently recommends stable 3 Mbps for 720p, 5 Mbps for 1080p, and 15 Mbps for 4K. These are service recommendations, not guarantees or universal rules.
- Show `likely suitable` only from a relevant recent throughput test; a 5G icon or successful HEAD request is insufficient evidence.
- Add an optional data calculator using a user-selected bitrate: decimal GB/hour = Mbps * 0.45. Example: a constant 5 Mbps stream uses approximately 2.25 GB/hour, before overhead. Actual adaptive video consumption varies and must not be inferred from the provider's minimum speed recommendation.
- Display quality, bitrate assumption, estimated time remaining in the allowance, and uncertainty together.

### Priority extras
First: active data SIM, carrier where exposed, last-observed time, monitoring gaps, and permission health. Next: optional outage/roaming alerts with cooldown. Later: widget and signal diagnostics after physical-device validation. Do not crowd Home with every metric.

## 6. Battery, permissions, privacy, and advantage

### Battery and data cost
- Monitoring should use telephony/connectivity callbacks and local storage, without continuous pings, speed tests, GPS, or a permanent wake lock. Review the existing 30-second observation heartbeat and 15-minute budget check for unnecessary work; measure before changing them.
- Provisional goal: no more than 1 percentage point additional battery loss over an 8-hour screen-off run compared with monitoring off under matched conditions. This is a target to validate, not a promised result or reliable single-run measurement.
- Test off/on runs at least three times on two phones: stable 5G, repeated fallback, Wi-Fi, dual SIM, and Battery Saver. Keep charging, screen use, signal conditions, and installed build recorded. Use batterystats/Perfetto where available alongside coarse battery percentages; report variability.
- Measure app CPU, wakeups, foreground uptime, storage writes, and UID network bytes. Explain that the modem/weak signal and the app's monitoring overhead are different costs.
- Add an honest Diagnostics page: monitoring uptime, gaps, last usage refresh, diagnostic/test bytes where measurable, and an Android battery-settings shortcut. Do not claim a precise live app battery-drain percentage without evidence.
- Passive monitoring should make no app-originated internet requests. Connection tests, speed tests, and update checks are separate network operations; disclose endpoints and triggers. No packet-content inspection is needed.

### Permission explanation
| Access | Purpose | When requested / denial behavior |
|---|---|---|
| Phone / READ_PHONE_STATE | Supported telephony information and data-SIM call suppression | Explain before starting monitoring; show unsupported monitoring state if denied |
| Notifications / POST_NOTIFICATIONS on Android 13+ | Visible fallback, recovery, and budget alerts | Request with monitoring setup; expose blocked-alert state and Android settings |
| Usage Access / PACKAGE_USAGE_STATS app-op | Device-wide mobile/Wi-Fi totals and budgets | Only when enabling usage features; monitoring remains independently usable |
| ACCESS_NETWORK_STATE | Observe internet transport/connectivity | Manifest permission; no runtime prompt |
| Foreground service + special-use declaration | User-started background monitoring with visible controls | Show ongoing status; validate Android execution rules and store declarations |
| INTERNET | Explicit diagnostics, updates, and user-started speed tests | No runtime prompt; disclose actual network behavior |
| REQUEST_INSTALL_PACKAGES | User-confirmed APK update on direct-distribution builds | Special access only when installing an update; omit from store variant where inappropriate |
| Android document picker | User-selected CSV destination | No broad file/storage permission needed |

No location, contacts, SMS, microphone, VPN, accessibility service, or root is required for ordinary monitoring, usage, and speed tests. Automatic Retry 5G may need separately enabled privileged access and must show that distinction clearly. Reassess permissions only when a feature demonstrably needs them. Explain OEM background restrictions through targeted help rather than demanding every exemption upfront.

### Product value
Position the app as a quiet fallback-awareness and data-budget companion: sustained alerts, user intent handling, guided recovery, complete local history, and transparent limitations. Preserve free/open-source/no-ads/no-accounts positioning and verify it against the final shipped build. Do not market a speed booster, guaranteed 5G lock, carrier billing monitor, or battery saver. Comparative superiority over other apps needs a separate feature review; it is not established by this plan.

## 7. Implementation sequence and release gates

| Milestone | Deliverables | Exit evidence |
|---|---|---|
| A. Baseline and feasibility | Inventory existing behavior/options, reproduce requested issues, verify APIs on a physical phone, agree data labels | Recorded baseline; no unsupported switching or quota claims |
| B. Alert logic and Retry 5G | Reminder policy, sound controls, Retry 5G / Stay on 4G actions, automatic-cycle feasibility prototype and explicit manual fallback | State-machine tests; verified SIM targeting/restoration; real fallback/recovery, calls and notification checks; automatic capability honestly marked |
| C. History and accounting | Structured bidirectional transitions, migration, usage periods, budget edge cases | Migration preservation, matched Android totals, both-direction events, restart tests |
| D. Whole-app redesign | Home, Activity, Settings, Tools, onboarding, dialogs, shared visual system, charts and value summaries | Device screenshots across journeys, TalkBack, large text, complete feature/option mapping |
| E. Private speed test and streaming tools | Audited engine/endpoints, download/upload/latency/jitter, live traffic, connection check, reviewed guidance and calculator | Accuracy comparison, license review, traffic/server-retention audit, cancellation, route changes and hard data caps |
| F. Efficiency and release | Battery profiling, permission journeys, signed upgrade, docs and asset notices | Build/lint/tests, physical journeys, retained history/preferences and verified artifact |

Target v1.0.2 scope: A-F, including whole-app redesign and a real privacy-reviewed speed test. Do not silently defer the speed test or remove existing features to meet a date. Automatic Retry 5G remains conditional on demonstrated privileges and restoration safety; report feasibility before treating it as deliverable. Widget and extra signal diagnostics can follow separately. This is the second major product phase; it does not renumber the older roadmap's phases 4-8. Increment versionCode above all shipped builds when preparing the release.

Implementation areas: GuardService.java and Policy.java for alerts/observation; History.java and ActivityData.java for structured events and charts; Usage.java for accounting; MainActivity.java for navigation and presentation. Extract focused helpers where needed rather than growing the activity further. Preserve existing preference keys and migrate database schema transactionally. Update tests around real behavior and failure cases.

Release checks must include natural 5G -> 4G -> 5G, the manual mode sequence, no 5G coverage, calls, Wi-Fi, dual SIM, screen off, process death, reboot behavior, notification/phone/usage revocation, budget boundary crossing, muted channels, old notification actions, CSV, and signed upgrade retention. Mark unsupported/untested devices explicitly. Do not publish or push as part of planning.

## Sources reviewed

- Android restricted network setter: https://developer.android.com/reference/android/telephony/TelephonyManager#setAllowedNetworkTypesForReason(int,long)
- Android-reported display information and NSA semantics: https://developer.android.com/reference/android/telephony/TelephonyDisplayInfo
- Usage APIs and access requirements: https://developer.android.com/reference/android/app/usage/NetworkStatsManager
- Notification channels and user-controlled sound: https://developer.android.com/develop/ui/compose/notifications/channels
- Netflix speed guidance: https://help.netflix.com/en/node/306
- LibreSpeed engine and configuration: https://github.com/librespeed/speedtest and https://github.com/librespeed/speedtest/blob/master/doc.md
- LibreSpeed Android integration: https://github.com/librespeed/speedtest-android/blob/master/doc.md
- Public LibreSpeed service privacy (not a recommended endpoint): https://librespeed.org/
- VoNR and LTE fallback calling architecture: https://www.ericsson.com/497b8c/assets/local/core-network/guides/5g-voice.pdf

Source guidance was checked while preparing this plan. Implementation must recheck SDK, target-Android, device, and distribution requirements at delivery time.
