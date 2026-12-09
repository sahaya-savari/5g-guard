package com.guard5g.analytics;

import com.guard5g.util.Formatters;

/** Builds locally computed weekly summary text without external network calls. */
public final class WeeklySummary {
    private WeeklySummary() { }

    public static boolean isDue(boolean enabled, long lastSummaryWall, long nowWall) {
        if (!enabled) return false;
        if (lastSummaryWall <= 0L) return true;
        return nowWall - lastSummaryWall >= 7L * 24L * 60L * 60L * 1000L;
    }

    public static String formatNotificationBody(StabilityAnalytics.Report report, Long mobileBytes, String topApp) {
        String share = report.observedMs() > 0
                ? Math.round(report.fiveGSharePercent()) + "% 5G (" + Formatters.formatDuration(report.observedMs()) + " observed)"
                : "No observations";
        StringBuilder sb = new StringBuilder();
        sb.append(share).append(" - ").append(report.fallbackCount()).append(" fallbacks");
        if (mobileBytes != null) {
            sb.append(" - Mobile ").append(Formatters.formatDecimalBytes(mobileBytes));
        }
        if (topApp != null && !topApp.isEmpty()) {
            sb.append(" - Top: ").append(topApp);
        }
        return sb.toString();
    }
}
