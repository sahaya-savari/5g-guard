package com.guard5g;

import com.guard5g.backup.BackupManager;
import com.guard5g.budget.AppBudgetStore;
import com.guard5g.preferences.GuardPrefs;
import com.guard5g.speedtest.LibreSpeedDirectory;
import com.guard5g.speedtest.LibreSpeedHttpEngine;
import com.guard5g.usage.AppUsageRepository;
import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.*;

public final class AuditRegressionTest {

    @Test
    public void backupRejectsInternalKeysAndMalformedPreferencesBeforeMutation() {
        var badPref = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_700_000_000_000L,
                Map.of("I:dropSeconds", "not-an-int"), "",
                List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> BackupManager.validateForRestore(badPref));

        var internalKey = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_700_000_000_000L,
                Map.of("B:wasMonitoring", "true"), "",
                List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> BackupManager.validateForRestore(internalKey));

        var outOfRange = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_700_000_000_000L,
                Map.of("I:" + GuardPrefs.KEY_THEME_MODE, "99"), "",
                List.of(), List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> BackupManager.validateForRestore(outOfRange));
    }

    @Test
    public void backupRoundTripPreservesSpeedTestsSimLabelsAndClockState() {
        var speed = new History.SpeedTestEntry(1L, 1_700_000_001_000L, "LibreSpeed", "Chennai",
                "https://speed.example.org/", "5G", "Jio", "Balanced", 120.5, 25.0, 18.2, 4.1, 20_000_000L, 4500L);
        var sim = new History.SimInfo(2, "Jio 5G", 1_700_000_002_000L);
        var obs = new ActivityData.Interval(1000L, 5000L, "5G", 12L, 2);
        var ev = new History.Entry(2000L, "Dropped", 4000L, null, "radio", "5G", "4G", 2, "telephony", "inc-1", 12L);
        var clock = new History.ClockState(12L, true);

        var data = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_700_000_003_000L,
                Map.of("I:" + GuardPrefs.KEY_DROP_SECONDS, "15"),
                "",
                List.of(ev), List.of(obs), List.of(),
                List.of(speed), List.of(sim), clock);

        String serialized = BackupManager.serialize(data);
        var parsed = BackupManager.parse(serialized);
        var validated = BackupManager.validateForRestore(parsed);

        assertTrue(validated.appBudgets().isEmpty());
        assertEquals(15, validated.typedPreferences().get(GuardPrefs.KEY_DROP_SECONDS));
        assertEquals(1, parsed.speedTests().size());
        assertEquals("Chennai", parsed.speedTests().get(0).serverName());
        assertEquals(1, parsed.simLabels().size());
        assertEquals(Integer.valueOf(2), parsed.observations().get(0).subscriptionId());
        assertEquals(12L, parsed.events().get(0).clockOffset());
        assertNotNull(parsed.clockState());
        assertEquals(12L, parsed.clockState().clockOffset());
        assertTrue(parsed.clockState().needsReconcile());
    }

    @Test
    public void appBudgetStrictParsingAndOverflowProtection() {
        assertThrows(IllegalArgumentException.class, () -> AppBudgetStore.parseStrict("bad|line"));
        assertThrows(IllegalArgumentException.class, () -> AppBudgetStore.parseStrict("-1|YXBw|10|20|80"));
        assertEquals(100, AppBudgetStore.threshold(Long.MAX_VALUE, Long.MAX_VALUE / 100L, 80));
        assertEquals(80, AppBudgetStore.threshold(850_000_000L, 1000L, 80));
    }

    @Test
    public void speedTestChronologicalJitterEvenMedianAndHttpValidation() {
        List<Double> samples = List.of(20.0, 100.0, 30.0);
        assertEquals(75.0, LibreSpeedHttpEngine.computeJitterMs(samples), 0.0001);
        assertEquals(-1.0, LibreSpeedHttpEngine.computeJitterMs(List.of(25.0)), 0.0001);
        assertEquals(30.0, LibreSpeedHttpEngine.computeMedianMs(List.of(10.0, 40.0, 20.0, 100.0)), 0.0001);

        assertThrows(IOException.class, () -> LibreSpeedHttpEngine.validateHttpSuccess(401, "Upload"));
        assertThrows(IOException.class, () -> LibreSpeedHttpEngine.validateHttpSuccess(429, "Upload"));
        assertThrows(IOException.class, () -> LibreSpeedHttpEngine.validateHttpSuccess(500, "Upload"));
        try {
            LibreSpeedHttpEngine.validateHttpSuccess(200, "Upload");
            LibreSpeedHttpEngine.validateHttpSuccess(204, "Upload");
        } catch (IOException e) {
            fail("2xx status should succeed");
        }

        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl("http://example.org/"));
        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl("https://user:pw@example.org/"));
        assertThrows(IllegalArgumentException.class, () -> LibreSpeedHttpEngine.normalizeAndValidateServerUrl("https://example.org/?x=1"));
        assertEquals("https://speed.example.org/", LibreSpeedHttpEngine.normalizeAndValidateServerUrl("https://speed.example.org"));
    }

    @Test
    public void directoryParserHandlesNestedJsonAndRejectsUnsafePaths() {
        String json = "[{\"id\":1,\"name\":\"India Node\",\"server\":\"https://in.example.org\",\"meta\":{\"note\":\"{nested}\"},\"dlURL\":\"garbage.php\",\"ulURL\":\"empty.php\",\"pingURL\":\"empty.php\"},"
                + "{\"id\":2,\"name\":\"Bad HTTP\",\"server\":\"http://bad.example.org\"},"
                + "{\"id\":3,\"name\":\"Bad Traversal\",\"server\":\"https://ok.example.org\",\"dlURL\":\"../secret\"}]";
        var parsed = LibreSpeedDirectory.parseJson(json);
        assertEquals(1, parsed.size());
        assertEquals("India Node", parsed.get(0).name());
        assertEquals("https://in.example.org/", parsed.get(0).baseUrl());
    }

    @Test
    public void appUsageTransportAvailabilityFgBgAndTopConsumer() {
        var partial = new AppUsageRepository.QueryResult(true, false, 5000L, 0L, true, List.of(), 1L);
        assertTrue(partial.available());
        assertTrue(partial.isPartial());
        assertFalse(partial.isComplete());
        assertTrue(partial.isAvailableFor(AppUsageRepository.TransportFilter.MOBILE));
        assertFalse(partial.isAvailableFor(AppUsageRepository.TransportFilter.WIFI));

        var alpha = new AppUsageRepository.AppEntry(10001, "Alpha", "a.pkg", false, false, 1,
                100, 0, 5000, 0, 50, 50, 4000, 1000);
        var zulu = new AppUsageRepository.AppEntry(10002, "Zulu", "z.pkg", false, false, 1,
                9000, 0, 100, 0, 7000, 2000, 50, 50);

        var sortedAlpha = AppUsageRepository.filterAndSort(
                List.of(alpha, zulu), AppUsageRepository.TransportFilter.MOBILE,
                AppUsageRepository.SortOrder.ALPHABETICAL, true, "");
        assertEquals("Alpha", sortedAlpha.get(0).label());
        assertEquals("Zulu", AppUsageRepository.topConsumer(sortedAlpha, AppUsageRepository.TransportFilter.MOBILE).label());

        var sortedBgWifi = AppUsageRepository.filterAndSort(
                List.of(alpha, zulu), AppUsageRepository.TransportFilter.WIFI,
                AppUsageRepository.SortOrder.BACKGROUND, true, "");
        assertEquals("Alpha", sortedBgWifi.get(0).label());
    }

    @Test
    public void dateRangeWindowsAggregateLongRangesAndRespectEndBoundary() {
        ZonedDateTime end = ZonedDateTime.parse("2026-06-15T12:00:00Z");
        long start = ZonedDateTime.parse("2026-03-01T00:00:00Z").toInstant().toEpochMilli();
        var windows = Usage.dailyWindows(start, end);
        assertFalse(windows.isEmpty());
        assertTrue(windows.size() <= 32);
        assertEquals(start, windows.get(0).from());
        assertEquals(end.toInstant().toEpochMilli(), windows.get(windows.size() - 1).until());
    }

    @Test
    public void weeklySummarySchedulingAndNotificationIdIsolation() {
        assertTrue(GuardService.shouldScheduleBudgetTick(0, 0, false, true));
        assertFalse(GuardService.shouldScheduleBudgetTick(0, 0, false, false));
        assertNotEquals(
                GuardService.appBudgetNotificationId(10050, false),
                GuardService.appBudgetNotificationId(11050, false));
        assertNotEquals(
                GuardService.appBudgetNotificationId(10050, false),
                GuardService.appBudgetNotificationId(10050, true));
    }

    @Test
    public void backupExecuteRestoreChecksRecoverySnapshotRollbackAndStartupRecovery() {
        var liveSnapshot = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_699_000_000_000L,
                Map.of("I:" + GuardPrefs.KEY_DROP_SECONDS, "5"), "",
                List.of(), List.of(), List.of());
        var incoming = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "2.0.0", 1_700_000_000_000L,
                Map.of("I:" + GuardPrefs.KEY_DROP_SECONDS, "10"), "",
                List.of(), List.of(), List.of());

        final boolean[] flags = {
                false, // 0: dbWritten
                false, // 1: dbRolledBack
                false, // 2: journalInProgress
                true,  // 3: persistSnapshotOk
                true,  // 4: setJournalOk
                false, // 5: commitPrefsOk
                true,  // 6: rollbackPrefsOk
                true   // 7: rollbackBudgetsOk
        };
        final BackupManager.BackupData[] storedSnapshot = {null};
        final BackupManager.BackupData[] rolledBackTo = {null};

        var storage = new BackupManager.RestoreStorage() {
            @Override public BackupManager.BackupData captureLiveSnapshot() { return liveSnapshot; }
            @Override public boolean persistRecoverySnapshot(BackupManager.BackupData s) {
                if (!flags[3]) return false;
                storedSnapshot[0] = s;
                return true;
            }
            @Override public BackupManager.BackupData loadRecoverySnapshot() { return storedSnapshot[0]; }
            @Override public boolean deleteRecoverySnapshot() { storedSnapshot[0] = null; return true; }
            @Override public boolean setRestoreInProgress(boolean inProgress) {
                if (!flags[4]) return false;
                flags[2] = inProgress;
                return true;
            }
            @Override public boolean isRestoreInProgress() { return flags[2]; }
            @Override public void restoreDatabase(BackupManager.BackupData d, boolean r) { flags[0] = true; }
            @Override public void rollbackDatabase(BackupManager.BackupData s) {
                flags[1] = true;
                rolledBackTo[0] = s;
            }
            @Override public boolean commitPreferences(Map<String, Object> p, boolean r) { return flags[5]; }
            @Override public boolean rollbackPreferences(BackupManager.BackupData s) { return flags[6]; }
            @Override public boolean commitBudgets(List<AppBudgetStore.AppBudget> b, boolean r) { return true; }
            @Override public boolean rollbackBudgets(BackupManager.BackupData s) { return flags[7]; }
        };

        // 1. Recovery snapshot persistence fails -> abort before touching DB
        flags[3] = false;
        var aborted = BackupManager.executeRestore(incoming, true, storage);
        assertFalse(aborted.success());
        assertEquals("Restore aborted; could not save recovery snapshot", aborted.message());
        assertFalse(flags[0]);
        assertFalse(flags[2]);

        // 2. Rollback prefs fails -> keep journal flag and recovery snapshot intact
        flags[3] = true;
        flags[5] = false;
        flags[6] = false;
        var incomplete = BackupManager.executeRestore(incoming, true, storage);
        assertFalse(incomplete.success());
        assertEquals("Restore failed; rollback incomplete", incomplete.message());
        assertTrue(flags[0]);
        assertTrue(flags[1]);
        assertTrue(flags[2]);
        assertSame(liveSnapshot, storedSnapshot[0]);

        // 3. Simulated startup recovery after interrupted restore -> succeeds and cleans up
        flags[6] = true;
        var recovered = BackupManager.recoverInterruptedRestore(storage);
        assertTrue(recovered.success());
        assertEquals("Recovered interrupted backup restore; previous data restored", recovered.message());
        assertFalse(flags[2]);
        assertNull(storedSnapshot[0]);
        assertSame(liveSnapshot, rolledBackTo[0]);

        // 4. Startup recovery when snapshot is missing -> keep journal flag set
        flags[2] = true;
        var missing = BackupManager.recoverInterruptedRestore(storage);
        assertFalse(missing.success());
        assertTrue(flags[2]);

        // 5. Journal-clear failure on success path -> must NOT delete recovery snapshot
        flags[2] = false;
        final boolean[] clearFailFlag = {false};
        var journalClearFailsStorage = new BackupManager.RestoreStorage() {
            @Override public BackupManager.BackupData captureLiveSnapshot() { return liveSnapshot; }
            @Override public boolean persistRecoverySnapshot(BackupManager.BackupData s) { storedSnapshot[0] = s; return true; }
            @Override public BackupManager.BackupData loadRecoverySnapshot() { return storedSnapshot[0]; }
            @Override public boolean deleteRecoverySnapshot() { storedSnapshot[0] = null; return true; }
            @Override public boolean setRestoreInProgress(boolean inProgress) {
                if (!inProgress && clearFailFlag[0]) return false;
                flags[2] = inProgress;
                return true;
            }
            @Override public boolean isRestoreInProgress() { return flags[2]; }
            @Override public void restoreDatabase(BackupManager.BackupData d, boolean r) { }
            @Override public void rollbackDatabase(BackupManager.BackupData s) { }
            @Override public boolean commitPreferences(Map<String, Object> p, boolean r) { return true; }
            @Override public boolean rollbackPreferences(BackupManager.BackupData s) { return true; }
            @Override public boolean commitBudgets(List<AppBudgetStore.AppBudget> b, boolean r) { return true; }
            @Override public boolean rollbackBudgets(BackupManager.BackupData s) { return true; }
        };
        clearFailFlag[0] = true;
        var clearFailed = BackupManager.executeRestore(incoming, true, journalClearFailsStorage);
        assertTrue(clearFailed.success());
        assertEquals("Backup restored (replaced); temporary recovery cleanup pending", clearFailed.message());
        assertTrue(journalClearFailsStorage.isRestoreInProgress());
        assertNotNull(journalClearFailsStorage.loadRecoverySnapshot());
    }
}
