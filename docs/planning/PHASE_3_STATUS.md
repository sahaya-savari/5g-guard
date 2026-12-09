# Phase 3 / v1.1.0 handoff

## Latest local candidate: Material UI (2026-12-09)

The revised Material UI redesign is implemented as **v1.1.0/code 9** (moving all 9 tools to Home as responsive square-style tiles, compacting Activity to Overview/Usage segmented controls, and restoring the warm light/dark palette). Build, unit tests, lint, release signing, Android 17 emulator responsive/theme checks, and physical-device verification on `CPH2569` (`5a1f8528`, in-place upgrade to release-signed `v1.1.0/code 9`, all 9 Home tools including live Jio True5G HTTPS check, preserved Activity `Overview`/`Usage`, `Settings`, `Test notification`, and foreground `GuardService`) are complete. Real 5G/4G transition actions, call/dual-SIM behavior, Usage Access totals/budgets, and long Doze/battery comparisons remain pending. See [the Material UI verification report](../verification/material-ui/REPORT.md) for final code 9 APK/AAB hashes, tests, emulator and device evidence, and outstanding release gates. The [approved implementation plan](MATERIAL_UI_ANDROID_17_PLAN.md) is saved for handoff.
No release or push was created. Physical installation, network/call/long-duration gates remain pending.


**Version rationale:** The released baseline is v1.0.0 (versionCode 6).
This redesign adds backward-compatible features, so it is targeted as v1.1.0;
1.0.1 would normally indicate a patch-only release. The earlier proposed v1.0.2
in the local Phase 2 plan was not released. That user-provided planning file is
preserved unchanged.

**Status:** Local implementation and build validation are complete. v1.1.0 is
unreleased; no commit, tag, push, or GitHub release was created.

## Implemented

- Reorganized Home, Activity, Settings, tools, onboarding/permission guidance,
  and recovery dialogs while retaining existing preferences and history.
- Added notification-channel sound controls, incident-bound **Retry 5G** manual
  guidance, **Stay on 4G** suppression, bounded reminders, and structured
  transition, monitoring-gap, user-action, and recovery history.
- Added observed connection-time charts, recorded monitoring-gap totals,
  Android-reported daily/monthly usage charts and budgets, accessible chart
  labels, live traffic, streaming guidance/calculator, and diagnostics.
- Separated daily and monthly budget notifications so both alerts remain
  visible when both thresholds are crossed together.
- Clock changes now use elapsed-time estimates for interval endpoints, create a
  distinct clock-adjustment history event, and do not manufacture a monitoring
  gap. Stored intervals use a continuous observation timeline and per-interval
  clock offsets, so summaries map durations back into the corresponding
  wall-time period. A backward correction can make exact calendar boundaries
  uncertain; repeated wall-time periods retain both observed durations, and
  the clock-adjustment event calls out the date uncertainty. The authoritative
  offset is saved atomically with the adjustment and survives event pruning;
  v6 upgrades restore from the latest persisted timeline source and use the
  prior saved preference only when no clock-offset history remains.
- Fallback alerts detected in quiet hours are deferred and delivered only if
  that incident remains open, eligible, and on 4G after quiet hours. Test
  notifications no longer record a false monitoring stop; Quick Settings is
  refreshed on monitoring start/stop; update checks/downloads cancel and
  disconnect their active HTTPS request when dismissed or destroyed.
- Quiet-hour deferrals schedule a separate tick at the calculated quiet-end
  boundary as well as the normal observation tick. Android may still delay
  handler execution during deep Doze; exact wake timing is not claimed.
- Recovery dialogs reset their intent guard when dismissed and handle repeated
  singleTop notification taps. Live traffic rejects either unsupported counter
  independently and closes when the activity pauses. The calculator reports
  validation on the correct field, bounds allowance input, and uses formatted
  resources for its estimate.
- Saving both budget fields blank now clears the budgets. Staged update APKs
  are replaced safely and stale staged files are cleaned up. Activity filters
  wait for loaded history before rendering, equal quiet-hour endpoints are
  explained, and incident action PendingIntents use distinct updateable IDs.
- Updated privacy disclosures and dependency/permission/network-request
  descriptions. The website contains no analytics scripts; app runtime
  dependencies do not include analytics or advertising SDKs.
- Fixed fresh-database creation so it applies every history migration. New
  installs and pre-v7 databases use the same schema migration sequence. The
  v5-v7 migrations add an indexed latest-endpoint lookup, clock-offset
  columns, and durable clock-offset state without changing or discarding
  stored history.

## Verified locally

- `test --rerun-tasks lintDebug assembleDebug assembleRelease bundleRelease`:
  passed; 27 unit tests, 0 failures/errors/skips.
- `git diff --check`: passed.
- Lint: 0 errors, 0 warnings.
- Signed v1.1.0 APK and AAB built. APK metadata is `com.guard5g`, version
  `1.1.0`, versionCode `7`. APK and AAB signing certificates match the
  published v1.0.0 signing certificate:
  `02383c4a5d4d6d4f6358f97d203e1197c0dc63af41a932c1abb5c22196789dae`.
- AAB signature verification passed. Artifacts have not been uploaded.
- API 37 emulator: app launched; Home, Activity, and Settings were rendered.
  Accessibility hierarchy exposes chart descriptions. An unmonitored new
  install reports 0 recorded gaps. Emulator cold start caused transient
  Android system UI delays; no 5G Guard crash/ANR was observed.
- Stable v1.0.0 release verification was completed before Phase 3: published
  tag/source, APK/AAB checksums, and signing identity matched. No duplicate
  stable release was published.

## Implemented but not verified on physical hardware

- Recovery notifications/actions, notification sounds, permissions, call and
  dual-SIM behavior, screen-off monitoring, usage budgets, and chart behavior.
- Full before/after comparison of existing preferences and history; the
  post-update Activity screen shows stored connection history, but no
  pre-install data snapshot was captured.
- Battery overhead comparison. No battery percentage or runtime estimate is
  claimed.

## Physical-device update smoke check (2026-12-09)

- Selected USB endpoint `5a1f8528`: CPH2569, Android 15/API 35. The existing
  `com.guard5g` app launched before installation.
- The signed local v1.1.0 APK install returned `installed`. The app was not
  uninstalled; storage was not cleared. It launched afterward, and Home,
  Activity, and Settings rendered. Activity displayed stored connection
  history and its observed-time chart; Settings displayed monitoring status,
  permission explanations, alerts/sounds, and the manual Retry 5G / Stay on 4G
  guidance.
- Monitoring was active immediately before install and appeared off after
  install. It was manually restarted to restore the prior active state; the
  Settings screen then showed monitoring active. Do not treat this smoke test
  as proof that all preferences/history were retained or that monitoring
  automatically resumes after an upgrade.
- The package inventory API failed with `APP_LIST_UNAVAILABLE`, so an exact
  post-install version/signature read-back was unavailable. The APK itself was
  verified locally as `com.guard5g` v1.1.0/code 7, signed with the same
  certificate recorded for the prior v1.0.0 installation. Android accepted
  the update and the app launched, but the on-device metadata was not
  independently read back.
- No release, commit, or push was created. No network mode, SIM, call, or
  permission setting was changed.

Retry feasibility is currently manual only; verify the UI's exact sequence on
the correct data SIM:
`5G/4G/3G -> 4G/3G -> 5G/4G/3G`. Do not select NR-only. Network-mode changes,
calls, and dual-SIM tests can disrupt service and require an attended device
test. Keep passed, failed, and pending evidence separate.

## Blockers and unsupported capabilities

- **Speed test:** The app deliberately reports unavailable. No speed-test
  engine/client or endpoint is integrated, and no server was contacted. The
  reviewed [LibreSpeed Android template](https://github.com/librespeed/speedtest-android)
  includes public-server selection/fallback and IP/ISP and telemetry components;
  its documentation says default test order includes IP lookup, ISP lookup is
  enabled by default, and default transfer sizes are 100 MB download plus 20 MB
  upload. Telemetry is configurable and disabled by default, but that alone
  does not establish server privacy. Its unmodified defaults do not meet this
  app's privacy or data-cap requirements. No private endpoint,
  hosting/proxy/CDN log policy, telemetry configuration, or retention policy
  has been approved or verified. Do not enable a speed test or claim its
  privacy, accuracy, cancellation, or data caps until those gates and the
  bounded engine integration are completed. No infrastructure was purchased or
  deployed.
- **Automatic 5G retry:** Ordinary Android apps cannot assume permission to
  change preferred network modes. No privileged integration is present or
  verified; the app offers only explicitly labeled manual settings guidance.
- **Remote retention:** Connection checks and update checks are user-triggered.
  They contact Google connectivity check and GitHub respectively; these
  services receive IP/request metadata and control their own retention. The app
  sends no local history, usage, budget, SIM, or test-result data. The absolute
  no-remote-retention promise cannot be verified for third-party services.

## Exact source and artifacts

- Base source commit: `d5225297b737e211f2f7389cfd98ca2f693b9637`. Phase 3 changes
  remain uncommitted in the worktree; this commit alone does not contain them.
- APK: `app/build/outputs/apk/release/app-release.apk`  
  SHA-256: `4882FFEF66A9EC913F4407F71EC825C56C4DB0B79399FE10CF0286CFBAE90FE9`
- AAB: `app/build/outputs/bundle/release/app-release.aab`  
  SHA-256: `DDC7C231F197CB518A09BB07F791A307E5952348B40E67B2D4951C73E377F77E`
- Stable public release remains v1.0.0. Do not publish v1.1.0 until physical
  testing is complete and the user approves release.

## Remaining physical-device checks

### Additional physical verification (2026-12-09)

- Temporarily enabled Usage Access through Android Settings. Today returned
  597 MB mobile / 0 B Wi-Fi at the sampled time. Seven-day usage chart loaded
  dated mobile/Wi-Fi totals with accessible labels. These are Android-reported
  values; carrier accuracy was not independently tested.
- Set daily/monthly budgets to 1 MB, reset day 1. Reopening the form retained
  both values. Both budget notifications were posted simultaneously on the
  budget channel (IDs 3 and 6). The separate 80% stage was not tested.
- Cleared both budget fields and saved; reopened form showed both blank.
  Original no-budget configuration and Usage Access off state were restored.
- Calculator zero-bitrate validation displayed the error on the bitrate field
  (screenshot `calculator-zero.png`). A prior estimate remains visible behind
  the validation popup; it is not a newly computed zero-bitrate result.
- Connection check completed 3/3 requests successfully, median 89 ms.
  Export preview displayed CSV fields and 200-event/30-day bounds; actual
  file writing and content comparison were not tested.
- New evidence is in `docs/verification/phase3-device/`. No reproducible defect
  requiring an implementation edit was found in these checks. No APK rebuild,
  reinstall, data clear, commit, push or release was performed.
- Remaining: attended real transitions/manual retry/recovery actions, audible
  confirmation, quiet-hour and reminder boundaries, calls/dual SIM, independent
  80% budget stage, full CSV export, longer Doze/battery testing, and exact
  pre/post-upgrade data comparison (no pre-upgrade snapshot exists).

### Independent USB verification (2026-12-09)

- Direct ADB read-back on CPH2569 / `5a1f8528`, Android 15/API 35:
  `com.guard5g` versionName 1.1.0, versionCode 7. Pulled installed `base.apk`
  SHA-256 matches the release artifact exactly:
  `4882FFEF66A9EC913F4407F71EC825C56C4DB0B79399FE10CF0286CFBAE90FE9`.
  No reinstall, uninstall, or data clear was needed.
- Home rendered 5G reported, monitoring active. Activity Today and 7 days
  rendered chart accessibility labels. Seven-day history showed 19 h 46 min
  observed, including 18 h 31 min 5G and 1 h 13 min 4G. This demonstrates
  existing records are readable, not exact pre/post-update data equivalence.
- Live traffic dialog displayed changing-counter output (238 B/s sampled).
  Default calculator input 5 Mbps displayed 2.25 decimal GB/hour before and
  after Calculate. Invalid-input cases were not exercised.
- Usage Today correctly requested Usage Access. Access was not granted;
  actual totals, usage charts, budget persistence and threshold alerts remain
  pending. Settings displayed configured drop/recovery delays of 5/10 seconds
  and reminder interval of 5 minutes.
- Test notification tap posted notification ID 5 on `drops`, importance 4.
  Foreground monitoring notification ID 1 and GuardService remained active.
  Fallback sound control opened Android's 4G fallback alerts channel, showing
  notifications on, silent off, Ring Default, vibration off. Audible delivery
  was not independently confirmed; no channel setting was changed.
- After approximately 20 seconds screen off, GuardService was still foreground.
  This is a short service-survival check, not proof of Doze reliability or
  battery performance. Waking the phone reached its password lock screen;
  no attempt was made to bypass it. No com.guard5g entry was found in the
  available crash buffer.
- Evidence: `docs/verification/phase3-device/` contains UI hierarchy captures
  and a Home screenshot. No implementation changes or publishing were done.
- Still pending: attended real 5G/4G transitions, recovery actions and repeated
  taps, quiet-hour/reminder suppression, call/dual-SIM behavior, Usage Access
  totals and budgets, longer screen-off/Doze and battery comparisons, exact
  upgrade preference/history preservation, and remaining tool edge cases.

1. If needed, obtain a direct on-device version/signature read-back; the
   package inventory API was unavailable during this check. Do not reinstall
   unless needed; never uninstall or clear app data.
2. Compare exact saved preferences/history against a pre-update baseline if
   available; verify notification channels/actions and recovery/reminder
   suppression.
3. With the user present, test real transitions, the manual retry sequence,
   calls, dual SIM where available, screen-off behavior, Usage Access, and
   daily/monthly threshold reminders.
4. Compare monitoring OFF/ON battery use under comparable conditions and
   sufficient duration. Test connection-check limits and usage totals without
   claiming carrier-billing accuracy. Speed-test accuracy/caps remain blocked
   until a reviewed private endpoint exists.
