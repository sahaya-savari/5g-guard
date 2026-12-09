package com.guard5g.budget;

import android.content.Context;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Persists optional per-UID / per-app-group warning budgets and alert deduplication state. */
public final class AppBudgetStore {
    private static final String PREFS = "guard_app_budgets";
    private static final String KEY_BUDGETS = "budgets_v1";

    public record AppBudget(
            int uid,
            String label,
            long dailyMb,
            long monthlyMb,
            int warnPercent
    ) { }

    private AppBudgetStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<AppBudget> list(Context context) {
        return parseJson(prefs(context).getString(KEY_BUDGETS, "[]"));
    }

    public static AppBudget find(Context context, int uid) {
        for (AppBudget b : list(context)) {
            if (b.uid() == uid) return b;
        }
        return null;
    }

    public static void save(Context context, AppBudget budget) {
        List<AppBudget> all = new ArrayList<>(list(context));
        all.removeIf(b -> b.uid() == budget.uid());
        if (budget.dailyMb() > 0 || budget.monthlyMb() > 0) {
            all.add(budget);
        }
        prefs(context).edit().putString(KEY_BUDGETS, toJson(all)).apply();
    }

    public static void remove(Context context, int uid) {
        List<AppBudget> all = new ArrayList<>(list(context));
        all.removeIf(b -> b.uid() == uid);
        prefs(context).edit().putString(KEY_BUDGETS, toJson(all)).apply();
    }

    public static void clearAll(Context context) {
        prefs(context).edit().clear().apply();
    }

    public static int threshold(long usedBytes, long limitMb, int warnPercent) {
        if (limitMb <= 0 || usedBytes < 0) return 0;
        long limitBytes = limitMb * 1_000_000L;
        if (usedBytes >= limitBytes) return 100;
        int pct = Math.max(1, Math.min(99, warnPercent <= 0 ? 80 : warnPercent));
        return usedBytes >= (limitBytes * pct) / 100L ? pct : 0;
    }

    public static boolean shouldNotify(Context context, int uid, String kind, String cycle, int level) {
        if (level <= 0) return false;
        SharedPreferences p = prefs(context);
        String cycleKey = "delivered_cycle_" + uid + "_" + kind;
        String levelKey = "delivered_level_" + uid + "_" + kind;
        int prev = cycle.equals(p.getString(cycleKey, "")) ? p.getInt(levelKey, 0) : 0;
        if (level <= prev) return false;
        p.edit().putString(cycleKey, cycle).putInt(levelKey, level).apply();
        return true;
    }

    public static List<AppBudget> parseJson(String raw) {
        List<AppBudget> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            String[] parts = line.split("\\|", -1);
            if (parts.length < 5) continue;
            try {
                int uid = Integer.parseInt(parts[0]);
                String label = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
                long daily = Long.parseLong(parts[2]);
                long monthly = Long.parseLong(parts[3]);
                int warn = Integer.parseInt(parts[4]);
                result.add(new AppBudget(uid, label, daily, monthly, warn));
            } catch (IllegalArgumentException ignored) { }
        }
        return result;
    }

    public static String toJson(List<AppBudget> budgets) {
        StringBuilder sb = new StringBuilder();
        for (AppBudget b : budgets) {
            if (sb.length() > 0) sb.append('\n');
            String encodedLabel = Base64.getUrlEncoder().encodeToString(
                    (b.label() == null ? "" : b.label()).getBytes(StandardCharsets.UTF_8));
            sb.append(b.uid()).append('|')
                    .append(encodedLabel).append('|')
                    .append(b.dailyMb()).append('|')
                    .append(b.monthlyMb()).append('|')
                    .append(b.warnPercent());
        }
        return sb.toString();
    }
}
