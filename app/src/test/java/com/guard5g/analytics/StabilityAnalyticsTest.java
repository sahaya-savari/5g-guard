package com.guard5g.analytics;

import static org.junit.Assert.assertEquals;

import com.guard5g.ActivityData;
import com.guard5g.History;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class StabilityAnalyticsTest {
    @Test public void computesStabilityMetricsFromObservationsAndIncidents() {
        long from = 0L;
        long until = 2 * 3_600_000L;
        var summary = new ActivityData.Summary(Map.of("5G", 3_000_000L, "4G", 600_000L, "Wi-Fi", 3_600_000L), 7_200_000L, 120_000L);
        var intervals = List.of(
                new ActivityData.Interval(0L, 1_200_000L, "5G"),
                new ActivityData.Interval(1_200_000L, 1_800_000L, "4G"),
                new ActivityData.Interval(1_800_000L, 3_600_000L, "5G")
        );
        var entries = List.of(
                new History.Entry(1_200_000L, "Switched to 4G", 1_500_000L, null, "fallback_alert", "5G", "4G", 1, "telephony_policy", "i1"),
                new History.Entry(1_500_000L, "Recovered", null, null, "recovery_alert", "4G", "5G", 1, "telephony_policy", "i1"),
                new History.Entry(4_000_000L, "Switched to 4G", null, null, "fallback_alert", "5G", "4G", 1, "telephony_policy", "i2")
        );

        var report = StabilityAnalytics.compute(summary, intervals, entries, from, until, ZoneOffset.UTC);
        assertEquals(100.0, report.coveragePercent(), 0.01);
        assertEquals(41.67, report.fiveGSharePercent(), 0.05);
        assertEquals(83.33, report.mobileFiveGSharePercent(), 0.05);
        assertEquals(3_600_000L, report.observedMobileMs());
        assertEquals(2, report.fallbackCount());
        assertEquals(1.0, report.fallbacksPerObservedHour(), 0.01);
        assertEquals(300_000L, report.averageFallbackMs());
        assertEquals(1_800_000L, report.longestStable5gMs());
        assertEquals(1, report.recoveryCount());
        assertEquals(1, report.unresolvedCount());
        assertEquals(0, report.mostUnstableHour());

        var emptyReport = StabilityAnalytics.compute(
                new ActivityData.Summary(Map.of(), 0L, 0L), List.of(), List.of(), 0L, 0L, ZoneOffset.UTC);
        assertEquals(0.0, emptyReport.fiveGSharePercent(), 0.01);
        assertEquals(0.0, emptyReport.mobileFiveGSharePercent(), 0.01);
    }

    @Test public void matchingWindowsUseElapsedDurationAndExcludeTheNextPeriod() {
        var zone = java.time.ZoneId.of("America/New_York");
        long previous = java.time.LocalDate.of(2026, 3, 8).atStartOfDay(zone).toInstant().toEpochMilli();
        long start = java.time.LocalDate.of(2026, 3, 9).atStartOfDay(zone).toInstant().toEpochMilli();
        long hour = 3_600_000L;
        assertEquals(23 * hour, PeriodComparisonAnalytics.matchedDuration(previous, start, start + 24 * hour));
        assertEquals(2 * hour, PeriodComparisonAnalytics.matchedDuration(previous, start, start + 2 * hour));
        assertEquals(0, PeriodComparisonAnalytics.matchedDuration(previous, start, start - 1));
        assertEquals(28 * 24 * hour, PeriodComparisonAnalytics.matchedDuration(
                0, 28 * 24 * hour, 59 * 24 * hour));

        var edge = new History.Entry(start, "Boundary", null, null, "fallback_alert", "5G", "4G", 1, "fixture", "a");
        var summary = new ActivityData.Summary(Map.of("5G", hour, "Wi-Fi", hour), 2 * hour, 0);
        var first = StabilityAnalytics.compute(summary, List.of(), List.of(edge), start - 2 * hour, start, zone);
        var second = StabilityAnalytics.compute(summary, List.of(), List.of(edge), start, start + 2 * hour, zone);
        assertEquals(0, first.fallbackCount());
        assertEquals(1, second.fallbackCount());
        assertEquals(100.0, second.mobileFiveGSharePercent(), 0.001);
        assertEquals(50.0, second.fiveGSharePercent(), 0.001);
    }
}
