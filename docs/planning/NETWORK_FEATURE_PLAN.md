# 5G Guard network feature plan

See [PHASES.md](PHASES.md) for current delivery status and priorities. The feature details below provide the original planning context.

Keep Home focused on the current connection and one useful action. Put measurements and history in Activity, and alert preferences in Settings.

| Order | Feature | User benefit |
|---|---|---|
| 1 | One-time 4G check-in | Confirm an intentional switch without repeated alerts |
| 2 | Better connection status | Understand Wi-Fi, offline, a captive portal, or an unavailable mobile reading |
| 3 | Connection check | Run a quick latency and consistency test before a call, game, or stream |
| 4 | Activity insights | See time observed on 5G, 4G, or Wi-Fi, with gaps shown separately |
| 5 | Quick Settings tile | Open monitoring controls without searching for the app |
| 6 | Optional outage and recovery alerts | Get one useful notification during a sustained interruption |
| Later | Estimated mobile usage, roaming reminders, and signal details | Add only where device measurements support clear, accurate claims |

## 1. One-time 4G check-in

After a stable 5G baseline, wait for 4G to persist for five seconds. Show one notification per incident: **“You’re on 4G. Did you switch on purpose?”**

- **I chose 4G** dismisses the prompt and silences this incident. Rearm after 5G stays stable for ten seconds. Expose **Resume alerts** on Home.
- **Keep alerts on** dismisses the prompt and preserves alerts for future incidents.
- An ignored or dismissed notification produces no follow-up for that incident.
- Starting on 4G, changing the data SIM, or losing observation establishes a fresh baseline. Brief flapping stays grouped. Existing snooze, call suppression, Wi-Fi handling, quiet hours, and cooldown still apply.
- **Ask about 4G switches** is a Settings toggle. Turning it off keeps the standard fallback notification.
- Record whether the user confirmed a switch. Leave the cause unknown when they did not answer. Android reports the switch after it happens.

Verify natural and manual transitions, ignored prompts, stable recovery, old notification actions, process interruption, and controls on the connected Android phone.

## 2. Status and connection checks

Show the internet route and cellular reading separately. Use plain labels such as **Wi-Fi needs sign-in**, **No internet**, and **5G reported**. Show the last update when a reading becomes stale. Include a network settings shortcut when useful.

Put **Check connection** behind one Home action. Start with a user-triggered HTTPS latency check with timeouts, cancellation, and a route-change warning. Show the endpoint, sample count, and approximate data used. Treat the result as latency to that endpoint. Add a separate download test only with a visible data cap.

## 3. Activity and optional alerts

Show observed time by connection type and clearly mark monitoring gaps. Add duration and recovery to grouped incidents and retain the existing local export. Offer a Quick Settings tile that opens monitoring controls. Make outage and recovery alerts opt-in and apply the same debounce and cooldown rules.

## Later experiments

- **Roaming reminder.** Use the observed roaming flag. Leave plan coverage and fees to the carrier.
- **Signal details.** Show available readings with units under an expandable section. Keep missing and unsupported readings explicit.
- **Usage estimates.** Test counters across dual SIM, VPN, hotspot, and mixed 5G/LTE operation before exposing numbers or allowance alerts. Show the limits beside each estimate.

The next implementation milestone is the 4G check-in and its device test. Each later feature earns its place by answering a distinct user question.
