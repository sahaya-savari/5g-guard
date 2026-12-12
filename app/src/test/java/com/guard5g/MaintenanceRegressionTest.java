package com.guard5g;

import com.guard5g.analytics.StabilityAnalytics;
import com.guard5g.backup.BackupManager;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.preferences.GuardPrefs;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

import static org.junit.Assert.*;

public final class MaintenanceRegressionTest {

    @Test
    public void csvEscapesLeadingWhitespaceFormulaPayloads() {
        String row = ActivityData.csv(" =1+1", " +cmd", "\t-2", "normal, \"quoted\"", "ok");
        assertTrue(row.startsWith("\"' =1+1\",\"' +cmd\",\"'\t-2\",\"normal, \"\"quoted\"\"\",\"ok\""));
        assertTrue(row.endsWith("\r\n"));
    }

    @Test
    public void stabilityAnalyticsClipsOverlappingFiveGIntervals() {
        var intervals = List.of(
                new ActivityData.Interval(1000L, 5000L, "5G"),
                new ActivityData.Interval(3000L, 8000L, "5G")
        );
        var summary = ActivityData.summarize(intervals, List.of(), 0L, 10_000L);
        var report = StabilityAnalytics.compute(summary, intervals, List.of(), 0L, 10_000L, ZoneId.of("UTC"));
        assertEquals(7000L, report.longestStable5gMs());
        assertEquals(7000L, summary.durations().get("5G").longValue());
    }

    @Test
    public void budgetIdentityRejectsNullPackageManagerAndReassignedUid() {
        var appBudget = new AppBudgetStore.AppBudget(10123, "Example", "com.example.app", false, 100L, 0L, 80);
        assertEquals(AppBudgetStore.IdentityKind.MISMATCH_OR_UNINSTALLED,
                AppBudgetStore.inspectUidIdentity(null, appBudget));
        assertFalse(AppBudgetStore.matchesCurrentUidIdentity(null, appBudget));

        var systemBudget = new AppBudgetStore.AppBudget(1000, "Android OS", null, true, 0L, 500L, 80);
        assertEquals(AppBudgetStore.IdentityKind.MISMATCH_OR_UNINSTALLED,
                AppBudgetStore.inspectUidIdentity(null, systemBudget));

        var unidentifiedBudget = new AppBudgetStore.AppBudget(10500, "UID 10500", null, false, 50L, 0L, 80);
        assertFalse(AppBudgetStore.matchesCurrentUidIdentity(null, unidentifiedBudget));
    }

    @Test
    public void executeRestoreRejectsNewRestoreWhenUnresolvedRecoveryJournalExists() {
        AtomicInteger captureCalls = new AtomicInteger();
        var storage = new BackupManager.RestoreStorage() {
            @Override public BackupManager.BackupData captureLiveSnapshot() { captureCalls.incrementAndGet(); return null; }
            @Override public boolean persistRecoverySnapshot(BackupManager.BackupData s) { return true; }
            @Override public BackupManager.BackupData loadRecoverySnapshot() { return null; }
            @Override public boolean deleteRecoverySnapshot() { return true; }
            @Override public boolean setRestoreInProgress(boolean inProgress) { return true; }
            @Override public boolean isRestoreInProgress() { return true; }
            @Override public void restoreDatabase(BackupManager.BackupData data, boolean replace) { }
            @Override public void rollbackDatabase(BackupManager.BackupData snapshot) { }
            @Override public boolean commitPreferences(Map<String, Object> typedPrefs, boolean replace) { return true; }
            @Override public boolean rollbackPreferences(BackupManager.BackupData snapshot) { return true; }
            @Override public boolean commitBudgets(List<AppBudgetStore.AppBudget> budgets, boolean replace) { return true; }
            @Override public boolean rollbackBudgets(BackupManager.BackupData snapshot) { return true; }
        };

        var incoming = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "1.0.1", 1_700_000_000_000L,
                Map.of("I:" + GuardPrefs.KEY_DROP_SECONDS, "5"), "",
                List.of(), List.of(), List.of());
        var outcome = BackupManager.executeRestore(incoming, true, storage);
        assertFalse(outcome.success());
        assertTrue(outcome.message().contains("recovery"));
        assertEquals(0, captureCalls.get());
    }
}
