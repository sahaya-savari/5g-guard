package com.guard5g.backup;

import com.guard5g.ActivityData;
import com.guard5g.History;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Versioned, validated local backup serializer and parser.
 * Uses pure-Java Base64-escaped records with a strict size limit and schema check.
 */
public final class BackupManager {
    public static final int CURRENT_SCHEMA = 1;
    public static final int MAX_BACKUP_BYTES = 8 * 1024 * 1024;
    private static final String HEADER = "5GGUARD-BACKUP-V1";

    public record BackupData(
            int schemaVersion,
            String appVersion,
            long exportedAtWall,
            Map<String, String> preferences,
            String appBudgetsRaw,
            List<History.Entry> events,
            List<ActivityData.Interval> observations,
            List<ActivityData.Gap> gaps
    ) { }

    public record Preview(
            int schemaVersion,
            String appVersion,
            long exportedAtWall,
            int preferenceCount,
            int eventCount,
            int observationCount,
            int gapCount
    ) { }

    private BackupManager() { }

    public static String serialize(BackupData data) {
        StringBuilder sb = new StringBuilder();
        sb.append(HEADER).append('|').append(CURRENT_SCHEMA).append('|')
                .append(b64(data.appVersion())).append('|')
                .append(data.exportedAtWall()).append('\n');
        for (var entry : data.preferences().entrySet()) {
            sb.append("P|").append(b64(entry.getKey())).append('|').append(b64(entry.getValue())).append('\n');
        }
        if (data.appBudgetsRaw() != null && !data.appBudgetsRaw().isEmpty()) {
            sb.append("B|").append(b64(data.appBudgetsRaw())).append('\n');
        }
        for (History.Entry e : data.events()) {
            sb.append("E|").append(e.time()).append('|')
                    .append(b64(e.title())).append('|')
                    .append(e.end() == null ? "" : e.end()).append('|')
                    .append(b64(e.suppression())).append('|')
                    .append(b64(e.eventType())).append('|')
                    .append(b64(e.oldState())).append('|')
                    .append(b64(e.newState())).append('|')
                    .append(e.subscription() == null ? "" : e.subscription()).append('|')
                    .append(b64(e.source())).append('|')
                    .append(b64(e.incidentId())).append('\n');
        }
        for (ActivityData.Interval iv : data.observations()) {
            sb.append("O|").append(iv.start()).append('|').append(iv.end()).append('|')
                    .append(b64(iv.connection())).append('|').append(iv.clockOffset()).append('\n');
        }
        for (ActivityData.Gap g : data.gaps()) {
            sb.append("G|").append(g.start()).append('|').append(g.end()).append('|')
                    .append(g.clockOffset()).append('\n');
        }
        return sb.toString();
    }

    public static BackupData parse(String raw) {
        if (raw == null || raw.isEmpty()) throw new IllegalArgumentException("Backup file is empty.");
        if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BACKUP_BYTES) {
            throw new IllegalArgumentException("Backup file exceeds the 8 MB safety limit.");
        }
        String[] lines = raw.split("\n");
        if (lines.length == 0) throw new IllegalArgumentException("Invalid backup header.");
        String[] head = lines[0].split("\\|", -1);
        if (head.length < 4 || !HEADER.equals(head[0])) {
            throw new IllegalArgumentException("Unsupported or invalid backup format.");
        }
        int schema = Integer.parseInt(head[1]);
        if (schema < 1 || schema > CURRENT_SCHEMA) {
            throw new IllegalArgumentException("Unsupported future backup schema version: " + schema);
        }
        String appVersion = unb64(head[2]);
        long exportedAt = Long.parseLong(head[3]);

        Map<String, String> prefs = new LinkedHashMap<>();
        String appBudgets = "";
        List<History.Entry> events = new ArrayList<>();
        List<ActivityData.Interval> observations = new ArrayList<>();
        List<ActivityData.Gap> gaps = new ArrayList<>();

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            String[] p = line.split("\\|", -1);
            switch (p[0]) {
                case "P" -> {
                    if (p.length >= 3) prefs.put(unb64(p[1]), unb64(p[2]));
                }
                case "B" -> {
                    if (p.length >= 2) appBudgets = unb64(p[1]);
                }
                case "E" -> {
                    if (p.length >= 11) {
                        events.add(new History.Entry(
                                Long.parseLong(p[1]),
                                unb64(p[2]),
                                p[3].isEmpty() ? null : Long.parseLong(p[3]),
                                unb64Nullable(p[4]),
                                unb64Nullable(p[5]),
                                unb64Nullable(p[6]),
                                unb64Nullable(p[7]),
                                p[8].isEmpty() ? null : Integer.parseInt(p[8]),
                                unb64Nullable(p[9]),
                                unb64Nullable(p[10])
                        ));
                    }
                }
                case "O" -> {
                    if (p.length >= 5) {
                        observations.add(new ActivityData.Interval(
                                Long.parseLong(p[1]), Long.parseLong(p[2]), unb64(p[3]), Long.parseLong(p[4])));
                    }
                }
                case "G" -> {
                    if (p.length >= 4) {
                        gaps.add(new ActivityData.Gap(
                                Long.parseLong(p[1]), Long.parseLong(p[2]), Long.parseLong(p[3])));
                    }
                }
                default -> throw new IllegalArgumentException("Malformed record in backup file.");
            }
        }
        return new BackupData(schema, appVersion, exportedAt, prefs, appBudgets, events, observations, gaps);
    }

    public static Preview preview(BackupData data) {
        return new Preview(data.schemaVersion(), data.appVersion(), data.exportedAtWall(),
                data.preferences().size(), data.events().size(), data.observations().size(), data.gaps().size());
    }

    private static String b64(String value) {
        if (value == null) return "";
        return Base64.getUrlEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64(String encoded) {
        if (encoded == null || encoded.isEmpty()) return "";
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
    }

    private static String unb64Nullable(String encoded) {
        if (encoded == null || encoded.isEmpty()) return null;
        return unb64(encoded);
    }
}
