package com.guard5g.budget;

import android.content.SharedPreferences;
import com.guard5g.preferences.GuardPrefs;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** User-configured local mobile plan assistant (strictly independent of carrier billing systems). */
public final class MobilePlanStore {
    public enum PlanType {
        NONE("none", "No plan configured"),
        UNLIMITED_5G_DAILY("unlimited_5g_daily", "Unlimited 5G + daily allowance"),
        FIXED_DAILY("fixed_daily", "Fixed daily allowance"),
        FIXED_MONTHLY("fixed_monthly", "Fixed monthly allowance"),
        CUSTOM_CYCLE("custom_cycle", "Custom validity / cycle allowance"),
        UNLIMITED_NO_LIMIT("unlimited_no_limit", "Unlimited plan (no allowance cap)");

        public final String id;
        public final String label;
        PlanType(String id, String label) { this.id = id; this.label = label; }

        public static PlanType fromId(String id) {
            if (id != null) {
                for (PlanType t : values()) if (t.id.equals(id)) return t;
            }
            return NONE;
        }
    }

    public record PlanConfig(
            PlanType type,
            String planName,
            long dailyAllowanceMb,
            long cycleAllowanceMb,
            int validityDays,
            long startEpochDay,
            int resetDay,
            int resetHour,
            int warnPercent,
            int subscriptionId,
            String notes
    ) { }

    public record Progress(
            PlanConfig config,
            Long androidReportedDayBytes,
            Long androidReportedCycleBytes,
            long estimatedFallbackBytes,
            long remainingDays,
            LocalDate renewalDate,
            long dailyAllowanceBytes,
            long cycleAllowanceBytes,
            Long estimatedRemainingDailyBytes,
            Long estimatedRemainingCycleBytes
    ) { }

    private MobilePlanStore() { }

    public static PlanConfig load(SharedPreferences prefs) {
        PlanType type = PlanType.fromId(prefs.getString(GuardPrefs.KEY_PLAN_TYPE, PlanType.NONE.id));
        String name = prefs.getString(GuardPrefs.KEY_PLAN_NAME, "");
        long dailyMb = prefs.getLong(GuardPrefs.KEY_BUDGET_DAILY_MB, 0L);
        long cycleMb = prefs.getLong(GuardPrefs.KEY_BUDGET_MONTHLY_MB, 0L);
        int validity = prefs.getInt(GuardPrefs.KEY_PLAN_VALIDITY_DAYS, 28);
        long startDay = prefs.getLong(GuardPrefs.KEY_PLAN_START_EPOCH_DAY, LocalDate.now().toEpochDay());
        int resetDay = prefs.getInt(GuardPrefs.KEY_RESET_DAY, 1);
        int resetHour = prefs.getInt(GuardPrefs.KEY_PLAN_RESET_HOUR, 0);
        int warnPct = prefs.getInt(GuardPrefs.KEY_PLAN_WARN_PERCENT, 80);
        int subId = prefs.getInt(GuardPrefs.KEY_PLAN_SUBSCRIPTION_ID, -1);
        String notes = prefs.getString(GuardPrefs.KEY_PLAN_NOTES, "");
        return new PlanConfig(type, name, dailyMb, cycleMb, validity, startDay, resetDay, resetHour, warnPct, subId, notes);
    }

    public static void save(SharedPreferences prefs, PlanConfig cfg) {
        prefs.edit()
                .putString(GuardPrefs.KEY_PLAN_TYPE, cfg.type().id)
                .putString(GuardPrefs.KEY_PLAN_NAME, cfg.planName() == null ? "" : cfg.planName().trim())
                .putLong(GuardPrefs.KEY_BUDGET_DAILY_MB, Math.max(0L, cfg.dailyAllowanceMb()))
                .putLong(GuardPrefs.KEY_BUDGET_MONTHLY_MB, Math.max(0L, cfg.cycleAllowanceMb()))
                .putInt(GuardPrefs.KEY_PLAN_VALIDITY_DAYS, Math.max(1, Math.min(366, cfg.validityDays())))
                .putLong(GuardPrefs.KEY_PLAN_START_EPOCH_DAY, cfg.startEpochDay())
                .putInt(GuardPrefs.KEY_RESET_DAY, Math.max(1, Math.min(31, cfg.resetDay())))
                .putInt(GuardPrefs.KEY_PLAN_RESET_HOUR, Math.max(0, Math.min(23, cfg.resetHour())))
                .putInt(GuardPrefs.KEY_PLAN_WARN_PERCENT, Math.max(10, Math.min(99, cfg.warnPercent())))
                .putInt(GuardPrefs.KEY_PLAN_SUBSCRIPTION_ID, cfg.subscriptionId())
                .putString(GuardPrefs.KEY_PLAN_NOTES, cfg.notes() == null ? "" : cfg.notes().trim())
                .apply();
    }

    public static Progress evaluate(PlanConfig cfg, Long dayBytes, Long cycleBytes,
                                    long fallbackBytes, LocalDate today) {
        LocalDate start = LocalDate.ofEpochDay(cfg.startEpochDay());
        LocalDate renewal = start.plusDays(Math.max(1, cfg.validityDays()));
        long remainingDays = Math.max(0L, ChronoUnit.DAYS.between(today, renewal));
        long dailyCap = cfg.dailyAllowanceMb() > 0 ? cfg.dailyAllowanceMb() * 1_000_000L : 0L;
        long cycleCap = cfg.cycleAllowanceMb() > 0 ? cfg.cycleAllowanceMb() * 1_000_000L : 0L;
        Long remDay = (dailyCap > 0 && dayBytes != null) ? Math.max(0L, dailyCap - dayBytes) : null;
        Long remCycle = (cycleCap > 0 && cycleBytes != null) ? Math.max(0L, cycleCap - cycleBytes) : null;
        return new Progress(cfg, dayBytes, cycleBytes, Math.max(0L, fallbackBytes),
                remainingDays, renewal, dailyCap, cycleCap, remDay, remCycle);
    }
}
