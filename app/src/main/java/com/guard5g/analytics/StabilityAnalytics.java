package com.guard5g.analytics;

import com.guard5g.ActivityData;
import com.guard5g.History;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/** Locally computed connection stability metrics over observed windows. */
public final class StabilityAnalytics {
    public record Report(
            long windowMs,
            long observedMs,
            long observedMobileMs,
            long gapMs,
            double coveragePercent,
            double fiveGSharePercent,
            double mobileFiveGSharePercent,
            double fourGSharePercent,
            int fallbackCount,
            double fallbacksPerObservedHour,
            long averageFallbackMs,
            long shortestFallbackMs,
            long longestFallbackMs,
            long longestStable5gMs,
            int recoveryCount,
            int unresolvedCount,
            int mostUnstableHour
    ) { }

    private StabilityAnalytics() { }

    public static Report compute(ActivityData.Summary summary,
                                 List<ActivityData.Interval> intervals,
                                 List<History.Entry> entries,
                                 long from, long until, ZoneId zone) {
        long windowMs = Math.max(0L, until - from);
        long observed = summary.observed();
        long gaps = summary.gaps();
        double coverage = windowMs > 0 ? Math.min(100.0, observed * 100.0 / windowMs) : 0.0;
        long fiveG = summary.durations().getOrDefault("5G", 0L);
        long fourG = summary.durations().getOrDefault("4G", 0L);
        long otherCell = summary.durations().getOrDefault("Other cellular", 0L);
        long observedMobileMs = fiveG + fourG + otherCell;
        double fiveGShare = observed > 0 ? fiveG * 100.0 / observed : 0.0;
        double mobileFiveGShare = observedMobileMs > 0 ? fiveG * 100.0 / observedMobileMs : 0.0;
        double fourGShare = observed > 0 ? fourG * 100.0 / observed : 0.0;

        int fallbacks = 0;
        int recoveries = 0;
        int unresolved = 0;
        long totalFallbackMs = 0L;
        int closedFallbacks = 0;
        long shortestFallback = Long.MAX_VALUE;
        long longestFallback = 0L;
        int[] fallbacksByHour = new int[24];

        for (History.Entry e : entries) {
            if (e.time() < from || e.time() >= until) continue;
            if ("fallback_alert".equals(e.eventType())) {
                fallbacks++;
                int hour = Instant.ofEpochMilli(e.time()).atZone(zone).getHour();
                fallbacksByHour[hour]++;
                if (e.end() != null && e.end() >= e.time()) {
                    long dur = e.end() - e.time();
                    totalFallbackMs += dur;
                    closedFallbacks++;
                    if (dur < shortestFallback) shortestFallback = dur;
                    if (dur > longestFallback) longestFallback = dur;
                } else {
                    unresolved++;
                }
            } else if ("recovery_alert".equals(e.eventType())) {
                recoveries++;
            }
        }

        double fallbacksPerHour = observed > 0 ? fallbacks / (observed / 3_600_000.0) : 0.0;
        long avgFallback = closedFallbacks > 0 ? totalFallbackMs / closedFallbacks : 0L;
        if (closedFallbacks == 0) shortestFallback = 0L;

        long longest5g = 0L;
        long current5g = 0L;
        long prevEnd = Long.MIN_VALUE;
        for (ActivityData.Interval span : intervals) {
            long timelineStart = prevEnd == Long.MIN_VALUE ? span.start() : Math.max(span.start(), prevEnd);
            long start = Math.max(timelineStart, from + span.clockOffset());
            long end = Math.min(span.end(), until + span.clockOffset());
            if (end <= start) continue;
            if ("5G".equals(span.connection())) {
                if (prevEnd != Long.MIN_VALUE && Math.abs(start - prevEnd) <= 2000L) {
                    current5g += (end - start);
                } else {
                    current5g = (end - start);
                }
                if (current5g > longest5g) longest5g = current5g;
            } else {
                current5g = 0L;
            }
            prevEnd = end;
        }

        int unstableHour = -1;
        int maxHourCount = 0;
        for (int h = 0; h < 24; h++) {
            if (fallbacksByHour[h] > maxHourCount) {
                maxHourCount = fallbacksByHour[h];
                unstableHour = h;
            }
        }

        return new Report(windowMs, observed, observedMobileMs, gaps, coverage, fiveGShare, mobileFiveGShare, fourGShare,
                fallbacks, fallbacksPerHour, avgFallback, shortestFallback, longestFallback,
                longest5g, recoveries, unresolved, unstableHour);
    }
}
