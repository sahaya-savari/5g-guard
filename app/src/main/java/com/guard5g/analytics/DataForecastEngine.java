package com.guard5g.analytics;

import java.util.List;

/** Statistical mobile-data forecast computed strictly on local Android-reported day totals. */
public final class DataForecastEngine {
    public record Forecast(
            boolean sufficientHistory,
            int validDaysUsed,
            long usedBytes,
            long limitBytes,
            long remainingLimitBytes,
            double dailyAverageBytes,
            long estimatedCycleTotalBytes,
            long suggestedDailyBytes,
            boolean likelyToExceed,
            String note
    ) { }

    private DataForecastEngine() { }

    public record Cycle(List<Long> cumulative, Forecast forecast) {}

    /** Full local days precede a partial current day. Never join separate periods or bridge missing readings. */
    public static Cycle cycle(List<Long> completed, Long mobileToDate, long limitMb, int day, int length) {
        var points = new java.util.ArrayList<Long>();
        long sum = 0;
        boolean available = mobileToDate != null && mobileToDate >= 0 && completed.size() == day - 1
                && day > 0 && day <= length;
        if (available) {
            for (Long bytes : completed) {
                if (bytes == null || bytes < 0 || bytes > mobileToDate - sum) {
                    available = false;
                    break;
                }
                sum += bytes;
                points.add(sum);
            }
        }
        if (!available) return new Cycle(List.of(), compute(List.of(), -1, limitMb, day, length));
        points.add(mobileToDate);
        return new Cycle(List.copyOf(points), compute(completed, mobileToDate, limitMb, day, length));
    }

    public static Forecast compute(List<Long> dailyMobileBytes, long currentUsedBytes,
                                   long limitMb, int elapsedDays, int totalCycleDays) {
        long limitBytes = limitMb > 0 && limitMb <= Long.MAX_VALUE / 1_000_000L ? limitMb * 1_000_000L : 0L;
        long used = Math.max(0L, currentUsedBytes);
        long remaining = limitBytes > 0 ? Math.max(0L, limitBytes - used) : 0L;
        int safeTotalDays = Math.max(1, totalCycleDays);
        int safeElapsed = Math.max(1, Math.min(safeTotalDays, elapsedDays));
        int remainingDays = Math.max(1, safeTotalDays - safeElapsed + 1);
        long suggestedDaily = limitBytes > 0 ? remaining / remainingDays : 0L;

        int validCount = 0;
        double sumCompleted = 0;
        if (dailyMobileBytes != null) {
            for (Long b : dailyMobileBytes) {
                if (b != null && b >= 0L) {
                    sumCompleted += b;
                    validCount++;
                }
            }
        }
        if (validCount < 2 || currentUsedBytes < 0 || elapsedDays < 1 || elapsedDays > totalCycleDays) {
            return new Forecast(false, validCount, used, limitBytes, remaining, 0.0, used,
                    suggestedDaily, false,
                    "Insufficient history (needs at least 2 observed days) for a reliable estimate.");
        }
        double avgPerDay = (double) sumCompleted / validCount;
        long projectedRemaining = Math.round(avgPerDay * Math.max(0, safeTotalDays - safeElapsed));
        long estimatedTotal = projectedRemaining > Long.MAX_VALUE - used ? Long.MAX_VALUE : used + projectedRemaining;
        boolean exceed = limitBytes > 0 && estimatedTotal > limitBytes;
        return new Forecast(true, validCount, used, limitBytes, remaining, avgPerDay,
                estimatedTotal, suggestedDaily, exceed,
                "Estimate based on recent local Android-reported daily averages; carrier billing may differ.");
    }
}
