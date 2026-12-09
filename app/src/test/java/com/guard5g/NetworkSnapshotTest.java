package com.guard5g;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class NetworkSnapshotTest {
    @Test public void formatsAvailableAndUnavailableSignalsAndFreshness() {
        assertEquals("Unavailable", NetworkSnapshot.formatSignal(
                NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE));
        assertEquals("RSRP -92 dBm · RSRQ -11 dB · SINR 14 dB",
                NetworkSnapshot.formatSignal(-92, -11, 14));
        assertEquals("RSRP -104 dBm",
                NetworkSnapshot.formatSignal(-104, NetworkSnapshot.UNAVAILABLE, NetworkSnapshot.UNAVAILABLE));
        assertEquals("Not sampled yet", NetworkSnapshot.formatFreshness(0L, 10_000L));
        assertEquals("Just now", NetworkSnapshot.formatFreshness(10_000L, 12_000L));
        assertEquals("Updated 25 s ago", NetworkSnapshot.formatFreshness(10_000L, 35_000L));
        assertEquals("Updated 3 min ago", NetworkSnapshot.formatFreshness(10_000L, 190_000L));
    }
}
