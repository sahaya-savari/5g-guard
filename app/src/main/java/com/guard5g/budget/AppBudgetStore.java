package com.guard5g.budget;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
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
            String packageName,
            boolean sharedUid,
            long dailyMb,
            long monthlyMb,
            int warnPercent
    ) {
        public AppBudget(int uid, String label, long dailyMb, long monthlyMb, int warnPercent) {
            this(uid, label, null, false, dailyMb, monthlyMb, warnPercent);
        }
    }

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

    public static boolean replaceAllSync(Context context, List<AppBudget> budgets) {
        List<AppBudget> clean = new ArrayList<>();
        if (budgets != null) {
            for (AppBudget b : budgets) {
                if (b.dailyMb() > 0 || b.monthlyMb() > 0) clean.add(b);
            }
        }
        return prefs(context).edit().clear().putString(KEY_BUDGETS, toJson(clean)).commit();
    }

    public static boolean mergeSync(Context context, List<AppBudget> incoming) {
        if (incoming == null || incoming.isEmpty()) return true;
        List<AppBudget> all = new ArrayList<>(list(context));
        for (AppBudget budget : incoming) {
            if (budget.dailyMb() <= 0 && budget.monthlyMb() <= 0) continue;
            all.removeIf(b -> b.uid() == budget.uid());
            all.add(budget);
        }
        return prefs(context).edit().putString(KEY_BUDGETS, toJson(all)).commit();
    }

    public enum IdentityKind { VERIFIED_APP, SHARED_UID, SYSTEM_UID, UNIDENTIFIED_UID, MISMATCH_OR_UNINSTALLED }

    /** Classifies how reliably a stored budget still matches the live UID on the device. */
    public static IdentityKind inspectUidIdentity(PackageManager pm, AppBudget budget) {
        if (budget == null || budget.uid() < 0) return IdentityKind.MISMATCH_OR_UNINSTALLED;
        if (pm == null) return IdentityKind.MISMATCH_OR_UNINSTALLED;
        String[] pkgs;
        try {
            pkgs = pm.getPackagesForUid(budget.uid());
        } catch (RuntimeException ignored) {
            return IdentityKind.MISMATCH_OR_UNINSTALLED;
        }
        String storedPkg = budget.packageName();
        if (storedPkg != null && !storedPkg.isEmpty()) {
            if (pkgs == null || pkgs.length == 0) return IdentityKind.MISMATCH_OR_UNINSTALLED;
            for (String p : pkgs) {
                if (storedPkg.equals(p)) {
                    return budget.sharedUid() || pkgs.length > 1
                            ? IdentityKind.SHARED_UID : IdentityKind.VERIFIED_APP;
                }
            }
            return IdentityKind.MISMATCH_OR_UNINSTALLED;
        }
        // Special Android NetworkStats UIDs or OS system UIDs (< FIRST_APPLICATION_UID = 10000).
        if (budget.uid() < android.os.Process.FIRST_APPLICATION_UID) {
            return IdentityKind.SYSTEM_UID;
        }
        // Unidentified/legacy app UID (10000+): only still matches if no app package now owns that UID.
        return (pkgs == null || pkgs.length == 0)
                ? IdentityKind.UNIDENTIFIED_UID
                : IdentityKind.MISMATCH_OR_UNINSTALLED;
    }

    /** Checks if the configured budget still belongs to the same package or system/unidentified UID. */
    public static boolean matchesCurrentUidIdentity(PackageManager pm, AppBudget budget) {
        return inspectUidIdentity(pm, budget) != IdentityKind.MISMATCH_OR_UNINSTALLED;
    }

    public static int threshold(long usedBytes, long limitMb, int warnPercent) {
        if (limitMb <= 0 || usedBytes < 0) return 0;
        long maxSafeMb = Long.MAX_VALUE / 1_000_000L;
        long limitBytes = limitMb >= maxSafeMb ? Long.MAX_VALUE : limitMb * 1_000_000L;
        if (usedBytes >= limitBytes) return 100;
        int pct = Math.max(1, Math.min(99, warnPercent <= 0 ? 80 : warnPercent));
        long warnBytes = (limitBytes / 100L) * pct + ((limitBytes % 100L) * pct) / 100L;
        return usedBytes >= warnBytes ? pct : 0;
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
        if (raw == null || raw.isEmpty() || "[]".equals(raw)) return result;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            try {
                result.add(parseLine(line));
            } catch (IllegalArgumentException ignored) { }
        }
        return result;
    }

    public static List<AppBudget> parseStrict(String raw) {
        List<AppBudget> result = new ArrayList<>();
        if (raw == null || raw.isEmpty() || "[]".equals(raw)) return result;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            result.add(parseLine(line));
        }
        return result;
    }

    private static AppBudget parseLine(String line) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 5) throw new IllegalArgumentException("Malformed app budget entry.");
        int uid = Integer.parseInt(parts[0]);
        if (uid < 0) throw new IllegalArgumentException("Invalid app budget UID.");
        String label = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        long daily = Long.parseLong(parts[2]);
        long monthly = Long.parseLong(parts[3]);
        int warn = Integer.parseInt(parts[4]);
        if (daily < 0 || monthly < 0 || warn < 1 || warn > 99) {
            throw new IllegalArgumentException("Invalid app budget limits or warning percent.");
        }
        String pkg = parts.length >= 6 && !parts[5].isEmpty()
                ? new String(Base64.getUrlDecoder().decode(parts[5]), StandardCharsets.UTF_8)
                : null;
        boolean shared = parts.length >= 7 && Boolean.parseBoolean(parts[6]);
        return new AppBudget(uid, label, pkg, shared, daily, monthly, warn);
    }

    public static String toJson(List<AppBudget> budgets) {
        StringBuilder sb = new StringBuilder();
        for (AppBudget b : budgets) {
            if (sb.length() > 0) sb.append('\n');
            String encodedLabel = Base64.getUrlEncoder().encodeToString(
                    (b.label() == null ? "" : b.label()).getBytes(StandardCharsets.UTF_8));
            String encodedPkg = b.packageName() == null ? "" : Base64.getUrlEncoder().encodeToString(
                    b.packageName().getBytes(StandardCharsets.UTF_8));
            sb.append(b.uid()).append('|')
                    .append(encodedLabel).append('|')
                    .append(b.dailyMb()).append('|')
                    .append(b.monthlyMb()).append('|')
                    .append(b.warnPercent()).append('|')
                    .append(encodedPkg).append('|')
                    .append(b.sharedUid());
        }
        return sb.toString();
    }
}
