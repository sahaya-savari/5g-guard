package com.guard5g.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.guard5g.ActivityData;
import com.guard5g.History;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class BackupManagerTest {
    @Test public void serializesParsesAndRejectsInvalidOrFutureBackups() {
        var original = new BackupManager.BackupData(
                1, "2.0.0", 1_700_000_000_000L,
                Map.of("I:dropSeconds", "5", "B:quiet", "true"),
                "1000|QWRtaW4=|100|1000|80",
                List.of(new History.Entry(1000L, "Switched to 4G", 5000L, null, "fallback_alert", "5G", "4G", 1, "policy", "i1")),
                List.of(new ActivityData.Interval(1000L, 5000L, "5G", 0L)),
                List.of(new ActivityData.Gap(6000L, 8000L, 0L))
        );
        String serialized = BackupManager.serialize(original);
        var parsed = BackupManager.parse(serialized);
        var preview = BackupManager.preview(parsed);
        assertEquals(BackupManager.CURRENT_SCHEMA, preview.schemaVersion());
        assertEquals(2, preview.preferenceCount());
        assertEquals(1, preview.eventCount());
        assertEquals(1, preview.observationCount());
        assertEquals(1, preview.gapCount());

        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse(""));
        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse("INVALID|1|x|0\n"));
        assertThrows(IllegalArgumentException.class, () -> BackupManager.parse("5GGUARD-BACKUP-V1|99|Mi4wLjA=|0\n"));
    }

    @Test public void v3SignalSamplesAndSettingsOnlyExportWorkCleanly() {
        var sig = new com.guard5g.analytics.SignalAnalytics.Sample(
                2_000_000L, "5G NR", "NR-SS", -86, -9, 17, 4, 0L, 1);
        var full = new BackupManager.BackupData(
                BackupManager.CURRENT_SCHEMA, "1.0.1", 1_700_000_000_000L,
                Map.of("I:dropSeconds", "10", "B:" + com.guard5g.preferences.GuardPrefs.KEY_SIGNAL_HISTORY_ENABLED, "true"),
                "",
                List.of(new History.Entry(2_000_000L, "Fallback", null, null, "fallback_alert", "5G", "4G", 1, "policy", "i2")),
                List.of(new ActivityData.Interval(2_000_000L, 3_000_000L, "5G", 0L)),
                List.of(), List.of(), List.of(), null, List.of(sig));
        String serialized = BackupManager.serialize(full);
        var parsed = BackupManager.parse(serialized);
        var preview = BackupManager.preview(parsed);
        assertEquals(3, parsed.schemaVersion());
        assertEquals(1, preview.signalSampleCount());
        assertEquals(1, parsed.signalSamples().size());
        assertEquals(-86, parsed.signalSamples().get(0).rsrp());
        org.junit.Assert.assertFalse(BackupManager.isSettingsOnly(parsed));

        var settingsOnly = BackupManager.exportSettingsOnly(parsed);
        org.junit.Assert.assertTrue(BackupManager.isSettingsOnly(settingsOnly));
        String sSerialized = BackupManager.serialize(settingsOnly);
        var sParsed = BackupManager.parse(sSerialized);
        assertEquals(2, sParsed.preferences().size());
        assertEquals(0, sParsed.events().size());
        assertEquals(0, sParsed.signalSamples().size());
    }
}
