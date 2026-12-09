package com.guard5g.analytics;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.guard5g.ActivityData;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class WeeklySummaryTest {
    @Test public void checksWeeklyCadenceAndFormatsBody() {
        assertFalse(WeeklySummary.isDue(false, 0L, 1_000_000L));
        assertTrue(WeeklySummary.isDue(true, 0L, 1_000_000L));
        assertFalse(WeeklySummary.isDue(true, 1_000_000L, 1_000_000L + 3_600_000L));
        assertTrue(WeeklySummary.isDue(true, 1_000_000L, 1_000_000L + 7L * 24L * 3_600_000L));

        var summary = new ActivityData.Summary(Map.of("5G", 3_000_000L), 3_600_000L, 0L);
        var report = StabilityAnalytics.compute(summary, List.of(), List.of(), 0L, 3_600_000L, ZoneOffset.UTC);
        String body = WeeklySummary.formatNotificationBody(report, 2_500_000L, "Browser");
        assertTrue(body.contains("83% 5G"));
        assertTrue(body.contains("Browser"));
    }
}
