# 5G Guard — Complete Product Requirements and Delivery Plan

**Native Android revision.** The active implementation uses native Android Java, platform views, and one Android SQLite owner. The Flutter bridge and iOS phases below remain historical planning context. See [Native Android delivery](NATIVE_ANDROID.md) for current scope, SDK choices, and verification.

Version: 1.0  
Date: 5 December 2026  
Status: Planning baseline; implementation and device validation have not started.  
Workspace: `D:\5g app`  
Working name: 5G Guard; confirm name availability before publishing.

## 1. Product purpose

Help people notice an unexpected change from 5G to 4G, particularly when they have unlimited 5G benefits and a limited 4G allowance. Make monitoring easy to understand, easy to pause, and quiet when an alert would be unhelpful.

The app informs users; it cannot guarantee their carrier's billing treatment, prevent all chargeable traffic, strengthen a radio signal, or force a network technology.

### Product principles

- Simple outside: three tabs, one clear status, and two primary controls.
- Reliable before extensive: prioritize detection, lifecycle behavior, and alert quality.
- Modern through typography, spacing, motion, and responsiveness; avoid decorative clutter.
- Explain uncertainty rather than displaying invented precision.
- Local first, no mandatory account, and optional permissions requested in context.
- Preserve user preferences and history through upgrades.
- Match each platform's actual capabilities instead of promising feature parity.

## 2. Users and jobs

| User | Job to accomplish | Successful outcome |
|---|---|---|
| Limited 4G allowance user | Notice unexpected fallback during mobile use | Receives one useful alert and can pause heavy activity |
| Gamer or streamer | Understand connection changes | Sees a clear incident and optional recovery alert |
| Person choosing 4G | Continue using 4G without interruption | Can pause alerts in one action |
| Hotspot or remote-work user | Understand connection reliability | Can monitor a session without misleading throughput promises |
| Everyday user | Check connectivity without technical expertise | Understands Home without opening radio details |
| Enthusiast | Inspect available radio evidence | Can expand details and export supported observations |

## 3. Scope and priorities

P0 means required for the first Android release. P1 means subsequent validated enhancement. P2 means exploratory or later.

| Capability | Priority | Delivery rule |
|---|---|---|
| Android cellular status and active data SIM tracking | P0 | Public APIs; explicit uncertainty |
| Foreground monitoring and live notification | P0 | User initiated; platform and policy compliant |
| Sustained 5G-to-4G alert | P0 | Debounce, cooldown, and suppression |
| Manual intentional 4G mode and timed snooze | P0 | Available from app and notification |
| Wi-Fi and optional call/battery suppression | P0 | Capability-aware behavior |
| Local incident timeline and monitoring coverage | P0 | Include observation gaps |
| Onboarding, permissions, light/dark themes, accessibility | P0 | Complete real-device journeys |
| Network settings shortcut | P0 | Supported destination with fallback |
| Quiet hours and optional recovery alert | P0 | Respect OS notification controls |
| Quick Settings tile | P1 | After core lifecycle validation |
| Connection quality check | P1 | User initiated, bounded data consumption |
| Estimated mobile usage and allowance warnings | P1 | Feasibility gate; no billing guarantee |
| Widget, voice alerts, notification styles | P1 | No extra Home clutter |
| iOS companion | Separate release gate | Foreground checks and useful diagnostics |
| Overlay, app watchlist, local coverage notes | P2 | Separate opt-ins and battery/privacy review |
| Wearable app, advanced reports | P2 | Notification mirroring first where available |

### Explicit exclusions

- Forced 5G, automatic airplane-mode toggling, root requirements, or private API workarounds.
- A universal claim of detecting actual NR traffic or “fake 5G.”
- Automatic blocking of other apps' downloads or guaranteed data-cap protection.
- An iOS PiP window used as a background-execution workaround.
- Always-on speed tests, mandatory login, advertising SDKs, or a cloud backend in MVP.
- AI diagnosis of congestion or radio faults without evidence. Initial troubleshooting is explainable rules.

## 4. Feasibility corrections and capability contract

The earlier conversation is product input, not a verified technical specification. These corrections take precedence over its stronger claims.

### Android

- `TelephonyDisplayInfo` includes carrier display/branding information and is not proof that current bytes are flowing over NR. [S1]
- Display “5G reported” or “5G NSA reported” when that is the available evidence. Reserve stronger labels for a documented, tested public-API evidence combination.
- Do not build around hidden NR-state fields, privileged network preference access, or reflection into internal service-state APIs.
- Distinguishing deliberate LTE selection from ordinary fallback is not assumed universally available. Manual “I chose 4G” is the dependable baseline.
- Network statistics access has permission, identity, aggregation, and timing constraints. Generic mobile totals do not establish an exact billable 4G/5G split. [S2]
- A foreground service improves continuity but is not an unconditional survival guarantee. Boot and background-start restrictions vary with platform versions and service types. [S3]
- Android 10/API 29 is the proposed minimum. API 29–30 require compatible legacy listeners; `TelephonyCallback` is used only on supported versions. Prove the fallback or raise the minimum before release.

### iOS

- Scope the first companion to foreground connection observations, manual quality checks, saved sessions, and guidance.
- Do not promise an Android-style continuous background cellular guard.
- Live Activities display session information; they do not by themselves supply continuous monitoring runtime. Add only when freshness and allowed update behavior are demonstrated. [S4, S5]
- Radio labels, cellular counters, widgets, and shortcuts require individual feasibility checks. Unavailable information stays unavailable.
- iOS builds and signing require a supported macOS/Xcode environment. A Windows-only implementation session cannot verify a signed IPA.

### Capability model

Expose each feature as `supported`, `limited`, `permissionRequired`, `temporarilyUnavailable`, or `unsupported`, with a short reason. Drive UI and commands from this model. Do not show controls that silently do nothing.

## 5. Experience and information architecture

### Home

Order content by importance:

1. Current internet connection: 5G, 4G, Wi-Fi, offline, or checking.
2. One sentence: “5G reported · Alerts on” or “4G · Alerts paused until 4:30 PM.”
3. Monitor control and Pause alerts control.
4. One contextual action, such as Resume, Open network settings, or Fix permissions.
5. Compact “Today while monitored” summary, when enough data exists.
6. Collapsed Connection details.

Pause opens a small sheet: “I chose 4G,” “30 minutes,” “1 hour,” “Until I resume,” and Cancel. Explain that it pauses alerts while monitoring may continue.

Show cellular standby separately from the active internet route. A Wi-Fi label must not imply the phone has no cellular connection.

Connection details can include carrier label, selected data SIM, reported technology, signal metrics, band, and observation timestamp, but only when available. Do not request location merely to populate decorative information.

### Activity

- Default to Today with a simple date selector.
- Show incidents with start, duration, recovery, and whether an alert was suppressed.
- Combine repeated flapping into an incident rather than flooding a feed.
- Show “Observed for 3h 20m” beside uptime percentages.
- Display gaps as “Monitoring unavailable,” never as assumed 5G time.
- Empty state: “Your connection changes will appear here while monitoring.”
- Future usage cards always distinguish estimates, unknown allocation, and carrier allowance settings.

### Settings

Use concise sections: Alerts, Smart pause, Monitoring, Appearance, Privacy, and Help.

Defaults belong in presets. Advanced timing and diagnostic settings live behind an Advanced row. Include a test alert that is clearly a demonstration and creates no genuine drop event.

### Visual specification

- Use a consistent spacing scale, generous margins, restrained rounded surfaces, and readable typography.
- Support system/light/dark appearance and reduced motion.
- Pair all colors with text or icons; red is reserved for actionable problems.
- Avoid a permanent grid of gauges, horizontal tool carousels, excessive gradients, and decorative animated signal bars.
- Support narrow phones, landscape, tablets, safe areas, keyboard insets, and large font settings.
- Minimum interactive area: 48 logical pixels, with platform-appropriate semantics.
- No fixed-height text blocks that clip at 200% text scaling.
- Screen readers announce meaningful state changes without announcing every radio callback.

## 6. Onboarding and daily flows

### First use

1. Explain: “Know when your phone switches from 5G to 4G.”
2. Explain platform capability in one short paragraph.
3. Let the user inspect the app before granting optional permissions.
4. On Start monitoring, request only required access with a reason.
5. Present notification permission and settings recovery where applicable.
6. Start the native monitor and confirm actual service state before showing Alerts on.
7. Offer Balanced as the default; advanced configuration can wait.

Battery optimization guidance is contextual after a demonstrated interruption or from Help, not a mandatory series of settings detours.

### Unexpected fallback

Established observed 5G → observed 4G → update status immediately → wait for sustained eligibility → recheck suppression → send one alert → log the incident → optionally notify stable recovery.

### Intentional 4G

Pause alerts → choose I chose 4G → confirm “Alerts paused” with Resume → continue recording supported observations → resume after explicit action or stable 5G recovery according to the explained policy.

### Interruption recovery

On reconnecting to the service, read persisted state and request a fresh snapshot. If continuity is uncertain, begin a new baseline and record the gap. Do not replay old alarms.

## 7. Functional requirements and acceptance criteria

| ID | Requirement | Acceptance |
|---|---|---|
| NET-01 | Observe active data subscription | Switch data SIM and rebind without treating it as a drop |
| NET-02 | Separate route from radio | Wi-Fi and cellular standby are represented independently |
| NET-03 | Preserve uncertainty | Unsupported/conflicting evidence is never promoted to confirmed NR activity |
| NET-04 | Show freshness | Stale evidence is identified; service silence alone does not prove a network change |
| MON-01 | Start/stop monitoring | UI reflects acknowledged native state; stop removes monitor resources |
| MON-02 | Continue without Flutter UI | Android alerts operate with Flutter UI destroyed, while service is legitimately running |
| ALT-01 | Alert on sustained fallback | One alert per incident under eligible conditions |
| ALT-02 | Suppress intentionally | Snooze, manual mode, and smart-pause rules prevent urgent alerts |
| ALT-03 | Respect system controls | DND/channel settings govern delivery; no bypass assumption |
| HIS-01 | Store history locally | Events and preferences survive app upgrade and process recreation |
| HIS-02 | Account for gaps | Uptime excludes unobserved intervals |
| UX-01 | Remain usable with denial | Permission denial/revocation produces actionable limited state |
| UX-02 | Accessible operation | Complete start, pause, resume, and history journeys with TalkBack/VoiceOver |
| PRIV-01 | Clear/export data | Export is user initiated; clear history has explicit scope and confirmation |
| IOS-01 | Honest companion behavior | Backgrounding never leaves the impression of continuously refreshed guard protection |

## 8. Alert policy and state machine

Track independent dimensions rather than one overloaded status:

- Lifecycle: stopped, starting, observing, interrupted.
- Route: cellular, Wi-Fi, other, none, unknown.
- Radio evidence: reported 5G, reported 4G, other, unknown.
- Alert policy: armed, snoozed, intentional4G, contextSuppressed.
- Incident: none, pendingDrop, open, recovering, closed.

### Initial defaults

| Setting | Default |
|---|---|
| Preset | Balanced |
| Sustained drop delay | 5 seconds |
| Stable recovery interval | 10 seconds |
| Repeated incident alert cooldown | 2 minutes |
| Recovery sound | Off |
| Wi-Fi pause | On when internet is routed over usable Wi-Fi |
| Call pause | On when call state is accessible |
| Battery Saver pause | Off; offered explicitly |
| Quiet hours | Off until configured |
| Voice alert | Off |
| History retention | 30 days |

These are tunable product defaults, not measured optimal values.

### Transition rules

1. Starting on 4G establishes a baseline; it is not a historical drop.
2. Radio/route status updates immediately. Notification throttling must not delay eligibility evaluation.
3. A pending drop requires a previous eligible 5G baseline on the same data subscription.
4. Recovery, unknown state, SIM change, mobile data disablement, or service interruption invalidates the pending timer.
5. Recheck all conditions when a timer fires; discard stale timer generations.
6. Emit an incident alert once. Repeated callbacks cannot create duplicate alarms.
7. Stable recovery closes the incident. A short recovery remains part of the same unstable incident.
8. Snooze expiry while already on 4G updates policy quietly; no retroactive alarm. Offer an explicit “Notify if still on 4G” option later.
9. Suppression ending during an existing drop also rebaselines quietly unless the user explicitly requests a continuing-condition warning.
10. Offline/no-service is a distinct incident category, never a fabricated 5G-to-4G transition.
11. Persist incident identifiers and alert delivery state to prevent duplicate alarms after restart.
12. Use monotonic time for in-session timers and wall-clock UTC for stored timestamps. Reconcile persisted deadlines after clock changes.

An optional second-stage heavy-usage warning is P1. It requires validated throughput measurement and a separately documented escalation rule; it must not conflict with the default single useful alert.

### Presets

- Balanced: default timing, one notification and vibration, optional sound chosen by user.
- Data aware: shorter configurable sustained delay and future estimated allowance warnings.
- Quiet: silent recording with clear persistent status.

Presets change an explicit list of settings. Show Custom after manual edits. Never silently enable location, usage access, overlays, or network tests.

## 9. Edge-case behavior matrix

| Case | Required behavior |
|---|---|
| Start already on 4G | Baseline only; optional future recovery notice |
| Rapid 5G/4G flapping | One grouped unstable incident and cooldown |
| Brief apparent recovery | Require stable recovery before chime or closure |
| Intentional 4G | Manual pause always available; automatic inference only with supported evidence |
| Snooze expires on 4G | No retroactive alarm |
| Wi-Fi without internet/captive portal | Distinguish connected from validated internet; observe actual route where possible |
| Wi-Fi to mobile handover | Rebaseline route; avoid replaying standby changes as fresh drops |
| Airplane mode | Explicit offline reason when knowable; cancel drop timer |
| Mobile data disabled | Separate state; do not call it LTE fallback |
| No SIM/eSIM disabled | Explain no active data SIM and release obsolete listeners |
| No service/emergency-only | Separate status and optional future offline rule |
| Active data SIM switch | Rebind, cancel old timers, establish baseline |
| Calls on either SIM | Pause when reliably observable; acknowledge limited coverage on unsupported devices |
| Call ends while still on 4G | Short stabilization period and quiet rebaseline |
| Permission revoked mid-session | Catch access failures, downgrade capability, expose recovery action |
| Notifications denied/channel muted | Explain alerts may not be visible/audible; no false assurance |
| DND/locked screen | Respect system delivery and user lock-screen privacy |
| OS task-manager stop/force-stop | Do not promise resurrection; reconcile on next permitted entry |
| Reboot | Restore only when enabled and permitted; otherwise show resume action on next entry |
| Process death/app update | Recover persisted state, mark observation gaps, avoid duplicate incidents |
| Battery Saver/thermal restriction | Apply selected policy; never claim a diagnosed cause without evidence |
| VPN/multiple routes | Separate transport evidence from tunnel; mark ambiguous measurements unknown |
| Hotspot traffic | Include only demonstrated observable usage; never equate phone app traffic with tethered totals |
| Roaming/carrier change | Show status if available; no claims about plan inclusion |
| 5G NSA mixed traffic | Report observed evidence; usage allocation may be unknown |
| Stale/out-of-order callbacks | Version events per subscription/session and reject obsolete observations |
| No callback during stable connection | Do not infer service death from unchanged radio state alone |
| Midnight/timezone/DST/manual clock change | Stable bucket policy, no duplicate quota resets; retain original timestamps |
| Usage counter reset/reboot/unsupported value | Rebaseline; no negative delta or giant artificial spike |
| Low storage/database error | Preserve essential monitoring where possible and explain unavailable history |
| Interrupted export | Preserve source data, clean temporary output, allow retry |
| Large text/small screen/RTL | Controls remain reachable, labels readable, no clipped critical status |
| Unsupported Wi-Fi-only device | Useful connection check with cellular controls explained or omitted |

## 10. Usage and allowance design — P1 feasibility gate

- Describe the feature as estimated usage while monitored, not a carrier billing meter.
- Preserve separate buckets for observed 5G-associated, observed 4G-associated, ambiguous, and unobserved usage where measurable.
- Never assign an entire sampling interval to the last radio label when it spans a transition.
- NSA may use LTE and NR together; observed network labels cannot prove exact per-radio bytes.
- Do not split aggregate dual-SIM counters by subscription without supported attribution.
- Choose an efficient sampling strategy after measurement; radio callbacks alone are insufficient for timely traffic accounting during a stable connection.
- Make the configured daily/monthly allowance, reset time, timezone, and decimal MB/GB units explicit.
- Warn once per threshold per cycle; initial thresholds 80% and 100%.
- Reconcile only compatible counters; do not double-count estimates and historical buckets.
- Disable cap predictions when measurement coverage is inadequate and explain why.
- No automatic blocking of other apps. Notifications suggest pausing downloads manually.

Release this feature only after a written experiment compares available counters, transitions, dual SIM, VPN, hotspot, restart, and monitoring gaps against independent device evidence.

## 11. Connection quality tools — P1

- Name the action “Check connection,” not “True 5G test.” Speed does not establish radio technology.
- Offer a lightweight latency check and a separate bounded download test.
- Measure request latency honestly; an HTTP timing is not automatically ICMP ping or radio-only latency.
- Display endpoint, transport tested, timestamp, sample count, method, and limitations in details.
- Show approximate data budget before a download test and enforce a hard byte/time cap.
- Allow cancellation; terminate cleanly on route change, background suspension, or timeout.
- Use HTTPS endpoints with permission to test and documented operational costs/rate limits.
- Do not identify congestion, throttling, packet loss, or “gaming readiness” from insufficient samples.
- Results are snapshots of end-to-end performance, not promises of future quality.

## 12. Technical architecture

### Proposed stack

- Flutter/Dart for shared presentation, navigation, forms, and application models.
- Kotlin for Android telephony, lifecycle, notification, and alert execution.
- Swift for iOS-supported connection observations and integrations.
- Riverpod or an equivalently small state solution for Flutter; finalize in dependency review.
- SQLite with a single native background-writable owner on Android; Flutter reads/commands through a repository bridge.
- Persist typed configuration with schema/version validation.

Select maintained compatible dependency versions at project initialization, pin the lockfile, and record Flutter, Dart, JDK, Gradle, Android SDK, Xcode, and deployment targets. Do not copy old version pins from the conversation as current recommendations.

### Critical ownership decision

The Android service owns authoritative monitoring, suppression, timers, incident creation, and notifications. The Flutter process must not be required for background alerts. Flutter renders snapshots and sends commands. Shared policy fixtures verify platform behavior without running two competing alert engines.

### Data flow

```text
Android public APIs -> observation normalizer -> native policy engine
                                             -> incident repository
                                             -> notification publisher
Flutter UI <-> typed command/snapshot bridge <- service state

iOS supported APIs -> foreground session repository -> shared Flutter UI
```

### Suggested repository

```text
lib/
  app/                 # routing, theme, capability-aware app shell
  core/models/         # typed snapshots, configuration, incidents
  core/platform/       # command/event bridge and error mapping
  features/onboarding/
  features/home/
  features/activity/
  features/settings/
  features/diagnostics/
  shared/widgets/
android/app/src/main/kotlin/<package>/
  monitoring/          # service, listeners, normalization, lifecycle
  policy/              # alert state machine and suppression
  notifications/       # channels and explicit actions
  storage/             # database, migrations, retention
  bridge/              # typed Flutter integration
  integrations/        # supported settings links, later tile/widget
ios/Runner/
  Monitoring/
  Storage/
  Bridge/
test/
integration_test/
docs/
  CAPABILITY_MATRIX.md
  DEVICE_QA.md
  RELEASE_CHECKLIST.md
  WORK_STATUS.md
```

Create additional documents as implementation produces evidence; this PRD remains the scope baseline.

## 13. Bridge and model contract

Prefer generated typed platform bindings. All messages carry `schemaVersion`, `sessionId`, and monotonically increasing `sequence` where applicable.

### Commands

- `getCapabilities()`
- `getSnapshot()`
- `startMonitoring(configVersion)` / `stopMonitoring()`
- `updateConfig(expectedVersion, config)`
- `pauseAlerts(reason, duration?)` / `resumeAlerts()`
- `queryIncidents(cursor, limit, dateRange)`
- `openSupportedSettings(destination)`
- `exportHistory(range)` / `clearHistory(scope)`

Commands return acknowledged state or structured errors: unsupported, permissionRequired, startRestricted, invalidConfiguration, storageUnavailable, or transientFailure. Start/stop and action commands must be idempotent.

### Snapshot

Include route, route validation, reported radio technology, evidence source, confidence/limitations, selected subscription reference, signal values with units, monitor state, alert policy/reason, observation timestamp, freshness, and capabilities. Nullable fields remain null; no zero-valued placeholders for missing signal readings.

Never expose persistent subscriber identifiers in the UI/export. Use local labels and scoped references.

## 14. Persistence and integrity

| Entity | Essential fields |
|---|---|
| Configuration | version, preset/custom state, alert rules, snooze, privacy preferences |
| Monitoring session | id, start/end UTC, termination reason, platform, capability summary |
| Incident | id, session, subscription reference, type, start/end, observed evidence, suppression, alert state |
| Observation coverage | session, observed intervals, gaps, reason |
| Daily aggregate | date/timezone policy, observed durations, incident count, optional estimated usage and unknown bytes |
| Diagnostics result | test method, endpoint, time, transport, samples, bytes, outcome |

- Perform writes transactionally and serialize authoritative updates.
- Version the database; test migration from each released schema with representative history.
- Store UTC timestamps plus the grouping timezone policy. Label historical dates consistently.
- Retain 30 days by default; make alternative retention explicit.
- Export CSV/JSON through system sharing with schema and units; escape CSV formula-leading values.
- Clearing history leaves settings intact unless the user explicitly selects reset everything.
- Document OS backup behavior; exclude sensitive optional location records unless deliberately supported.
- Use platform app storage and security protections; never claim additional encryption unless implemented and verified.

## 15. Permissions, security, and privacy

| Access | When considered | Denial behavior |
|---|---|---|
| Phone state and related telephony access | Only for selected APIs that require it | Limited connection view and clear monitoring limitation |
| Notifications | When enabling alerts | Explain delivery limitation; offer system settings |
| Foreground service declarations | Android monitoring implementation | Correct type and documented eligibility required |
| Boot receiver | Optional restart preference | No assumption that every boot can start monitoring |
| Location | Optional radio details or explicit future location notes | Core supported status remains usable |
| Usage access | Only if a validated future usage/watchlist implementation needs it | Feature remains off |
| Overlay access | Optional future Android floating status | No overlay; normal app continues |
| Internet/network-state access | Connection observations and user tests as needed | Bound requests and disclose external endpoints |

Recheck the exact API/OS/target-SDK permission matrix during implementation. Do not request every possible permission up front.

- Use least privilege, explicit internal intents, immutable pending intents where appropriate, and validate incoming bridge/action inputs.
- No private API calls, silent uploads, phone-number collection, advertising ID, or unnecessary package inventory.
- Exclude sensitive values from logs and crash reports. Remote telemetry requires a separate disclosed decision; MVP has none.
- A network check contacts its selected endpoint and exposes normal connection metadata such as IP address; explain this despite local storage.
- Optional map tiles can contact a provider; “stored locally” does not mean a third-party map is offline.
- Keep signing credentials outside source control and avoid placing secrets in Flutter assets.

## 16. Background behavior and notification design

- Start Android monitoring from an eligible user action and confirm service initialization.
- Determine the correct foreground-service type from the implemented behavior and current policy. `specialUse` is a candidate requiring justification and review, not an automatic approval guarantee.
- Maintain a quiet ongoing status channel and a separate user-controlled alert channel.
- Notification text: “5G reported · Alerts on” or “4G · Paused until 4:30 PM.”
- Primary actions: Pause 1 hour and Network settings; a paused notification exposes Resume.
- Include a clear route to stop monitoring.
- Throttle status rendering, not safety-relevant event processing.
- Follow user channel settings and avoid recreating channels to defeat mute preferences.
- OEM battery help is device-aware guidance with fallback, not an endless watchdog/restart loop.
- UI must differentiate monitor running, notification delivery limited, and monitoring interrupted.

## 17. Performance and quality objectives

These are test targets, not release claims until measured.

| Area | Target and measurement |
|---|---|
| Alert correctness | All deterministic state-machine fixtures pass; device results reported by capability class |
| Callback-to-processing latency | Target p95 under 1 second while service is scheduled; separate configured debounce and OS delivery delay |
| Duplicate alerts | Zero duplicates in restart, repeated callback, and timer race tests |
| Battery | Initial goal under 1.5 percentage points additional drain over 24h on defined devices; compare matched baseline and repeat |
| CPU/network | Event driven; no continuous speed tests or busy polling; measure optional sampling separately |
| UI | Smooth target-device scrolling and no main-thread database/statistics queries |
| Reliability | No known critical data-loss, lifecycle, or false-protection defect at release |
| Accessibility | Complete critical flows with screen reader and 200% text scaling |

Do not advertise 99% radio accuracy or universal battery figures without a defensible ground-truth method and measured dataset.

## 18. Verification strategy

### Automated

- Unit-test baseline establishment, drop debounce, recovery stability, grouping, cooldown, and all suppression rules.
- Test repeated/out-of-order events, stale timers, SIM changes, service recreation, and persisted incident deduplication.
- Test quiet hours crossing midnight, DST/timezone/manual clock changes, and snooze reconciliation.
- Test unknown data, null signal fields, unsupported counters, resets, and ambiguous usage intervals.
- Test configuration validation, database migrations, retention, export escaping, and transaction recovery.
- Widget-test empty/error/limited states, semantics, large text, narrow screens, and tap targets.
- Integration-test command acknowledgments and native behavior when Flutter is absent.
- Run static analysis, native lint, dependency/security checks appropriate to shipped code, and release builds.

### Physical Android matrix

Cover API 29–30 fallback if retained, API 31+ callbacks, notification-permission behavior, and current target/platform restrictions. Include at least a Pixel-class device and one aggressively managed OEM device; extend to Samsung and the user's available OnePlus/Oppo/Xiaomi hardware where possible.

Test real 5G/4G transitions, SA/NSA evidence where available, dual SIM/eSIM, calls on both subscriptions, Wi-Fi captive portal, VPN, hotspot, screen off, DND, Battery Saver, reboot, user stop, force-stop, upgrade, permission revocation, and long idle periods.

Record device/OS/carrier, available evidence, expected behavior, actual behavior, timestamp, build hash, and pass/fail. Emulators validate flows but do not prove real radio behavior.

### iOS

Use a supported Mac and physical cellular iPhone. Verify available radio labels, route changes, foreground checks, background suspension, permissions, large text, VoiceOver, and any proposed Live Activity freshness behavior. Mark unperformed tests pending.

## 19. Delivery phases and exit gates

### Phase 0 — Feasibility and toolchain

- Inspect workspace instructions, installed SDKs, build tools, connected devices, and repository state.
- Prototype public-API observations and native service behavior on actual Android hardware.
- Record which radio distinctions, settings links, and counters genuinely work.
- Verify API 29–30 compatibility or revise minimum version.
- Confirm Flutter/native dependency versions and a reproducible development build.

Exit: capability matrix and build evidence exist. Any unsupported promise is removed before UI implementation depends on it.

### Phase 1 — Android monitoring foundation

Implement native service, observation normalization, active data SIM handling, persisted policy state, alert channels, action handling, and the typed bridge.

Exit: native alerts function without Flutter UI, deterministic policy tests pass, lifecycle failures surface honestly.

### Phase 2 — Complete simple Android experience

Implement onboarding, Home/Activity/Settings, themes, manual pause, snooze, quiet hours, history, retention, permission recovery, and accessibility.

Exit: a new user completes start → drop → pause → recovery → history without developer intervention.

### Phase 3 — Hardening and Android release candidate

Run real-device transitions and long-duration tests, verify battery behavior, test upgrade migrations, prepare signed AAB/APK and policy material.

Exit: release checklist passes with no critical unresolved defects. Build readiness does not imply store publication.

### Phase 4 — Validated enhancements

Add quality checks, tile/widget, optional recovery/voice behavior, and estimated usage only after their feasibility gates. Keep each feature independently disableable.

### Phase 5 — iOS companion

Build and validate the useful foreground companion, then consider supported widgets/Live Activities. Release on its own readiness evidence.

### Phase 6 — Optional advanced features

Consider overlay, app watchlist, local coverage notes, and wearable integration based on observed demand. Reassess permissions, battery, and clutter for each addition.

Do not commit to the earlier 12-day production schedule. Estimate after Phase 0 against device access, policy work, and macOS availability.

## 20. Build, CI, and release preparation

- Initialize version control without overwriting existing work; inspect local changes before modifying files.
- Configure formatting, Flutter analysis/tests, Android native tests/lint, and release compilation in CI.
- Use a macOS CI runner for iOS checks when available; label unconfigured checks explicitly.
- Separate debug/development and production identities/configuration.
- Keep production signing keys in protected local storage or CI secrets with recovery instructions.
- Record version/build number, source commit, toolchain, artifact path, and SHA-256 hash.
- Verify release behavior with shrinking enabled and a fresh install plus an upgrade preserving history.
- Prepare privacy policy, Data Safety/App Privacy disclosures, permission explanations, FGS declarations if applicable, screenshots, support contact, and capability-specific store copy.
- Check current target-SDK, SDK privacy declarations, and store requirements immediately before submission.
- Use internal testing before staged production rollout; monitor reproducible crashes and user reports.
- Separate source push, artifact creation, store submission, and publication as distinct actions. This document authorizes none of those external actions by itself.

### Intended verification commands after scaffolding

```text
flutter doctor -v
flutter pub get
dart format --output=none --set-exit-if-changed .
flutter analyze
flutter test
flutter test integration_test
flutter build apk --release
flutter build appbundle --release
# Android Gradle unit-test/lint tasks: finalize from generated project.
# On supported macOS with signing configured:
flutter build ipa --release
```

Commands are a planned workflow, not evidence that any build has run. Configure physical device selection and integration-test targets for the actual project.

## 21. Release acceptance checklist

- [ ] Capability matrix matches observed devices and actual API access.
- [ ] No misleading “fake/true 5G,” billing protection, or iOS background promise.
- [ ] Starting on 4G does not create a false drop.
- [ ] Debounce, stable recovery, grouping, and suppression work without duplicates.
- [ ] Monitoring works without Flutter UI while legitimately active.
- [ ] Permission denial, muted channels, interruption, and stale data are visible.
- [ ] Dual-SIM switching does not reuse old listeners/timers.
- [ ] Background, reboot, user stop, and upgrade journeys are documented.
- [ ] History and preferences survive upgrade; migrations and deletion/export work.
- [ ] Screen readers, large text, contrast, and reduced motion pass review.
- [ ] Battery and performance results include devices and methodology.
- [ ] Release artifact is built, signed, installed, and checked independently.
- [ ] Privacy/store declarations describe actual behavior and dependencies.
- [ ] Known limitations and unresolved noncritical issues are recorded.
- [ ] Any external submission/publication has explicit authorization.

## 22. Product measurement

Collect local summaries first; remote analytics are outside MVP scope.

- Setup completion: can users start monitoring without assistance?
- Alert usefulness: optional feedback about unnecessary alerts.
- Reliability: observed coverage, interruption count, and duplicate incident rate.
- Convenience: number of actions needed to pause/resume.
- Privacy: no optional permission is required for unrelated supported features.
- Battery: measured additional consumption against a matched baseline.

Do not measure success as “data saved” without a defensible counterfactual or carrier evidence.

## 23. Main risks and responses

| Risk | Response |
|---|---|
| Carrier branding differs from actual NR activity | Evidence-aware wording and capability-specific claims |
| OEM or OS interrupts monitoring | Honest lifecycle status, tested recovery, contextual guidance |
| Alert fatigue | Conservative defaults, grouping, cooldown, clear pause controls |
| Store rejects service/permission justification | Review before release; revise scope rather than bypass policy |
| Usage estimates mislead users | Separate unknown allocation and gate allowance features |
| Shared UI becomes essential to background policy | Native authoritative Android engine |
| iOS scope expands beyond allowed runtime | Independent companion gate and freshness controls |
| Missing devices or Mac block validation | Mark pending evidence and avoid readiness claims |
| Dependency/toolchain drift | Pin compatible versions and reproduce CI builds |
| Too many features clutter the product | Three-tab baseline and progressive disclosure |

## 24. Implementation decisions to finalize

Use the proposed defaults until implementation evidence requires change; avoid blocking routine work on cosmetic choices.

- Final product name, application identifier, and store identity before publishing.
- Minimum supported versions after compatibility experiments; proposed Android 10 and iOS 16 baseline.
- Exact publicly observable radio labels by device/platform.
- Foreground-service type and release-policy justification.
- Native persistence library and typed bridge generation.
- Connection test endpoint, operating cost, and data budget.
- Whether usage estimation meets the usefulness threshold to ship.
- Availability of physical SIM/carrier/device coverage and a macOS signing environment.
- Distribution and monetization, if any; baseline has no login or ads.

## 25. Official references and evidence boundaries

Official documentation reviewed for the planning corrections on 5 December 2026. These sources establish constraints; they are not evidence that this app has been implemented or tested. Recheck API-specific and store requirements during delivery.

- **S1:** [Android TelephonyDisplayInfo](https://developer.android.com/reference/android/telephony/TelephonyDisplayInfo) — carrier display evidence and override semantics.
- **S2:** [Android NetworkStatsManager](https://developer.android.com/reference/android/app/usage/NetworkStatsManager) — query scope, access restrictions, and worker-thread requirements.
- **S3:** [Android foreground-service changes](https://developer.android.com/develop/background-work/services/fgs/changes) — version-specific lifecycle and boot restrictions.
- **S4:** [Apple ActivityKit](https://developer.apple.com/documentation/ActivityKit) — Live Activity presentation and integration.
- **S5:** [Apple background execution sequence](https://developer.apple.com/documentation/uikit/about-the-background-execution-sequence) — background execution constraints.

## 26. Definition of done

The Android MVP is complete only when the scoped user journeys work on physical devices, background policy is independent of Flutter UI, uncertain evidence is labeled correctly, user data survives upgrades, accessibility and release builds pass, and remaining limits are documented. The iOS companion and advanced features have their own acceptance gates.

This file completes the planning deliverable. It does not mark implementation, testing, signing, or publication as complete.
