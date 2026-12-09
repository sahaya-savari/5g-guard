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

        assertEquals("Not sampled yet", NetworkSnapshot.formatElapsedFreshness(0L, 10_000L));
        assertEquals("Just now", NetworkSnapshot.formatElapsedFreshness(10_000L, 12_000L));
        assertEquals("Stale (2 h ago)", NetworkSnapshot.formatElapsedFreshness(10_000L, 10_000L + 7_200_000L));
        org.junit.Assert.assertFalse(NetworkSnapshot.isStale(0L, 500_000L, 120_000L));
        org.junit.Assert.assertFalse(NetworkSnapshot.isStale(100_000L, 200_000L, 120_000L));
        org.junit.Assert.assertTrue(NetworkSnapshot.isStale(100_000L, 250_000L, 120_000L));

        NetworkSnapshot snap = new NetworkSnapshot(1, "Carrier", "5G SA reported", -90, -10, 12, false,
                50_000L, 30_000L, 28_000L, 25_000L, 30_000L, true);
        assertEquals("Display: Just now · Signal: Updated 5 s ago · Service: Just now",
                NetworkSnapshot.formatDetailedFreshness(snap, 30_000L));
    }
}
