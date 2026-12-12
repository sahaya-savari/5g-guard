package com.guard5g.backup;

import com.guard5g.ActivityData;
import com.guard5g.History;
import com.guard5g.analytics.SignalAnalytics;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.preferences.GuardPrefs;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Versioned, validated local backup serializer and parser.
 * Uses pure-Java Base64-escaped records with a strict size limit, schema check,
 * and pre-commit full validation.
 */
public final class BackupManager {
    public static final int CURRENT_SCHEMA = 3;
    public static final int MAX_BACKUP_BYTES = 8 * 1024 * 1024;
    private static final String HEADER = "5GGUARD-BACKUP-V1";

    private static final Set<String> BOOLEAN_PREFS = Set.of(
            GuardPrefs.KEY_ONBOARDING_DONE,
            GuardPrefs.KEY_CHECK_IN,
            GuardPrefs.KEY_RECOVERY_ALERT,
            GuardPrefs.KEY_OUTAGE_ALERT,
            GuardPrefs.KEY_ROAMING_ALERT,
            GuardPrefs.KEY_QUIET,
            GuardPrefs.KEY_CALL_PAUSE,
            GuardPrefs.KEY_BATTERY_PAUSE,
            GuardPrefs.KEY_DYNAMIC_COLOR,
            GuardPrefs.KEY_REDUCED_MOTION,
            GuardPrefs.KEY_WEEKLY_SUMMARY,
            GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED,
            GuardPrefs.KEY_USAGE_INSIGHTS,
            GuardPrefs.KEY_HOME_COMPACT,
            GuardPrefs.KEY_HOME_SHOW_TODAY,
            GuardPrefs.KEY_HOME_SHOW_BUDGET,
            GuardPrefs.KEY_HOME_SHOW_INCIDENTS,
            "showAdaptiveTips",
            "budgetDaily"
    );

    private static final Set<String> INT_PREFS = Set.of(
            GuardPrefs.KEY_DROP_SECONDS,
            GuardPrefs.KEY_RECOVERY_SECONDS,
            GuardPrefs.KEY_REMINDER_MINUTES,
            GuardPrefs.KEY_QUIET_START,
            GuardPrefs.KEY_QUIET_END,
            GuardPrefs.KEY_THEME_MODE,
            GuardPrefs.KEY_RETENTION_DAYS,
            GuardPrefs.KEY_RESET_DAY,
            GuardPrefs.KEY_BACKUP_REMINDER_DAYS,
            GuardPrefs.KEY_PLAN_VALIDITY_DAYS,
            GuardPrefs.KEY_PLAN_RESET_HOUR,
            GuardPrefs.KEY_PLAN_WARN_PERCENT,
            GuardPrefs.KEY_PLAN_SUBSCRIPTION_ID
    );

    private static final Set<String> LONG_PREFS = Set.of(
            GuardPrefs.KEY_BUDGET_DAILY_MB,
            GuardPrefs.KEY_BUDGET_MONTHLY_MB,
            GuardPrefs.KEY_PLAN_START_EPOCH_DAY,
            GuardPrefs.KEY_LAST_BACKUP_AT,
            "budgetMb"
    );

    private static final Set<String> STRING_PREFS = Set.of(
            GuardPrefs.KEY_ALERT_PROFILE,
            GuardPrefs.KEY_SPEED_TEST_SERVER_URL,
            GuardPrefs.KEY_SPEED_TEST_SERVER_NAME,
            GuardPrefs.KEY_PLAN_TYPE,
            GuardPrefs.KEY_PLAN_NAME,
            GuardPrefs.KEY_PLAN_NOTES
    );

    public record BackupData(
            int schemaVersion,
            String appVersion,
            long exportedAtWall,
            Map<String, String> preferences,
            String appBudgetsRaw,
            List<History.Entry> events,
            List<ActivityData.Interval> observations,
            List<ActivityData.Gap> gaps,
            List<History.SpeedTestEntry> speedTests,
            List<History.SimInfo> simLabels,
            History.ClockState clockState,
            List<SignalAnalytics.Sample> signalSamples
    ) {
        public BackupData(
                int schemaVersion,
                String appVersion,
                long exportedAtWall,
                Map<String, String> preferences,
                String appBudgetsRaw,
                List<History.Entry> events,
                List<ActivityData.Interval> observations,
                List<ActivityData.Gap> gaps
        ) {
            this(schemaVersion, appVersion, exportedAtWall, preferences, appBudgetsRaw,
                    events, observations, gaps, List.of(), List.of(), null, List.of());
        }

        public BackupData(
                int schemaVersion,
                String appVersion,
                long exportedAtWall,
                Map<String, String> preferences,
                String appBudgetsRaw,
                List<History.Entry> events,
                List<ActivityData.Interval> observations,
                List<ActivityData.Gap> gaps,
                List<History.SpeedTestEntry> speedTests,
                List<History.SimInfo> simLabels,
                History.ClockState clockState
        ) {
            this(schemaVersion, appVersion, exportedAtWall, preferences, appBudgetsRaw,
                    events, observations, gaps, speedTests, simLabels, clockState, List.of());
        }
    }

    public record Preview(
            int schemaVersion,
            String appVersion,
            long exportedAtWall,
            int preferenceCount,
            int eventCount,
            int observationCount,
            int gapCount,
            int speedTestCount,
            int simLabelCount,
            int signalSampleCount,
            boolean settingsOnly
    ) {
        public Preview(int schemaVersion, String appVersion, long exportedAtWall, int preferenceCount,
                       int eventCount, int observationCount, int gapCount, int speedTestCount, int simLabelCount) {
            this(schemaVersion, appVersion, exportedAtWall, preferenceCount, eventCount, observationCount,
                    gapCount, speedTestCount, simLabelCount, 0,
                    eventCount == 0 && observationCount == 0 && gapCount == 0 && speedTestCount == 0);
        }
    }

    public record ValidatedRestore(
            Map<String, Object> typedPreferences,
            List<AppBudgetStore.AppBudget> appBudgets,
            BackupData data
    ) { }

    private BackupManager() { }

    public static boolean isAllowedPreferenceKey(String rawKey) {
        return BOOLEAN_PREFS.contains(rawKey)
                || INT_PREFS.contains(rawKey)
                || LONG_PREFS.contains(rawKey)
                || STRING_PREFS.contains(rawKey);
    }

    public static String serialize(BackupData data) {
        StringBuilder sb = new StringBuilder();
        sb.append(HEADER).append('|').append(CURRENT_SCHEMA).append('|')
                .append(b64(data.appVersion())).append('|')
                .append(data.exportedAtWall()).append('\n');
        for (var entry : data.preferences().entrySet()) {
            sb.append("P|").append(b64(entry.getKey())).append('|').append(b64(entry.getValue())).append('\n');
        }
        if (data.appBudgetsRaw() != null && !data.appBudgetsRaw().isEmpty()) {
            sb.append("B|").append(b64(data.appBudgetsRaw())).append('\n');
        }
        for (History.Entry e : data.events()) {
            sb.append("E|").append(e.time()).append('|')
                    .append(b64(e.title())).append('|')
                    .append(e.end() == null ? "" : e.end()).append('|')
                    .append(b64(e.suppression())).append('|')
                    .append(b64(e.eventType())).append('|')
                    .append(b64(e.oldState())).append('|')
                    .append(b64(e.newState())).append('|')
                    .append(e.subscription() == null ? "" : e.subscription()).append('|')
                    .append(b64(e.source())).append('|')
                    .append(b64(e.incidentId())).append('|')
                    .append(e.clockOffset()).append('\n');
        }
        for (ActivityData.Interval iv : data.observations()) {
            sb.append("O|").append(iv.start()).append('|').append(iv.end()).append('|')
                    .append(b64(iv.connection())).append('|').append(iv.clockOffset()).append('|')
                    .append(iv.subscriptionId() == null ? "" : iv.subscriptionId()).append('\n');
        }
        for (ActivityData.Gap g : data.gaps()) {
            sb.append("G|").append(g.start()).append('|').append(g.end()).append('|')
                    .append(g.clockOffset()).append('\n');
        }
        if (data.speedTests() != null) {
            for (History.SpeedTestEntry st : data.speedTests()) {
                sb.append("T|").append(st.time()).append('|')
                        .append(b64(st.provider())).append('|')
                        .append(b64(st.serverName())).append('|')
                        .append(b64(st.serverUrl())).append('|')
                        .append(b64(st.connectionType())).append('|')
                        .append(b64(st.carrier())).append('|')
                        .append(b64(st.mode())).append('|')
                        .append(st.downloadMbps()).append('|')
                        .append(st.uploadMbps()).append('|')
                        .append(st.latencyMs()).append('|')
                        .append(st.jitterMs()).append('|')
                        .append(st.bytesTransferred()).append('|')
                        .append(st.durationMs()).append('|')
                        .append(b64(st.notes())).append('\n');
            }
        }
        if (data.simLabels() != null) {
            for (History.SimInfo sim : data.simLabels()) {
                sb.append("M|").append(sim.subscriptionId()).append('|')
                        .append(b64(sim.label())).append('|')
                        .append(sim.updatedAt()).append('\n');
            }
        }
        if (data.signalSamples() != null) {
            for (SignalAnalytics.Sample s : data.signalSamples()) {
                sb.append("S|").append(s.time()).append('|')
                        .append(b64(s.tech())).append('|')
                        .append(b64(s.source())).append('|')
                        .append(s.rsrp()).append('|')
                        .append(s.rsrq()).append('|')
                        .append(s.sinr()).append('|')
                        .append(s.level()).append('|')
                        .append(s.clockOffset()).append('|')
                        .append(s.subscriptionId() == null ? "" : s.subscriptionId()).append('\n');
            }
        }
        if (data.clockState() != null) {
            sb.append("C|").append(data.clockState().clockOffset()).append('|')
                    .append(data.clockState().needsReconcile()).append('\n');
        }
        String result = sb.toString();
        if (result.getBytes(StandardCharsets.UTF_8).length > MAX_BACKUP_BYTES) {
            throw new IllegalArgumentException("Backup exceeds the 8 MB size limit; prune older history first.");
        }
        return result;
    }

    public static BackupData parse(String raw) {
        if (raw == null || raw.isEmpty()) throw new IllegalArgumentException("Backup file is empty.");
        if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BACKUP_BYTES) {
            throw new IllegalArgumentException("Backup file exceeds the 8 MB safety limit.");
        }
        String[] lines = raw.split("\n");
        if (lines.length == 0) throw new IllegalArgumentException("Invalid backup header.");
        String[] head = lines[0].split("\\|", -1);
        if (head.length < 4 || !HEADER.equals(head[0])) {
            throw new IllegalArgumentException("Unsupported or invalid backup format.");
        }
        int schema = Integer.parseInt(head[1]);
        if (schema < 1 || schema > CURRENT_SCHEMA) {
            throw new IllegalArgumentException("Unsupported future backup schema version: " + schema);
        }
        String appVersion = unb64(head[2]);
        long exportedAt = Long.parseLong(head[3]);
        if (exportedAt < 0L) throw new IllegalArgumentException("Invalid backup timestamp.");

        Map<String, String> prefs = new LinkedHashMap<>();
        String appBudgets = "";
        List<History.Entry> events = new ArrayList<>();
        List<ActivityData.Interval> observations = new ArrayList<>();
        List<ActivityData.Gap> gaps = new ArrayList<>();
        List<History.SpeedTestEntry> speedTests = new ArrayList<>();
        List<History.SimInfo> simLabels = new ArrayList<>();
        List<SignalAnalytics.Sample> signalSamples = new ArrayList<>();
        History.ClockState clockState = null;

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\|", -1);
            switch (p[0]) {
                case "P" -> {
                    if (p.length < 3) throw new IllegalArgumentException("Malformed preference record.");
                    prefs.put(unb64(p[1]), unb64(p[2]));
                }
                case "B" -> {
                    if (p.length < 2) throw new IllegalArgumentException("Malformed budget record.");
                    appBudgets = unb64(p[1]);
                }
                case "E" -> {
                    if (p.length < 11) throw new IllegalArgumentException("Malformed event record.");
                    long t = Long.parseLong(p[1]);
                    Long end = p[3].isEmpty() ? null : Long.parseLong(p[3]);
                    if (t < 0 || (end != null && end < t)) {
                        throw new IllegalArgumentException("Invalid event timestamp.");
                    }
                    long clockOff = p.length >= 12 && !p[11].isEmpty() ? Long.parseLong(p[11]) : 0L;
                    events.add(new History.Entry(
                            t, unb64(p[2]), end,
                            unb64Nullable(p[4]), unb64Nullable(p[5]),
                            unb64Nullable(p[6]), unb64Nullable(p[7]),
                            p[8].isEmpty() ? null : Integer.parseInt(p[8]),
                            unb64Nullable(p[9]), unb64Nullable(p[10]), clockOff));
                }
                case "O" -> {
                    if (p.length < 5) throw new IllegalArgumentException("Malformed observation record.");
                    long s = Long.parseLong(p[1]);
                    long e = Long.parseLong(p[2]);
                    String conn = unb64(p[3]);
                    if (s < 0 || e <= s || conn.isEmpty()) {
                        throw new IllegalArgumentException("Invalid observation record dimensions.");
                    }
                    Integer sub = p.length >= 6 && !p[5].isEmpty() ? Integer.parseInt(p[5]) : null;
                    observations.add(new ActivityData.Interval(s, e, conn, Long.parseLong(p[4]), sub));
                }
                case "G" -> {
                    if (p.length < 4) throw new IllegalArgumentException("Malformed gap record.");
                    long s = Long.parseLong(p[1]);
                    long e = Long.parseLong(p[2]);
                    if (s < 0 || e < s) throw new IllegalArgumentException("Invalid gap record dimensions.");
                    gaps.add(new ActivityData.Gap(s, e, Long.parseLong(p[3])));
                }
                case "T" -> {
                    if (p.length < 14) throw new IllegalArgumentException("Malformed speed-test record.");
                    long time = Long.parseLong(p[1]);
                    double dl = Double.parseDouble(p[8]);
                    double ul = Double.parseDouble(p[9]);
                    double lat = Double.parseDouble(p[10]);
                    double jit = Double.parseDouble(p[11]);
                    long bytes = Long.parseLong(p[12]);
                    long dur = Long.parseLong(p[13]);
                    if (time < 0 || dl < 0 || ul < 0 || lat < 0 || bytes < 0 || dur < 0) {
                        throw new IllegalArgumentException("Invalid speed-test measurement values.");
                    }
                    String notes = p.length >= 15 ? unb64Nullable(p[14]) : null;
                    speedTests.add(new History.SpeedTestEntry(
                            0L, time, unb64(p[2]), unb64(p[3]), unb64(p[4]),
                            unb64(p[5]), unb64Nullable(p[6]), unb64(p[7]),
                            dl, ul, lat, jit, bytes, dur, notes));
                }
                case "M" -> {
                    if (p.length < 4) throw new IllegalArgumentException("Malformed SIM label record.");
                    int subId = Integer.parseInt(p[1]);
                    String lbl = unb64(p[2]);
                    long upd = Long.parseLong(p[3]);
                    if (subId < 0 || lbl.isEmpty() || upd < 0) {
                        throw new IllegalArgumentException("Invalid SIM label record.");
                    }
                    simLabels.add(new History.SimInfo(subId, lbl, upd));
                }
                case "S" -> {
                    if (p.length < 9) throw new IllegalArgumentException("Malformed signal sample record.");
                    long time = Long.parseLong(p[1]);
                    String tech = unb64(p[2]);
                    String src = unb64(p[3]);
                    if (time < 0 || tech.isEmpty() || src.isEmpty()) {
                        throw new IllegalArgumentException("Invalid signal sample record.");
                    }
                    Integer sub = p.length >= 10 && !p[9].isEmpty() ? Integer.parseInt(p[9]) : null;
                    signalSamples.add(new SignalAnalytics.Sample(
                            time, tech, src,
                            Integer.parseInt(p[4]), Integer.parseInt(p[5]),
                            Integer.parseInt(p[6]), Integer.parseInt(p[7]),
                            Long.parseLong(p[8]), sub));
                }
                case "C" -> {
                    if (p.length < 3) throw new IllegalArgumentException("Malformed clock-state record.");
                    clockState = new History.ClockState(Long.parseLong(p[1]), parseStrictBoolean(p[2]));
                }
                default -> throw new IllegalArgumentException("Malformed record in backup file.");
            }
        }
        return new BackupData(schema, appVersion, exportedAt, prefs, appBudgets,
                events, observations, gaps, speedTests, simLabels, clockState, signalSamples);
    }

    /** Validates every preference and app budget BEFORE modifying any live database or prefs. */
    public static ValidatedRestore validateForRestore(BackupData data) {
        if (data == null) throw new IllegalArgumentException("Backup data is missing.");
        Map<String, Object> typedPrefs = new LinkedHashMap<>();
        for (var entry : data.preferences().entrySet()) {
            String typedKey = entry.getKey();
            String val = entry.getValue();
            if (typedKey == null || typedKey.length() < 3 || typedKey.charAt(1) != ':') {
                throw new IllegalArgumentException("Invalid preference key format: " + typedKey);
            }
            char type = typedKey.charAt(0);
            String key = typedKey.substring(2);
            if (!isAllowedPreferenceKey(key)) {
                throw new IllegalArgumentException("Unsupported or internal preference key in backup: " + key);
            }
            switch (type) {
                case 'B' -> {
                    if (!BOOLEAN_PREFS.contains(key)) {
                        throw new IllegalArgumentException("Preference type mismatch for " + key);
                    }
                    typedPrefs.put(key, parseStrictBoolean(val));
                }
                case 'I' -> {
                    if (!INT_PREFS.contains(key)) {
                        throw new IllegalArgumentException("Preference type mismatch for " + key);
                    }
                    int iv = Integer.parseInt(val);
                    validateIntRange(key, iv);
                    typedPrefs.put(key, iv);
                }
                case 'L' -> {
                    if (!LONG_PREFS.contains(key)) {
                        throw new IllegalArgumentException("Preference type mismatch for " + key);
                    }
                    long lv = Long.parseLong(val);
                    if (lv < 0L) throw new IllegalArgumentException("Negative long preference for " + key);
                    typedPrefs.put(key, lv);
                }
                case 'S' -> {
                    if (!STRING_PREFS.contains(key)) {
                        throw new IllegalArgumentException("Preference type mismatch for " + key);
                    }
                    if (val == null) throw new IllegalArgumentException("Null string preference for " + key);
                    typedPrefs.put(key, val);
                }
                default -> throw new IllegalArgumentException("Unknown preference type prefix: " + type);
            }
        }
        List<AppBudgetStore.AppBudget> budgets = AppBudgetStore.parseStrict(data.appBudgetsRaw());
        return new ValidatedRestore(typedPrefs, budgets, data);
    }

    private static boolean parseStrictBoolean(String val) {
        if ("true".equals(val)) return true;
        if ("false".equals(val)) return false;
        throw new IllegalArgumentException("Invalid boolean value: " + val);
    }

    private static void validateIntRange(String key, int val) {
        switch (key) {
            case GuardPrefs.KEY_THEME_MODE -> {
                if (val < 0 || val > 2) throw new IllegalArgumentException("Invalid theme mode: " + val);
            }
            case GuardPrefs.KEY_RESET_DAY -> {
                if (val < 0 || val > 31) throw new IllegalArgumentException("Invalid reset day: " + val);
            }
            case GuardPrefs.KEY_QUIET_START, GuardPrefs.KEY_QUIET_END -> {
                if (val < 0 || val > 1439) throw new IllegalArgumentException("Invalid quiet time minutes: " + val);
            }
            case GuardPrefs.KEY_RETENTION_DAYS -> {
                if (val != GuardPrefs.RETENTION_UNLIMITED && val <= 0) {
                    throw new IllegalArgumentException("Invalid retention days: " + val);
                }
            }
            default -> {
                if (key.equals(GuardPrefs.KEY_PLAN_SUBSCRIPTION_ID)) return;
        if (val < 0) throw new IllegalArgumentException("Negative value for " + key);
            }
        }
    }

    private static volatile boolean restoreActive;

    public static boolean isRestoreActive() {
        return restoreActive;
    }

    public interface RestoreStorage {
        BackupData captureLiveSnapshot();
        boolean persistRecoverySnapshot(BackupData snapshot);
        BackupData loadRecoverySnapshot();
        boolean deleteRecoverySnapshot();
        boolean setRestoreInProgress(boolean inProgress);
        boolean isRestoreInProgress();
        void restoreDatabase(BackupData data, boolean replace);
        void rollbackDatabase(BackupData snapshot);
        boolean commitPreferences(Map<String, Object> typedPrefs, boolean replace);
        boolean rollbackPreferences(BackupData snapshot);
        boolean commitBudgets(List<AppBudgetStore.AppBudget> budgets, boolean replace);
        boolean rollbackBudgets(BackupData snapshot);
    }

    public record RestoreOutcome(boolean success, String message) { }

    /**
     * Validates incoming data, persists a durable recovery snapshot before any live mutation,
     * marks the in-progress journal, applies DB -> Preferences -> Budgets, and verifies every
     * rollback and cleanup step on failure.
     */
    public static RestoreOutcome executeRestore(BackupData data, boolean replace, RestoreStorage storage) {
        if (storage.isRestoreInProgress()) {
            return new RestoreOutcome(false,
                    "Previous interrupted restore awaits recovery; restart or recover before restoring again");
        }
        ValidatedRestore validated;
        try {
            validated = validateForRestore(data);
        } catch (RuntimeException error) {
            String err = error.getMessage() == null ? "Invalid backup data" : error.getMessage();
            return new RestoreOutcome(false, "Restore rejected: " + err);
        }
        BackupData recoverySnapshot;
        try {
            recoverySnapshot = storage.captureLiveSnapshot();
            if (recoverySnapshot == null || !storage.persistRecoverySnapshot(recoverySnapshot)) {
                storage.deleteRecoverySnapshot();
                return new RestoreOutcome(false, "Restore aborted; could not save recovery snapshot");
            }
        } catch (RuntimeException error) {
            storage.deleteRecoverySnapshot();
            return new RestoreOutcome(false, "Restore aborted; could not save recovery snapshot");
        }
        if (!storage.setRestoreInProgress(true)) {
            storage.deleteRecoverySnapshot();
            return new RestoreOutcome(false, "Restore aborted; could not mark recovery journal");
        }
        restoreActive = true;
        try {
            storage.restoreDatabase(data, replace);
            if (!storage.commitPreferences(validated.typedPreferences(), replace)) {
                throw new IllegalStateException("Failed to save preferences.");
            }
            if (!storage.commitBudgets(validated.appBudgets(), replace)) {
                throw new IllegalStateException("Failed to save application budgets.");
            }
            boolean journalCleared = storage.setRestoreInProgress(false);
            boolean snapshotDeleted = journalCleared && storage.deleteRecoverySnapshot();
            if (!journalCleared || !snapshotDeleted) {
                return new RestoreOutcome(true, replace
                        ? "Backup restored (replaced); temporary recovery cleanup pending"
                        : "Backup merged; temporary recovery cleanup pending");
            }
            return new RestoreOutcome(true, replace ? "Backup restored (replaced)" : "Backup merged");
        } catch (RuntimeException error) {
            try {
                storage.rollbackDatabase(recoverySnapshot);
                boolean prefsRestored = storage.rollbackPreferences(recoverySnapshot);
                boolean budgetsRestored = storage.rollbackBudgets(recoverySnapshot);
                if (!prefsRestored || !budgetsRestored) {
                    return new RestoreOutcome(false, "Restore failed; rollback incomplete");
                }
                if (!storage.setRestoreInProgress(false) || !storage.deleteRecoverySnapshot()) {
                    return new RestoreOutcome(false, "Restore failed; existing data preserved (cleanup pending)");
                }
                return new RestoreOutcome(false, "Restore failed; existing data preserved");
            } catch (RuntimeException rollbackError) {
                return new RestoreOutcome(false, "Restore failed; rollback incomplete");
            }
        } finally {
            restoreActive = false;
        }
    }

    /** Recovers from an unexpected process termination mid-restore if a durable snapshot exists. */
    public static RestoreOutcome recoverInterruptedRestore(RestoreStorage storage) {
        if (!storage.isRestoreInProgress()) {
            return new RestoreOutcome(true, "");
        }
        restoreActive = true;
        try {
            BackupData snapshot = storage.loadRecoverySnapshot();
            if (snapshot == null) {
                return new RestoreOutcome(false, "Previous restore was interrupted and recovery snapshot is unavailable");
            }
            storage.rollbackDatabase(snapshot);
            boolean prefsRestored = storage.rollbackPreferences(snapshot);
            boolean budgetsRestored = storage.rollbackBudgets(snapshot);
            if (!prefsRestored || !budgetsRestored) {
                return new RestoreOutcome(false, "Previous restore was interrupted; rollback incomplete");
            }
            if (!storage.setRestoreInProgress(false) || !storage.deleteRecoverySnapshot()) {
                return new RestoreOutcome(false, "Recovered interrupted restore; cleanup pending");
            }
            return new RestoreOutcome(true, "Recovered interrupted backup restore; previous data restored");
        } catch (RuntimeException error) {
            return new RestoreOutcome(false, "Previous restore was interrupted; recovery failed");
        } finally {
            restoreActive = false;
        }
    }

    public static BackupData exportSettingsOnly(BackupData full) {
        return new BackupData(CURRENT_SCHEMA, full.appVersion(), full.exportedAtWall(),
                full.preferences(), full.appBudgetsRaw(),
                List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of());
    }

    public static boolean isSettingsOnly(BackupData data) {
        if (data == null) return false;
        int sig = data.signalSamples() == null ? 0 : data.signalSamples().size();
        int st = data.speedTests() == null ? 0 : data.speedTests().size();
        return data.events().isEmpty() && data.observations().isEmpty() && data.gaps().isEmpty() && sig == 0 && st == 0;
    }

    public static Preview preview(BackupData data) {
        int stCount = data.speedTests() == null ? 0 : data.speedTests().size();
        int simCount = data.simLabels() == null ? 0 : data.simLabels().size();
        int sigCount = data.signalSamples() == null ? 0 : data.signalSamples().size();
        return new Preview(data.schemaVersion(), data.appVersion(), data.exportedAtWall(),
                data.preferences().size(), data.events().size(), data.observations().size(),
                data.gaps().size(), stCount, simCount, sigCount, isSettingsOnly(data));
    }

    private static String b64(String value) {
        if (value == null) return "";
        return Base64.getUrlEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64(String encoded) {
        if (encoded == null || encoded.isEmpty()) return "";
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
    }

    private static String unb64Nullable(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        return unb64(encoded);
    }
}
