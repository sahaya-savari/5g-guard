package com.guard5g.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class FormattersTest {
    @Test public void formatsDurationsSizesAndSpeeds() {
        assertEquals("0 s", Formatters.formatDuration(0L));
        assertEquals("45 s", Formatters.formatDuration(45_000L));
        assertEquals("12 min", Formatters.formatDuration(12 * 60_000L));
        assertEquals("2 h 5 min", Formatters.formatDuration(125 * 60_000L));

        assertEquals("Unavailable", Formatters.formatDecimalBytes(-1L));
        assertEquals("500 B", Formatters.formatDecimalBytes(500L));
        assertEquals("1.5 MB", Formatters.formatDecimalBytes(1_500_000L));

        assertEquals("Unavailable", Formatters.formatSpeedMbps(-1.0));
        assertEquals("8.45 Mbps", Formatters.formatSpeedMbps(8.45));
        assertEquals("124.3 Mbps", Formatters.formatSpeedMbps(124.34));
    }
}
