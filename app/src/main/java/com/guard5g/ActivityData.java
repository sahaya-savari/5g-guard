package com.guard5g;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ActivityData {
    static final List<String> CONNECTIONS = List.of("5G", "4G", "Wi-Fi", "Unknown");
    record Interval(long start, long end, String connection) {}
    record Summary(Map<String, Long> durations, long observed, long gaps) {}

    static Summary summarize(List<Interval> ordered, long from, long until) {
        Map<String, Long> totals = new LinkedHashMap<>();
        CONNECTIONS.forEach(type -> totals.put(type, 0L));
        long coveredUntil = from;
        long observed = 0;
        for (Interval span : ordered) {
            long start = Math.max(coveredUntil, span.start());
            long end = Math.min(until, span.end());
            if (end <= start) continue;
            String key = totals.containsKey(span.connection()) ? span.connection() : "Unknown";
            totals.put(key, totals.get(key) + end - start);
            observed += end - start;
            coveredUntil = end;
        }
        return new Summary(totals, observed, Math.max(0, until - from - observed));
    }

    static String csv(String... cells) {
        var row = new java.util.StringJoiner(",");
        for (String cell : cells) {
            String value = cell == null ? "" : cell;
            if (!value.isEmpty() && "=+-@\t\r\n".indexOf(value.charAt(0)) >= 0) value = "'" + value;
            row.add("\"" + value.replace("\"", "\"\"") + "\"");
        }
        return row + "\r\n";
    }
}
