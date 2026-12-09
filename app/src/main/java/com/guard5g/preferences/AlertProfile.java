package com.guard5g.preferences;

import android.content.SharedPreferences;

/** Smart alert profile presets and Custom fallback handling. */
public final class AlertProfile {
    public record Config(
            String id,
            String label,
            String summary,
            int dropSeconds,
            int recoverySeconds,
            int reminderMinutes,
            boolean recoveryAlert,
            boolean outageAlert
    ) { }

    public static final Config SENSITIVE = new Config(
            GuardPrefs.PROFILE_SENSITIVE, "Sensitive",
            "3 s drop - 5 s recovery - 3 min reminders - recovery & outage on",
            3, 5, 3, true, true);

    public static final Config BALANCED = new Config(
            GuardPrefs.PROFILE_BALANCED, "Balanced",
            "5 s drop - 10 s recovery - 5 min reminders - recovery & outage off",
            5, 10, 5, false, false);

    public static final Config MINIMAL = new Config(
            GuardPrefs.PROFILE_MINIMAL, "Minimal",
            "15 s drop - 20 s recovery - 15 min reminders - recovery & outage off",
            15, 20, 15, false, false);

    private AlertProfile() { }

    public static Config[] presets() {
        return new Config[]{SENSITIVE, BALANCED, MINIMAL};
    }

    public static Config byId(String id) {
        if (GuardPrefs.PROFILE_SENSITIVE.equals(id)) return SENSITIVE;
        if (GuardPrefs.PROFILE_MINIMAL.equals(id)) return MINIMAL;
        return BALANCED;
    }

    public static void apply(SharedPreferences prefs, Config profile) {
        prefs.edit()
                .putString(GuardPrefs.KEY_ALERT_PROFILE, profile.id())
                .putInt(GuardPrefs.KEY_DROP_SECONDS, profile.dropSeconds())
                .putInt(GuardPrefs.KEY_RECOVERY_SECONDS, profile.recoverySeconds())
                .putInt(GuardPrefs.KEY_REMINDER_MINUTES, profile.reminderMinutes())
                .putBoolean(GuardPrefs.KEY_RECOVERY_ALERT, profile.recoveryAlert())
                .putBoolean(GuardPrefs.KEY_OUTAGE_ALERT, profile.outageAlert())
                .apply();
    }

    public static String resolveProfile(SharedPreferences prefs) {
        if (!prefs.contains(GuardPrefs.KEY_ALERT_PROFILE)) {
            boolean hasLegacyCustom = prefs.contains(GuardPrefs.KEY_DROP_SECONDS)
                    || prefs.contains(GuardPrefs.KEY_RECOVERY_SECONDS)
                    || prefs.contains(GuardPrefs.KEY_REMINDER_MINUTES);
            if (!hasLegacyCustom) return GuardPrefs.PROFILE_BALANCED;
            int drop = prefs.getInt(GuardPrefs.KEY_DROP_SECONDS, 5);
            int rec = prefs.getInt(GuardPrefs.KEY_RECOVERY_SECONDS, 10);
            int rem = prefs.getInt(GuardPrefs.KEY_REMINDER_MINUTES, 5);
            boolean recAlert = prefs.getBoolean(GuardPrefs.KEY_RECOVERY_ALERT, false);
            boolean outAlert = prefs.getBoolean(GuardPrefs.KEY_OUTAGE_ALERT, false);
            for (Config preset : presets()) {
                if (preset.dropSeconds() == drop && preset.recoverySeconds() == rec
                        && preset.reminderMinutes() == rem && preset.recoveryAlert() == recAlert
                        && preset.outageAlert() == outAlert) {
                    return preset.id();
                }
            }
            return GuardPrefs.PROFILE_CUSTOM;
        }
        return prefs.getString(GuardPrefs.KEY_ALERT_PROFILE, GuardPrefs.PROFILE_BALANCED);
    }

    public static void markCustom(SharedPreferences prefs) {
        prefs.edit().putString(GuardPrefs.KEY_ALERT_PROFILE, GuardPrefs.PROFILE_CUSTOM).apply();
    }
}
