package com.guard5g.backup;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import com.guard5g.History;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.preferences.GuardPrefs;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Coordinates SAF backup serialization, validation, durable recovery storage, and rollback. */
public final class BackupController {
    private static final String KEY_RESTORE_IN_PROGRESS = "restoreInProgress";
    private static final String RECOVERY_FILE = "guard_restore_recovery.bak";
    private static final String RECOVERY_TEMP = "guard_restore_recovery.tmp";

    private BackupController() { }

    public static BackupManager.BackupData captureSnapshot(Context context, String appVersion) {
        return captureSnapshot(context, appVersion, false);
    }

    private static BackupManager.BackupData captureSnapshot(Context context, String appVersion, boolean settingsOnly) {
        SharedPreferences prefs = GuardPrefs.get(context);
        Map<String, String> prefMap = new LinkedHashMap<>();
        for (var entry : prefs.getAll().entrySet()) {
            if (!BackupManager.isAllowedPreferenceKey(entry.getKey())) continue;
            Object v = entry.getValue();
            if (v instanceof Boolean b) prefMap.put("B:" + entry.getKey(), Boolean.toString(b));
            else if (v instanceof Integer iv) prefMap.put("I:" + entry.getKey(), Integer.toString(iv));
            else if (v instanceof Long lv) prefMap.put("L:" + entry.getKey(), Long.toString(lv));
            else if (v instanceof String sv) prefMap.put("S:" + entry.getKey(), sv);
        }
        String budgets = AppBudgetStore.toJson(AppBudgetStore.list(context));
        if (settingsOnly) {
            return new BackupManager.BackupData(BackupManager.CURRENT_SCHEMA, appVersion,
                    System.currentTimeMillis(), prefMap, budgets, java.util.List.of(), java.util.List.of(),
                    java.util.List.of(), java.util.List.of(), java.util.List.of(), null, java.util.List.of());
        }
        History history = History.get(context);
        return new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA,
                appVersion,
                System.currentTimeMillis(),
                prefMap,
                budgets,
                history.allEventsForBackup(),
                history.allObservationsForBackup(),
                history.allGapsForBackup(),
                history.allSpeedTestsForBackup(),
                history.knownSims(),
                history.clockStateForBackup(),
                history.allSignalSamplesForBackup());
    }

    public static String exportToUri(Context context, String appVersion, Uri destination) {
        return exportToUri(context, appVersion, destination, false);
    }

    public static String exportToUri(Context context, String appVersion, Uri destination, boolean settingsOnly) {
        try {
            BackupManager.BackupData data = captureSnapshot(context, appVersion, settingsOnly);
            String payload = BackupManager.serialize(data);
            try (var output = Objects.requireNonNull(context.getContentResolver().openOutputStream(destination, "wt"));
                 var writer = new OutputStreamWriter(output, StandardCharsets.UTF_8)) {
                writer.write(payload);
            }
            GuardPrefs.get(context).edit().putLong(GuardPrefs.KEY_LAST_BACKUP_AT, System.currentTimeMillis()).apply();
            return settingsOnly ? "Settings backup saved" : "Backup saved";
        } catch (IOException | RuntimeException error) {
            return error.getMessage() != null && error.getMessage().contains("8 MB")
                    ? error.getMessage() : "Could not save backup";
        }
    }

    public static BackupManager.BackupData readAndValidateUri(Context context, Uri source) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (var input = Objects.requireNonNull(context.getContentResolver().openInputStream(source))) {
            byte[] chunk = new byte[8192];
            int read;
            int total = 0;
            while ((read = input.read(chunk)) != -1) {
                total += read;
                if (total > BackupManager.MAX_BACKUP_BYTES) {
                    throw new IllegalArgumentException("Backup file exceeds the 8 MB safety limit.");
                }
                buffer.write(chunk, 0, read);
            }
        }
        BackupManager.BackupData data = BackupManager.parse(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
        BackupManager.validateForRestore(data);
        return data;
    }

    public static BackupManager.RestoreOutcome recoverIfNeeded(Context context, String appVersion) {
        SharedPreferences prefs = GuardPrefs.get(context);
        if (!prefs.getBoolean(KEY_RESTORE_IN_PROGRESS, false)) {
            return new BackupManager.RestoreOutcome(true, "");
        }
        return History.get(context).runExclusive(
                () -> BackupManager.recoverInterruptedRestore(createRestoreStorage(context, appVersion)));
    }

    public static BackupManager.RestoreOutcome applyRestore(
            Context context, String appVersion, BackupManager.BackupData data, boolean replace) {
        return History.get(context).runExclusive(
                () -> BackupManager.executeRestore(data, replace, createRestoreStorage(context, appVersion)));
    }

    @android.annotation.SuppressLint("ApplySharedPref")
    public static BackupManager.RestoreStorage createRestoreStorage(Context context, String appVersion) {
        SharedPreferences prefs = GuardPrefs.get(context);
        History history = History.get(context);
        File recoveryFile = new File(context.getFilesDir(), RECOVERY_FILE);
        File tempFile = new File(context.getFilesDir(), RECOVERY_TEMP);
        return new BackupManager.RestoreStorage() {
            @Override
            public BackupManager.BackupData captureLiveSnapshot() {
                return captureSnapshot(context, appVersion);
            }

            @Override
            public boolean persistRecoverySnapshot(BackupManager.BackupData snapshot) {
                try {
                    String payload = BackupManager.serialize(snapshot);
                    try (var out = new FileOutputStream(tempFile)) {
                        out.write(payload.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        out.getFD().sync();
                    }
                    if (recoveryFile.exists() && !recoveryFile.delete()) return false;
                    return tempFile.renameTo(recoveryFile);
                } catch (IOException | RuntimeException error) {
                    return false;
                }
            }

            @Override
            public BackupManager.BackupData loadRecoverySnapshot() {
                if (!recoveryFile.isFile()) return null;
                try {
                    byte[] bytes = Files.readAllBytes(recoveryFile.toPath());
                    BackupManager.BackupData parsed = BackupManager.parse(new String(bytes, StandardCharsets.UTF_8));
                    BackupManager.validateForRestore(parsed);
                    return parsed;
                } catch (IOException | RuntimeException error) {
                    return null;
                }
            }

            @Override
            public boolean deleteRecoverySnapshot() {
                boolean ok = true;
                if (tempFile.exists()) ok &= tempFile.delete();
                if (recoveryFile.exists()) ok &= recoveryFile.delete();
                return ok;
            }

            @Override
            public boolean setRestoreInProgress(boolean inProgress) {
                return inProgress
                        ? prefs.edit().putBoolean(KEY_RESTORE_IN_PROGRESS, true).commit()
                        : prefs.edit().remove(KEY_RESTORE_IN_PROGRESS).commit();
            }

            @Override
            public boolean isRestoreInProgress() {
                return prefs.getBoolean(KEY_RESTORE_IN_PROGRESS, false);
            }

            @Override
            public void restoreDatabase(BackupManager.BackupData incoming, boolean isReplace) {
                history.restoreFullV3(incoming.events(), incoming.observations(), incoming.gaps(),
                        incoming.speedTests(), incoming.simLabels(), incoming.signalSamples(),
                        incoming.clockState(), isReplace);
            }

            @Override
            public void rollbackDatabase(BackupManager.BackupData snapshot) {
                history.restoreFullV3(snapshot.events(), snapshot.observations(), snapshot.gaps(),
                        snapshot.speedTests(), snapshot.simLabels(), snapshot.signalSamples(),
                        snapshot.clockState(), true);
            }

            @Override
            public boolean commitPreferences(Map<String, Object> typedPrefs, boolean isReplace) {
                var editor = prefs.edit();
                if (isReplace) {
                    for (String key : prefs.getAll().keySet()) {
                        if (BackupManager.isAllowedPreferenceKey(key)) editor.remove(key);
                    }
                }
                for (var entry : typedPrefs.entrySet()) {
                    Object val = entry.getValue();
                    if (val instanceof Boolean b) editor.putBoolean(entry.getKey(), b);
                    else if (val instanceof Integer iv) editor.putInt(entry.getKey(), iv);
                    else if (val instanceof Long lv) editor.putLong(entry.getKey(), lv);
                    else if (val instanceof String sv) editor.putString(entry.getKey(), sv);
                }
                return editor.commit();
            }

            @Override
            public boolean rollbackPreferences(BackupManager.BackupData snapshot) {
                var validated = BackupManager.validateForRestore(snapshot);
                var rb = prefs.edit();
                for (String key : prefs.getAll().keySet()) {
                    if (BackupManager.isAllowedPreferenceKey(key)) rb.remove(key);
                }
                for (var entry : validated.typedPreferences().entrySet()) {
                    Object val = entry.getValue();
                    if (val instanceof Boolean b) rb.putBoolean(entry.getKey(), b);
                    else if (val instanceof Integer iv) rb.putInt(entry.getKey(), iv);
                    else if (val instanceof Long lv) rb.putLong(entry.getKey(), lv);
                    else if (val instanceof String sv) rb.putString(entry.getKey(), sv);
                }
                return rb.commit();
            }

            @Override
            public boolean commitBudgets(List<AppBudgetStore.AppBudget> budgets, boolean isReplace) {
                return isReplace
                        ? AppBudgetStore.replaceAllSync(context, budgets)
                        : AppBudgetStore.mergeSync(context, budgets);
            }

            @Override
            public boolean rollbackBudgets(BackupManager.BackupData snapshot) {
                return AppBudgetStore.replaceAllSync(context, AppBudgetStore.parseStrict(snapshot.appBudgetsRaw()));
            }
        };
    }
}
