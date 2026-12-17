package com.guard5g.analytics;

/** Compares two equivalent time windows while guarding against zero baselines and unequal coverage. */
public final class PeriodComparisonAnalytics {
    public record PeriodSnapshot(
            String label,
            double coveragePercent,
            double fiveGSharePercent,
            int fallbackCount,
            long fallbackDurationMs,
            long longest5gMs,
            Long mobileBytes,
            Long wifiBytes
    ) { }

    public record Comparison(
            PeriodSnapshot current,
            PeriodSnapshot previous,
            double fiveGShareDiffPp,
            double coverageDiffPp,
            int fallbackCountDiff,
            long fallbackDurationDiffMs,
            long longest5gDiffMs,
            Long mobileBytesDiff,
            Double mobilePercentChange,
            Long wifiBytesDiff,
            boolean unequalCoverage,
            boolean insufficientData
    ) { }

    private PeriodComparisonAnalytics() { }

    /** Match elapsed time even when the preceding month or DST day was shorter. */
    public static long matchedDuration(long previousStart, long currentStart, long now) {
        if (previousStart >= currentStart || currentStart >= now) return 0;
        return Math.min(currentStart - previousStart, now - currentStart);
    }

    public static Comparison compare(PeriodSnapshot current, PeriodSnapshot previous) {
        double fiveGDiff = current.fiveGSharePercent() - previous.fiveGSharePercent();
        double covDiff = current.coveragePercent() - previous.coveragePercent();
        int fbDiff = current.fallbackCount() - previous.fallbackCount();
        long fbDurDiff = current.fallbackDurationMs() - previous.fallbackDurationMs();
        long longestDiff = current.longest5gMs() - previous.longest5gMs();
        Long mobDiff = (current.mobileBytes() != null && previous.mobileBytes() != null)
                ? current.mobileBytes() - previous.mobileBytes() : null;
        Double mobPct = (current.mobileBytes() != null && previous.mobileBytes() != null && previous.mobileBytes() > 0L)
                ? ((current.mobileBytes() - previous.mobileBytes()) * 100.0) / previous.mobileBytes() : null;
        Long wifiDiff = (current.wifiBytes() != null && previous.wifiBytes() != null)
                ? current.wifiBytes() - previous.wifiBytes() : null;
        boolean insufficient = current.coveragePercent() < 15.0 || previous.coveragePercent() < 15.0;
        boolean unequal = Math.abs(covDiff) > 25.0 || insufficient;
        return new Comparison(current, previous, fiveGDiff, covDiff, fbDiff, fbDurDiff, longestDiff,
                mobDiff, mobPct, wifiDiff, unequal, insufficient);
    }

    public static String formatSignedPp(double pp) {
        String sign = pp > 0.05 ? "+" : "";
        return String.format(java.util.Locale.getDefault(), "%s%.1f pp", sign, pp);
    }
}
