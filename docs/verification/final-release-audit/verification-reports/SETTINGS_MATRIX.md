# 5G Guard v2.0.0 - Settings Verification Matrix

| Setting | Default | Options | Functional Effect | Persistence | Automated Test | Physical Test |
| --- | --- | --- | --- | --- | --- | --- |
| Alert profile | Balanced | Sensitive, Balanced, Minimal, Custom | Sets drop/recovery/reminder delays & recovery/outage toggles | `SharedPreferences` (`guard`) | Unit (`AlertProfile` logic) | Pending device |
| Ask what to do on 4G (`checkIn`) | `true` | On / Off | Shows Retry 5G / Stay on 4G actions vs simple alert | `SharedPreferences` | `CheckInActionTest` | Pending device |
| Alert when 5G returns (`recovery`) | `false` | On / Off | Notifies once Android reports stable 5G | `SharedPreferences` | `PolicyTest` | Pending device |
| Outage alerts (`outageAlert`) | `false` | On / Off | Notifies once after 30 s offline (respects quiet hours) | `SharedPreferences` | `PolicyTest` | Pending device |
| Roaming reminder (`roamingAlert`) | `false` | On / Off | Notifies once per SIM when roaming starts | `SharedPreferences` | `PolicyTest` | Pending device |
| Weekly summary (`weeklySummary`) | `false` | On / Off | Delivers local 7-day summary notification | `SharedPreferences` | `WeeklySummaryTest` | Pending device |
| Drop / Recovery delay | 5 s / 10 s | 3, 5, 10, 15, 30 s | Controls `Policy.update` stability timers | `SharedPreferences` | `PolicyTest` | Pending device |
| Reminder interval | 5 min | 5, 10, 15 min | Controls `Policy.fallbackReminderDue` cadence | `SharedPreferences` | `PolicyTest` | Pending device |
| Pause during calls (`call`) | `true` | On / Off | Suppresses alerts during active call | `SharedPreferences` | - | Pending device |
| Pause in Battery Saver (`battery`) | `false` | On / Off | Suppresses alerts in Battery Saver | `SharedPreferences` | - | Pending device |
| Quiet hours (`quiet`) | `false` (22:00-07:00) | On / Off + schedule | Defers alerts until quiet window ends | `SharedPreferences` | `PolicyTest` | Pending device |
| Theme (`themeMode`) | Follow system | System, Light, Dark | Applies `ThemePalette` across UI | `SharedPreferences` | Instrumentation | Pending device |
| Dynamic color (`dynamicColor`) | `false` | On / Off | Uses Android 12+ system accent colors | `SharedPreferences` | - | Pending device |
| Reduced motion (`reducedMotion`) | `false` | On / Off | Minimizes visual transitions | `SharedPreferences` | - | Pending device |
| History retention (`retentionDays`) | 30 days | 7, 30, 90, Unlimited | Prunes old DB rows & bounds `recent()` | `SharedPreferences` + `History` | `HistoryMigrationTest` | Pending device |
| Overall & app budgets | Off (0 MB) | Daily / Monthly MB | Triggers 80% & 100% deduplicated notifications | `SharedPreferences` | `UsageTest`, `AppBudgetStoreTest` | Pending device |
