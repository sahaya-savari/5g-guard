package com.guard5g.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/** Centralized preference keys, defaults, and upgrade-safe helpers. */
public final class GuardPrefs {
    public static final String PREFS_NAME = "guard";

    public static final String KEY_WAS_MONITORING = "wasMonitoring";
    public static final String KEY_PAUSE_UNTIL = "pauseUntil";
    public static final String KEY_ONBOARDING_DONE = "onboardingDone";

    public static final String KEY_ALERT_PROFILE = "alertProfile";
    public static final String PROFILE_SENSITIVE = "sensitive";
    public static final String PROFILE_BALANCED = "balanced";
    public static final String PROFILE_MINIMAL = "minimal";
    public static final String PROFILE_CUSTOM = "custom";

    public static final String KEY_DROP_SECONDS = "dropSeconds";
    public static final String KEY_RECOVERY_SECONDS = "recoverySeconds";
    public static final String KEY_REMINDER_MINUTES = "reminderMinutes";
    public static final String KEY_CHECK_IN = "checkIn";
    public static final String KEY_RECOVERY_ALERT = "recovery";
    public static final String KEY_OUTAGE_ALERT = "outageAlert";
    public static final String KEY_ROAMING_ALERT = "roamingAlert";

    public static final String KEY_QUIET = "quiet";
    public static final String KEY_QUIET_START = "quietStart";
    public static final String KEY_QUIET_END = "quietEnd";
    public static final String KEY_CALL_PAUSE = "call";
    public static final String KEY_BATTERY_PAUSE = "battery";

    public static final String KEY_THEME_MODE = "themeMode";
    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;
    public static final String KEY_DYNAMIC_COLOR = "dynamicColor";
    public static final String KEY_REDUCED_MOTION = "reducedMotion";

    public static final String KEY_RETENTION_DAYS = "retentionDays";
    public static final int DEFAULT_RETENTION_DAYS = 30;
    public static final int RETENTION_UNLIMITED = -1;

    public static final String KEY_WEEKLY_SUMMARY = "weeklySummary";
    public static final String KEY_LAST_WEEKLY_SUMMARY = "lastWeeklySummary";

    public static final String KEY_RESET_DAY = "resetDay";
    public static final String KEY_BUDGET_DAILY_MB = "budgetDailyMb";
    public static final String KEY_BUDGET_MONTHLY_MB = "budgetMonthlyMb";

    public static final String KEY_SPEED_TEST_SERVER_URL = "speedTestServerUrl";
    public static final String KEY_SPEED_TEST_SERVER_NAME = "speedTestServerName";

    public static final String KEY_SIGNAL_HISTORY_ENABLED = "signalHistoryEnabled";
    public static final String KEY_USAGE_INSIGHTS = "usageInsightsEnabled";
    public static final String KEY_HOME_COMPACT = "homeCompact";
    public static final String KEY_HOME_SHOW_TODAY = "homeShowToday";
    public static final String KEY_HOME_SHOW_BUDGET = "homeShowBudget";
    public static final String KEY_HOME_SHOW_INCIDENTS = "homeShowIncidents";
    public static final String KEY_BACKUP_REMINDER_DAYS = "backupReminderDays";
    public static final String KEY_LAST_BACKUP_AT = "lastBackupAt";

    public static final String KEY_PLAN_TYPE = "planType";
    public static final String KEY_PLAN_NAME = "planName";
    public static final String KEY_PLAN_VALIDITY_DAYS = "planValidityDays";
    public static final String KEY_PLAN_START_EPOCH_DAY = "planStartEpochDay";
    public static final String KEY_PLAN_RESET_HOUR = "planResetHour";
    public static final String KEY_PLAN_WARN_PERCENT = "planWarnPercent";
    public static final String KEY_PLAN_SUBSCRIPTION_ID = "planSubId";
    public static final String KEY_PLAN_NOTES = "planNotes";

    private GuardPrefs() { }

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean shouldShowOnboarding(SharedPreferences prefs) {
        if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) return false;
        boolean existingUser = prefs.contains(KEY_WAS_MONITORING)
                || prefs.contains(KEY_DROP_SECONDS)
                || prefs.contains("budgetMb")
                || prefs.contains(KEY_BUDGET_DAILY_MB)
                || prefs.contains(KEY_BUDGET_MONTHLY_MB);
        if (existingUser) {
            prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply();
            return false;
        }
        return true;
    }

    public static void markOnboardingDone(SharedPreferences prefs) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply();
    }

    public static long retentionMillis(int days) {
        if (days <= 0) return Long.MAX_VALUE;
        return days * 24L * 60L * 60L * 1000L;
    }
}
