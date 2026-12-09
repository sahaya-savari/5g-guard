package com.guard5g.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.guard5g.History;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Test;

public final class ChartsTest {
    @Test public void computesHourlyFallbacksAndSemanticBudgetStatus() {
        var entries = List.of(
                new History.Entry(3_600_000L, "Switched to 4G", null, null, "fallback_alert", "5G", "4G", 1, "p", "i1"),
                new History.Entry(3_700_000L, "Switched to 4G", null, null, "fallback_alert", "5G", "4G", 1, "p", "i2")
        );
        int[] counts = Charts.hourlyFallbacks(entries, 0L, 10_000_000L, ZoneOffset.UTC);
        assertEquals(2, counts[1]);
        assertEquals(0, counts[0]);

        assertTrue(Charts.formatBudgetStatus(500_000_000L, 1000L).contains("Normal"));
        assertTrue(Charts.formatBudgetStatus(850_000_000L, 1000L).contains("Warning"));
        assertTrue(Charts.formatBudgetStatus(1_100_000_000L, 1000L).contains("Exceeded"));
    }
}
