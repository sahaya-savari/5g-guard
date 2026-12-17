package com.guard5g;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ActivityData {
    public static final List<String> CONNECTIONS = List.of("5G", "4G", "Other cellular", "Wi-Fi", "Offline", "Unknown");
    public record Interval(long start, long end, String connection, long clockOffset, Integer subscriptionId) {
        public Interval(long start, long end, String connection) { this(start, end, connection, 0, null); }
        public Interval(long start, long end, String connection, long clockOffset) { this(start, end, connection, clockOffset, null); }
    }
    public record Gap(long start, long end, long clockOffset) {
        public Gap(long start, long end) { this(start, end, 0); }
    }
    public record Summary(Map<String, Long> durations, long observed, long gaps) {}

    static boolean wallClockChanged(long wallDelta, long elapsedDelta) {
        return elapsedDelta < 0 || Math.abs(wallDelta - elapsedDelta) > 2000;
    }

    static long observationEnd(long wallStart, long wallEnd, long elapsedDelta) {
        return elapsedDelta >= 0 && wallClockChanged(wallEnd - wallStart, elapsedDelta)
                ? wallStart + elapsedDelta : wallEnd;
    }

    static Interval observationInterval(long timelineStart, long timelineEnd, long clockOffset, String connection) {
        return new Interval(timelineStart, timelineEnd, connection, clockOffset, null);
    }

    static Interval observationInterval(long timelineStart, long timelineEnd, long clockOffset, String connection, Integer subscriptionId) {
        return new Interval(timelineStart, timelineEnd, connection, clockOffset, subscriptionId);
    }

    static long totalTrafficBytes(long received, long transmitted) {
        if (received < 0 || transmitted < 0 || received > Long.MAX_VALUE - transmitted) return -1;
        return received + transmitted;
    }

    static Interval nonOverlappingInterval(long start, long end, String connection, long previousEnd) {
        if (end <= start) return null;
        long duration = end - start;
        if (start < previousEnd) return new Interval(previousEnd, previousEnd + duration, connection);
        return new Interval(start, end, connection);
    }

    static Summary summarize(List<Interval> ordered, List<Gap> recordedGaps, long from, long until) {
        Map<String, Long> totals = new LinkedHashMap<>();
        CONNECTIONS.forEach(type -> totals.put(type, 0L));
        long coveredTimelineUntil = Long.MIN_VALUE;
        long observed = 0;
        for (Interval span : ordered) {
            long timelineStart = Math.max(span.start(), coveredTimelineUntil);
            long start = Math.max(timelineStart, from + span.clockOffset());
            long end = Math.min(span.end(), until + span.clockOffset());
            coveredTimelineUntil = Math.max(coveredTimelineUntil, span.end());
            if (end <= start) continue;
            String key = totals.containsKey(span.connection()) ? span.connection() : "Unknown";
            totals.put(key, totals.get(key) + end - start);
            observed += end - start;
        }
        return new Summary(totals, observed, gapDuration(recordedGaps, from, until));
    }

    static long gapDuration(List<Gap> ordered, long from, long until) {
        long coveredTimelineUntil = Long.MIN_VALUE;
        long total = 0;
        for (Gap gap : ordered) {
            long timelineStart = Math.max(gap.start(), coveredTimelineUntil);
            long start = Math.max(timelineStart, from + gap.clockOffset());
            long end = Math.min(gap.end(), until + gap.clockOffset());
            coveredTimelineUntil = Math.max(coveredTimelineUntil, gap.end());
            if (end <= start) continue;
            total += end - start;
        }
        return total;
    }

    public static String csv(String... cells) {
        var row = new java.util.StringJoiner(",");
        for (String cell : cells) {
            String value = cell == null ? "" : cell;
            String trimmed = value.trim();
            if (!value.isEmpty() && ("=+-@\t\r\n".indexOf(value.charAt(0)) >= 0
                    || (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0))) {
                value = "'" + value;
            }
            row.add("\"" + value.replace("\"", "\"\"") + "\"");
        }
        return row + "\r\n";
    }

    static String gapReasonLabel(History.Entry entry) {
        if (entry == null) return "Not observed";
        String type = entry.eventType();
        String source = entry.source();
        String title = entry.title() == null ? "" : entry.title();
        if ("clock_adjustment".equals(type) || "observation_clock".equals(source)) return "Clock adjusted";
        if ("boot_receiver".equals(source) || title.contains("reboot")) return "Phone rebooted";
        if ("permission_revoked".equals(source)) return "Permission revoked";
        if ("Monitoring stopped".equals(title)) return "Stopped by user";
        if ("observation_delay".equals(source) || "monitoring_gap".equals(type)) return "System interruption";
        return entry.suppression() != null ? entry.suppression() : "Monitoring pause";
    }

    static boolean matchesIncident(java.util.List<History.Entry> events, int filter, String query) {
        return matchesIncident(events, filter, query, java.util.function.UnaryOperator.identity());
    }

    static boolean matchesIncident(java.util.List<History.Entry> events, int filter, String query,
                                   java.util.function.UnaryOperator<String> display) {
        String needle = query.trim().toLowerCase(java.util.Locale.ROOT);
        for (var event : events) {
            if (!matchesFilter(event, filter)) continue;
            if (needle.isEmpty()) return true;
            for (Object value : new Object[]{event.title(), event.suppression(), display.apply(event.title()),
                    event.suppression() == null ? null : display.apply(event.suppression()), event.oldState(),
                    event.newState(), event.subscription(), event.source(), event.incidentId(), event.eventType()}) {
                if (value != null && value.toString().toLowerCase(java.util.Locale.ROOT).contains(needle)) return true;
            }
        }
        return false;
    }

    static boolean matchesFilter(History.Entry entry, int filter) {
        if (entry == null || filter == 0) return true;
        String type = entry.eventType();
        if (filter == 1) {
            return "fallback_alert".equals(type) || "recovery_alert".equals(type)
                    || "radio_transition".equals(type) || "outage_alert".equals(type)
                    || "roaming_alert".equals(type);
        }
        if (filter == 2) {
            return "monitoring_gap".equals(type) || "clock_adjustment".equals(type)
                    || "monitoring".equals(type);
        }
        if (filter == 3) return "user_action".equals(type) || "sim_change".equals(type);
        return true;
    }

    static String incidentOutcome(History.Entry entry, List<History.Entry> recent) {
        if (entry == null || entry.incidentId() == null) return null;
        String id = entry.incidentId();
        boolean recovered = false;
        String userAction = null;
        for (History.Entry other : recent) {
            if (!id.equals(other.incidentId())) continue;
            if ("recovery_alert".equals(other.eventType())) recovered = true;
            if ("user_action".equals(other.eventType())) userAction = other.title();
        }
        if (userAction == null && entry.suppression() != null) userAction = entry.suppression();
        if (recovered && userAction != null) return userAction + " · Recovered to 5G";
        if (recovered) return "Recovered to 5G";
        return userAction;
    }
}
