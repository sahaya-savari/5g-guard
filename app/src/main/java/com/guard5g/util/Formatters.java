package com.guard5g.util;

import java.util.Locale;

/** Centralized formatting helpers for durations, data sizes, and rates. */
public final class Formatters {
    private Formatters() { }

    public static String formatDuration(long millis) {
        long seconds = Math.max(0L, millis / 1000L);
        if (seconds < 60L) return seconds + " s";
        long minutes = seconds / 60L;
        if (minutes < 60L) return minutes + " min";
        long hours = minutes / 60L;
        long remMinutes = minutes % 60L;
        return remMinutes == 0 ? hours + " h" : hours + " h " + remMinutes + " min";
    }

    public static String formatDecimalBytes(long bytes) {
        if (bytes < 0) return "Unavailable";
        if (bytes < 1000L) return bytes + " B";
        if (bytes < 1_000_000L) return String.format(Locale.getDefault(), "%.1f KB", bytes / 1000.0);
        if (bytes < 1_000_000_000L) return String.format(Locale.getDefault(), "%.1f MB", bytes / 1_000_000.0);
        return String.format(Locale.getDefault(), "%.2f GB", bytes / 1_000_000_000.0);
    }

    public static String formatSpeedMbps(double mbps) {
        if (mbps < 0 || Double.isNaN(mbps) || Double.isInfinite(mbps)) return "Unavailable";
        if (mbps < 10.0) return String.format(Locale.getDefault(), "%.2f Mbps", mbps);
        return String.format(Locale.getDefault(), "%.1f Mbps", mbps);
    }
}
