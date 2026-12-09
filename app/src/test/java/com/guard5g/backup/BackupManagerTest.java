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
}
